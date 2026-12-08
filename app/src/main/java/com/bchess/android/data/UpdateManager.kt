package com.bchess.android.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.BufferedSink
import okio.BufferedSource
import okio.Buffer
import okio.Okio
import okio.buffer
import okio.sink
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * UpdateManager - Manejo de actualizaciones in-app
 * 
 * Características:
 * - Verifica actualizaciones en GitHub Releases
 * - Descarga APK firmado con mismo keystore (datos persisten)
 * - Instala sin perder historial/perfil (mismo packageId + misma firma)
 * - Solo borra datos en: desinstalación manual, factory reset, o reinstall limpio
 * 
 * IMPORTANTE: El APK DEBE estar firmado con el MISMO keystore que la versión actual
 * para que Android preserve los datos al actualizar.
 */
class UpdateManager private constructor(context: Context) {

    private val ctx = context.applicationContext
    private val updatePrefs = ctx.getSharedPreferences("bchess_update_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // GitHub repo para releases.
    // OJO: el owner real es "ElalChico". Con "S4moth" (marca del autor, pero
    // usuario de GitHub inexistente) la API devolvia 404 y la app NUNCA
    // detectaba actualizaciones.
    private val repoOwner = "ElalChico"
    private val repoName = "B-Chess"
    private val apiUrl = "https://api.github.com/repos/$repoOwner/$repoName/releases?per_page=20"
    // Manifiesto estático en GitHub Pages: sin cuota de API (60/h por IP) y servido por CDN.
    //
    // Se prueban VARIAS URLs por orden, para que la caída (o el cambio) de un
    // host no deje a la app sin actualizaciones:
    //   1) GitHub Pages (CDN de GitHub).
    //   2) raw.githubusercontent.com del mismo `main`: el CI de release escribe
    //      `update.json` en `main`, asi que es un segundo origen independiente.
    private val manifestUrls = listOf(
        "https://elalchico.github.io/B-Chess/update.json",
        "https://raw.githubusercontent.com/ElalChico/B-Chess/main/update.json"
    )
    private val apkPrefixes = listOf("B-Chess-", "Chess-X-")
    // URL oficial de la API para descargar assets (evita el 302 a URLs firmadas del browser_download_url)
    private fun apiAssetUrl(id: Long) =
        "https://api.github.com/repos/$repoOwner/$repoName/releases/assets/$id"
    private val githubUserAgent = "B-Chess-Android"

    // Estados
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState

    /**
     * Diagnostico del canal de actualizacion: que origen respondio y que
     * fallo en cada uno. Se muestra en Ajustes ▸ Actualizacion para poder
     * saber de un vistazo si el canal esta roto (y por que).
     */
    private val _manifestDiagnostics = MutableStateFlow(ManifestDiagnostics())
    val manifestDiagnostics: StateFlow<ManifestDiagnostics> = _manifestDiagnostics

    /**
     * true mientras hay una descarga/instalación en curso.
     * Mientras sea true NUNCA se borra el APK: el instalador del sistema lo está
     * leyendo (borrarlo provoca "se produjo un error durante el análisis del paquete").
     */
    @Volatile private var transferInProgress = false

    /** Último resultado de comprobación, para volver a "Actualización disponible" al cancelar. */
    @Volatile private var lastCheckResult: UpdateCheckResult? = null

    companion object {
        @Volatile private var INSTANCE: UpdateManager? = null
        fun getInstance(context: Context): UpdateManager = INSTANCE ?: synchronized(this) {
            INSTANCE ?: UpdateManager(context).also { INSTANCE = it }
        }
    }

    /**
     * Versión actual de la app
     */
    fun getCurrentVersion(): VersionInfo {
        try {
            val pkg = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            return VersionInfo(
                versionCode = pkg.longVersionCode,
                versionName = pkg.versionName ?: "unknown"
            )
        } catch (e: Exception) {
            return VersionInfo(0, "unknown")
        }
    }

    fun getLatestKnownVersion(): VersionInfo {
        val current = getCurrentVersion()
        return VersionInfo(
            updatePrefs.getLong("latest_version_code", current.versionCode),
            updatePrefs.getString("latest_version_name", current.versionName) ?: current.versionName
        )
    }

    /**
     * Verifica si hay actualización disponible en GitHub
     *
     * Estrategia (sin ningún token dentro del APK):
     * 1. Manifiesto estático de GitHub Pages (375 B, CDN, SIN cuota de API):
     *    es la fuente principal. Se cachea 15 min y se revalida con ETag
     *    (las respuestas 304 no descargan nada).
     * 2. Caché local del manifiesto si es reciente: ni una petición de red.
     * 3. API de GitHub SOLO como respaldo y como máximo 1 vez cada 30 min:
     *    así nunca se agota el límite de 60 peticiones/hora por IP que
     *    comparten los usuarios de una misma red (empresa, WiFi público...).
     *    Con ETag, las respuestas 304 tampoco consumen cuota.
     * 4. Ante 403/429 o fallo de red se usa la última copia conocida en
     *    silencio, sin molestar al usuario.
     *
     * @param forceRefresh si es true, no se usa la caché local de 15 min: se
     *   revalida contra la red (gracias al ETag, un 304 no descarga nada).
     *   Se usa al abrir la app, para que una versión recién publicada se
     *   detecte INMEDIATAMENTE y no espere a que caduque la caché.
     */
    suspend fun checkForUpdate(
        quiet: Boolean = false,
        forceRefresh: Boolean = false
    ): Result<UpdateCheckResult> {
        // Auto-sanación: si no hay transferencia real, libera candado
        val st = _updateState.value
        if (st !is UpdateState.Downloading && st !is UpdateState.Downloaded && st !is UpdateState.Installing) {
            transferInProgress = false
            cleanupStaleDownloads()
        }
        if (!quiet && !transferInProgress) _updateState.value = UpdateState.Checking

        val prefs = ctx.getSharedPreferences("bchess_update_prefs", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val cachedEtag = prefs.getString("releases_etag", "") ?: ""
        val cachedResultJson = prefs.getString("last_check_result_json", "") ?: ""
        val manifestJson = prefs.getString("manifest_json", "") ?: ""
        val manifestCheckedMs = prefs.getLong("manifest_checked_ms", 0L)

        // ---------- 1) Caché del manifiesto (15 min): sin red ----------
        // Con forceRefresh se salta la caché: se revalida en red (el ETag
        // hace que un 304 no descarge nada) para detectar al instante una
        // versión recién publicada.
        if (!forceRefresh && UpdatePolicy.useCachedManifest(now, manifestCheckedMs, manifestJson)) {
            Log.d("UpdateManager", "Usando caché del manifiesto (<15 min), sin petición")
            val cached = parseManifestJson(manifestJson, quiet)
            if (cached != null) {
                prefs.edit().putLong("last_auto_check_ms", now).apply()
                return cached
            }
        }

        // ---------- 2) Manifiesto estático en GitHub Pages ----------
        // Se intenta ANTES que la API: no consume cuota, no necesita token y va por CDN.
        // Si falla (offline, aún no publicado), se continúa con la API como respaldo.
        val manifestResult = tryFetchManifest(quiet)
        if (manifestResult != null) {
            prefs.edit()
                .putLong("last_check_ms", now)
                .putLong("last_auto_check_ms", now)
                .apply()
            return manifestResult
        }

        // ---------- 3) Respaldo: API de GitHub, como máximo 1 vez / 30 min ----------
        // Protege el límite de 60/hora por IP cuando muchos usuarios comparten red.
        val lastApiAttempt = prefs.getLong("api_attempt_ms", 0L)
        if (!UpdatePolicy.canCallApiFallback(now, lastApiAttempt)) {
            Log.d("UpdateManager", "Respaldo a la API pospuesto (intervalo mínimo)")
            if (cachedResultJson.isNotBlank()) {
                return parseReleaseJson(cachedResultJson, quiet)
            }
            if (!quiet) _updateState.value = UpdateState.Error(errorWithManifest("Sin conexión para comprobar actualizaciones"))
            return Result.failure(Exception("Comprobación pospuesta"))
        }
        prefs.edit().putLong("api_attempt_ms", now).apply()

        // ---------- 4) Petición condicional con ETag ----------
        return suspendCoroutine { cont ->
            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "B-Chess-Android")
                .header("If-None-Match", cachedEtag)   // ← clave: 304 = sin cuota
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e("UpdateManager", "checkForUpdate network failure", e)
                    // Red caída → usa cache si existe
                    if (cachedResultJson.isNotBlank()) {
                        try { cont.resume(parseReleaseJson(cachedResultJson, quiet)) }
                        catch (_: Exception) { cont.resume(Result.failure(e)) }
                    } else {
                        if (!quiet) _updateState.value = UpdateState.Error(e.message ?: "Error de red")
                        cont.resume(Result.failure(e))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        when (response.code) {
                            200 -> {
                                val json = response.body?.string() ?: "{}"
                                val newEtag = response.header("ETag") ?: ""
                                response.close()

                                // Guarda ETag + JSON + timestamp
                                prefs.edit()
                                    .putString("releases_etag", newEtag)
                                    .putString("last_check_result_json", json)
                                    .putLong("last_check_ms", now)
                                    .apply()

                                val result = parseReleaseJson(json, quiet)
                                if (result.isSuccess) {
                                    prefs.edit().putLong("last_auto_check_ms", now).apply()
                                }
                                cont.resume(result)
                            }

                            304 -> {
                                // Sin cambios: actualiza timestamp y usa cache
                                Log.d("UpdateManager", "304 Not Modified — usando cache")
                                response.close()
                                prefs.edit().putLong("last_check_ms", now).apply()
                                if (cachedResultJson.isNotBlank()) {
                                    cont.resume(parseReleaseJson(cachedResultJson, quiet))
                                } else {
                                    // Primera vez que vemos 304 sin cache (raro): lanza request fresca
                                    // en el scope del UpdateManager (no es suspend, usa callback).
                                    scope.launch {
                                        checkForUpdate(quiet).onSuccess { fresh ->
                                            cont.resume(Result.success(fresh))
                                        }.onFailure { err ->
                                            cont.resume(Result.failure(err))
                                        }
                                    }
                                }
                            }

                            403, 429 -> {
                                // Rate limit GitHub: usa cache y no molestes al usuario
                                Log.w("UpdateManager", "Rate limit (${response.code}) — usando cache")
                                response.close()
                                prefs.edit().putLong("last_check_ms", now).apply()
                                if (cachedResultJson.isNotBlank()) {
                                    cont.resume(parseReleaseJson(cachedResultJson, quiet))
                                } else {
                                    if (!quiet) _updateState.value = UpdateState.Error("Límite de consultas GitHub")
                                    cont.resume(Result.failure(Exception("Rate limit: ${response.code}")))
                                }
                            }

                            else -> {
                                Log.e("UpdateManager", "checkForUpdate HTTP ${response.code}")
                                response.close()
                                // En error genérico, intenta cache
                                if (cachedResultJson.isNotBlank()) {
                                    cont.resume(parseReleaseJson(cachedResultJson, quiet))
                                } else {
                                    if (!quiet) _updateState.value = UpdateState.Error(errorWithManifest("GitHub HTTP ${response.code}"))
                                    cont.resume(Result.failure(Exception("HTTP ${response.code}")))
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("UpdateManager", "checkForUpdate parsing failed", e)
                        if (!quiet) _updateState.value = UpdateState.Error(e.message ?: "Error parseando")
                        cont.resume(Result.failure(e))
                    }
                }
            })
        }
    }

    /**
     * Lee el manifiesto estático publicado en GitHub Pages:
     *   https://elalchico.github.io/B-Chess/update.json
     *
     * - Envía If-None-Match con el ETag cacheado: si no cambió, GitHub Pages
     *   responde 304 y no se descarga ni un byte de contenido.
     * - Guarda el ETag, el JSON y la marca de tiempo para la caché local.
     * - Prueba varios orígenes por orden (Pages -> raw.githubusercontent.com):
     *   si el primero no responde, usa el siguiente.
     * - Devuelve null si ningún manifiesto está disponible o no es válido, para
     *   que el llamador use la API de GitHub como respaldo.
     */
    private suspend fun tryFetchManifest(quiet: Boolean): Result<UpdateCheckResult>? =
        withContext(Dispatchers.IO) {
            val prefs = ctx.getSharedPreferences("bchess_update_prefs", Context.MODE_PRIVATE)
            val errors = mutableListOf<String>()
            // Se consultan TODOS los origenes y se gana el que anuncie la
            // version mas alta. Asi da igual el orden: si GitHub Pages va
            // atrasado (su CDN cachea unos minutos) pero raw.githubusercontent
            // ya tiene la version nueva, la app la ve igualmente.
            var best: Result<UpdateCheckResult>? = null
            var bestCode = -1L
            var bestUrl = ""
            for ((index, url) in manifestUrls.withIndex()) {
                var outcome: Result<UpdateCheckResult>? = null
                try {
                    // El ETag se guarda por origen: cada URL tiene su propia cache.
                    val etag = prefs.getString("manifest_etag_$index", null)
                        ?: if (index == 0) (prefs.getString("manifest_etag", "") ?: "") else ""
                    val builder = Request.Builder()
                        .url(url)
                        .header("User-Agent", githubUserAgent)
                        .header("Cache-Control", "no-cache")
                    if (etag.isNotBlank()) builder.header("If-None-Match", etag)
                    client.newCall(builder.build()).execute().use { response ->
                        val now = System.currentTimeMillis()
                        when {
                            // 304: el manifiesto no ha cambiado -> se usa la copia local.
                            response.code == 304 -> {
                                Log.d("UpdateManager", "Manifiesto 304 Not Modified ($url)")
                                // Copia de este origen; si no hay, la global.
                                val cached = prefs.getString("manifest_json_$index", null)
                                    ?: (prefs.getString("manifest_json", "") ?: "")
                                prefs.edit().putLong("manifest_checked_ms", now).apply()
                                if (cached.isNotBlank()) outcome = parseManifestJson(cached, quiet)
                            }
                            response.isSuccessful -> {
                                val body = response.body?.string() ?: ""
                                if (body.isNotBlank()) {
                                    prefs.edit()
                                        .putString("manifest_etag_$index", response.header("ETag") ?: "")
                                        .putString("manifest_json_$index", body)
                                        .putString("manifest_json", body)
                                        .putLong("manifest_checked_ms", now)
                                        .apply()
                                    outcome = parseManifestJson(body, quiet)
                                } else {
                                    errors += "${hostOf(url)}: respuesta vacia"
                                }
                            }
                            else -> {
                                Log.w("UpdateManager", "Manifiesto estático HTTP ${response.code} ($url)")
                                errors += "${hostOf(url)}: HTTP ${response.code}"
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("UpdateManager", "Manifiesto estático no disponible ($url)", e)
                    errors += "${hostOf(url)}: ${e.javaClass.simpleName}"
                }
                // Gana el origen que anuncie la version mas alta.
                val code = outcome?.getOrNull()?.remoteVersion?.versionCode ?: -1L
                if (outcome != null && code > bestCode) {
                    best = outcome
                    bestCode = code
                    bestUrl = url
                }
            }
            _manifestDiagnostics.value = ManifestDiagnostics(
                source = bestUrl,
                errors = errors.toList()
            )
            best
        }

    /** Host de una URL, para los mensajes de diagnóstico (sin ruido). */
    private fun hostOf(url: String): String = try {
        java.net.URI(url).host ?: url
    } catch (_: Exception) {
        url
    }

    /**
     * Compone un mensaje de error incluyendo el detalle del manifiesto.
     * Asi el usuario (o quien diagnostique) ve de un vistazo si el canal de
     * actualizacion esta roto y en que host.
     */
    private fun errorWithManifest(base: String): String {
        val d = _manifestDiagnostics.value
        val extra = if (d.errors.isEmpty()) "" else " · manifiesto: ${d.errors.joinToString(", ")}"
        return base + extra
    }

    /** Convierte el JSON del manifiesto estático en un resultado de actualización. */
    private fun parseManifestJson(json: String, quiet: Boolean): Result<UpdateCheckResult>? {
        return try {
            val o = org.json.JSONObject(json)
            val versionName = o.optString("version").trim().removePrefix("v")
            if (versionName.isBlank()) return null
            val remote = parseVersionName(versionName)
            val current = getCurrentVersion()
            val apkUrl = o.optString("apkUrl").takeIf { it.isNotBlank() }
            val hasUpdate = remote.versionCode > current.versionCode && apkUrl != null
            val result = UpdateCheckResult(
                hasUpdate = hasUpdate,
                currentVersion = current,
                remoteVersion = remote,
                releaseName = "B-Chess $versionName",
                releaseNotes = o.optString("notes", ""),
                apkUrl = apkUrl,
                apkSize = o.optLong("size", 0L),
                isPrerelease = o.optBoolean("prerelease", false),
                sha256 = o.optString("sha256").takeIf { it.isNotBlank() }
            )
            lastCheckResult = if (hasUpdate) result else null
            if (!transferInProgress) {
                _updateState.value =
                    if (hasUpdate) UpdateState.UpdateAvailable(result) else UpdateState.UpToDate
            }
            if (hasUpdate) {
                updatePrefs.edit()
                    .putLong("latest_version_code", remote.versionCode)
                    .putString("latest_version_name", remote.versionName)
                    .apply()
            }
            Result.success(result)
        } catch (e: Exception) {
            Log.e("UpdateManager", "parseManifestJson failed", e)
            null
        }
    }

    private fun parseReleaseJson(json: String, quiet: Boolean = false): Result<UpdateCheckResult> {
        try {
            val releases = org.json.JSONArray(json)
            val current = getCurrentVersion()
            var latest: UpdateCheckResult? = null
            var latestVersion = current
            for (releaseIndex in 0 until releases.length()) {
                val release = releases.optJSONObject(releaseIndex) ?: continue
                val tagName = release.optString("tag_name")
                val remoteVersion = runCatching { parseVersionName(tagName) }.getOrNull() ?: continue
                if (remoteVersion.versionCode > latestVersion.versionCode) latestVersion = remoteVersion
                if (remoteVersion.versionCode <= current.versionCode) continue

                val assets = release.optJSONArray("assets") ?: continue
                var apkUrl: String? = null
                var apkAssetId: Long = 0L
                var apkSize = 0L
                for (assetIndex in 0 until assets.length()) {
                    val asset = assets.optJSONObject(assetIndex) ?: continue
                    if (apkPrefixes.any { prefix ->
                            asset.optString("name").equals("$prefix${remoteVersion.versionName}.apk", ignoreCase = true)
                        }
                    ) {
                        apkAssetId = asset.optLong("id", 0L)
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
                // Preferir siempre la API oficial (application/octet-stream): evita
                // el 302 a URLs firmadas que falla con clientes no-navegador en la app
                val downloadUrl = if (apkAssetId != 0L) apiAssetUrl(apkAssetId) else apkUrl
                if (downloadUrl == null) continue

                val candidate = UpdateCheckResult(
                    hasUpdate = true,
                    currentVersion = current,
                    remoteVersion = remoteVersion,
                    releaseName = release.optString("name").ifBlank { "Release $tagName" },
                    releaseNotes = release.optString("body", "Sin notas de versión"),
                    apkUrl = downloadUrl,
                    apkSize = apkSize,
                    isPrerelease = release.optBoolean("prerelease", false)
                )
                if (latest == null || candidate.remoteVersion.versionCode > latest.remoteVersion.versionCode) {
                    latest = candidate
                }
            }

            val result = latest ?: UpdateCheckResult(
                hasUpdate = false,
                currentVersion = current,
                remoteVersion = latestVersion,
                releaseName = "",
                releaseNotes = "",
                apkUrl = null,
                apkSize = 0L,
                isPrerelease = false
            )
            // Solo recordar la "última versión" cuando de verdad hay APK descargable;
            // si no, la UI mostraría una versión fantasma junto a "app actualizada".
            if (result.hasUpdate) {
                updatePrefs.edit()
                    .putLong("latest_version_code", result.remoteVersion.versionCode)
                    .putString("latest_version_name", result.remoteVersion.versionName)
                    .apply()
            }
            lastCheckResult = if (result.hasUpdate) result else null
            // Siempre actualizar el estado cuando hay novedad: si la transferencia no está en curso,
            // marcamos UpdateAvailable o UpToDate según corresponda. Si hay transferencia en curso,
            // dejamos el estado intacto para no interferir con la instalación.
            if (!transferInProgress) {
                // Si el resultado tiene actualización, siempre marcamos UpdateAvailable paraforzar
                // que la UI muestre el botón, aunque el estado anterior fuera UpToDate.
                if (result.hasUpdate) {
                    _updateState.value = UpdateState.UpdateAvailable(result)
                } else {
                    // Sin novedad: mantener o restaurar UpToDate
                    if (_updateState.value !is UpdateState.Downloading &&
                        _updateState.value !is UpdateState.Downloaded &&
                        _updateState.value !is UpdateState.Installing
                    ) {
                        _updateState.value = UpdateState.UpToDate
                    }
                }
            }
            return Result.success(result)
        } catch (e: Exception) {
            Log.e("UpdateManager", "parseReleaseJson failed", e)
            if (!quiet) _updateState.value = UpdateState.Error("Error parseando release")
            return Result.failure(e)
        }
    }

    private fun parseVersionName(tag: String): VersionInfo {
        val match = Regex("(\\d+)\\.(\\d+)\\.(\\d+)").find(tag)
            ?: throw IllegalArgumentException("Release tag must contain a semantic version, e.g. v1.0.1")
        val major = match.groupValues[1].toLong()
        val minor = match.groupValues[2].toLong()
        val patch = match.groupValues[3].toLong()
        require(minor < 1_000 && patch < 1_000) { "MINOR and PATCH must be below 1000" }
        val code = major * 1_000_000L + minor * 1_000L + patch
        return VersionInfo(code, "$major.$minor.$patch")
    }

    /**
     * Cache privado de la app para los APKs de actualización.
     * Declarado en file_provider_paths.xml como <cache-path path="updates/" />
     */
    private fun updateCacheDir(): File {
        val dir = File(ctx.cacheDir, "updates")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Borra APKs de actualizaciones descargados anteriormente.
     * - Cache privado (descargas nuevas)
     * - Almacenamiento externo (descargas de versiones previas de la app)
     *
     * Así nunca quedan copias del APK en el móvil y no hace falta reiniciar
     * ni desinstalar para limpiar.
     */
    fun cleanupStaleDownloads() {
        // Jamás borrar mientras hay una descarga/instalación en curso: el instalador
        // del sistema lee el APK vía FileProvider y si desaparece a mitad de lectura
        // aparece "se produjo un error durante el análisis del paquete".
        if (transferInProgress) return
        try {
            File(ctx.cacheDir, "updates").listFiles()?.forEach { runCatching { it.delete() } }
            ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?.listFiles()
                ?.forEach { runCatching { it.delete() } }
        } catch (e: Exception) {
            Log.w("UpdateManager", "cleanupStaleDownloads failed", e)
        }
    }

    /**
     * Descarga e instala el APK universal de la release (el único publicado:
     * vale para cualquier dispositivo).
     */
    suspend fun downloadAndInstall(
        result: UpdateCheckResult,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> {
        val url = result.apkUrl?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("La release no tiene APK disponible"))
        return downloadAndInstall(url, onProgress, result.apkSize, result.sha256)
    }

    /**
     * Descarga e instala el APK (método directo sin Play Store)
     * Requiere: APK firmado con MISMO keystore
     *
     * El APK se descarga al CACHE PRIVADO de la app (no al almacenamiento
     * externo). Así el FileProvider siempre puede compartirlo, Android no deja
     * copias en la "memoria" del móvil y el sistema limpia el cache solo.
     */
    suspend fun downloadAndInstall(
        apkUrl: String,
        onProgress: (Float) -> Unit = {},
        expectedSize: Long = 0L,
        expectedSha256: String? = null
    ): Result<Unit> {
        // Evita dos descargas simultáneas escribiendo el mismo archivo (APK corrupto).
        // Se comprueba también el estado: cierra la pequeña ventana de carrera en la que
        // un chequeo concurrente podría liberar el candado antes de marcar la transferencia.
        val st0 = _updateState.value
        if (transferInProgress ||
            st0 is UpdateState.Downloading || st0 is UpdateState.Downloaded || st0 is UpdateState.Installing
        ) {
            return Result.failure(IllegalStateException("Descarga ya en curso"))
        }

        // Limpia APKs viejos ANTES de marcar la transferencia como activa
        cleanupStaleDownloads()
        transferInProgress = true

        _updateState.value = UpdateState.Downloading(0f)

        val file = File(updateCacheDir(), "b-chess-update.apk")
        if (file.exists()) file.delete()

        return suspendCoroutine { cont ->
            val request = Request.Builder()
                .url(apkUrl)
                // La API oficial de GitHub exige Accept: application/octet-stream para assets
                .header("Accept", "application/octet-stream")
                .header("User-Agent", githubUserAgent)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e("UpdateManager", "downloadAndInstall failed", e)
                    transferInProgress = false
                    file.delete()
                    _updateState.value = UpdateState.Error(e.message ?: "Error descargando")
                    cont.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        if (!response.isSuccessful) {
                            transferInProgress = false
                            _updateState.value = UpdateState.Error("Descarga falló: HTTP ${response.code}")
                            response.close()
                            cont.resume(Result.failure(Exception("HTTP ${response.code}")))
                            return
                        }
                        
                        val total = response.body?.contentLength() ?: 0L
                        var downloaded = 0L
                        val source: BufferedSource = response.body?.source()
                            ?: throw IOException("Release download had an empty response body")
                        val sink: BufferedSink = FileOutputStream(file).sink().buffer()
                        
                        val buffer = Buffer()
                        while (true) {
                            val read = source.read(buffer, 8192)
                            if (read == -1L) break
                            downloaded += read
                            sink.write(buffer, read)
                            if (total > 0) {
                                val progress = downloaded.toFloat() / total.toFloat()
                                onProgress(progress)
                                _updateState.value = UpdateState.Downloading(progress)
                            }
                        }
                        sink.flush()
                        sink.close()
                        source.close()
                        response.close()

                        // Verificación de integridad: un APK truncado/corrompido provoca
                        // "se produjo un error durante el análisis del paquete" en el instalador.
                        val valid = verifyApk(file, downloaded, total, expectedSize, expectedSha256)
                        if (valid != null) {
                            transferInProgress = false
                            file.delete()
                            _updateState.value = UpdateState.Error(valid)
                            cont.resume(Result.failure(Exception(valid)))
                            return
                        }

                        _updateState.value = UpdateState.Downloaded(file)
                        val installResult = installApk(file)
                        if (installResult.isFailure) transferInProgress = false
                        cont.resume(installResult)
                    } catch (e: Exception) {
                        Log.e("UpdateManager", "downloadAndInstall failed", e)
                        transferInProgress = false
                        runCatching { file.delete() }
                        _updateState.value = UpdateState.Error(e.message ?: "Error descargando")
                        cont.resume(Result.failure(e))
                    }
                }
            })
        }
    }

    /**
     * Devuelve null si el APK es válido o un mensaje de error si no lo es.
     * Comprueba integridad ZIP, tamaño, SHA-256 (si el manifiesto lo publica),
     * paquete, versión y clave de firma del APK descargado.
     */
    private fun verifyApk(
        file: File,
        downloaded: Long,
        contentLength: Long,
        expectedSize: Long,
        expectedSha256: String?
    ): String? {
        if (!file.exists() || file.length() == 0L) return "Descarga vacía: el archivo no se guardó"
        if (downloaded <= 0L) return "Descarga vacía: no se recibió ningún dato"
        if (contentLength > 0 && downloaded != contentLength) {
            return "Descarga incompleta ($downloaded de $contentLength bytes)"
        }
        if (expectedSize > 0 && file.length() != expectedSize) {
            return "Descarga incompleta (${file.length()} de $expectedSize bytes)"
        }
        try {
            java.io.RandomAccessFile(file, "r").use { raf ->
                val magic = ByteArray(2)
                raf.read(magic)
                if (magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                    return "El archivo descargado no es un APK válido"
                }
            }
        } catch (e: Exception) {
            return "No se pudo leer el APK descargado"
        }
        if (!expectedSha256.isNullOrBlank()) {
            val actual = sha256Of(file)
                ?: return "No se pudo calcular el SHA-256 del APK descargado"
            if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                return "El APK descargado está dañado (SHA-256 no coincide con el publicado). Borra la caché y reintenta"
            }
        }
        return validateArchive(file)
    }

    /**
     * Diagnóstico real antes de instalar. Android rechaza la actualización sin
     * decir por qué; aquí se detecta y se explica:
     *  - paquete distinto
     *  - versión igual o inferior
     *  - firma distinta a la app instalada (obliga a desinstalar)
     */
    @Suppress("DEPRECATION")
    private fun validateArchive(file: File): String? {
        val pm = ctx.packageManager
        val current = getCurrentVersion()
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = try {
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        } catch (e: Exception) {
            Log.e("UpdateManager", "getPackageArchiveInfo failed", e)
            null
        } ?: return "El APK descargado no se puede leer (archivo corrupto o incompleto)"

        if (archive.packageName != ctx.packageName) {
            return "El APK pertenece a otro paquete (${archive.packageName}) y no puede actualizar B-Chess"
        }

        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (archiveCode < current.versionCode) {
            return "El APK es anterior a la versión instalada (${archiveCode} < ${current.versionCode})"
        }
        if (archiveCode == current.versionCode) {
            return "Ya tienes instalada la versión ${current.versionName}. No hace falta reinstalar"
        }

        val installed = try {
            pm.getPackageInfo(ctx.packageName, flags)
        } catch (e: Exception) {
            Log.e("UpdateManager", "getPackageInfo failed", e)
            null
        }
        val installedHashes = installed?.let { signaturesOf(it) }.orEmpty()
            .mapNotNull { sha256(it) }.toSet()
        val archiveHashes = signaturesOf(archive).mapNotNull { sha256(it) }.toSet()
        if (installedHashes.isEmpty() || archiveHashes.isEmpty()) {
            return "No se pudo comprobar la firma del APK descargado"
        }
        if (installedHashes.intersect(archiveHashes).isEmpty()) {
            return "El APK está firmado con otra clave distinta a la app instalada. " +
                "Android no permite actualizar sin desinstalar. Exporta antes una copia de seguridad " +
                "(Ajustes → Copia de seguridad), desinstala B-Chess e instala este APK"
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun signaturesOf(info: PackageInfo): List<ByteArray> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return sigs?.map { it.toByteArray() }.orEmpty()
    }

    private fun sha256(bytes: ByteArray): String? = try {
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        null
    }

    private fun sha256Of(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        Log.e("UpdateManager", "sha256Of failed", e)
        null
    }

    /**
     * Llamado al volver a primer plano desde el instalador del sistema.
     * Si la versión no cambió, el usuario canceló o falló la instalación:
     * se libera el candado, se limpia el APK y se restaura "Actualización disponible"
     * para poder reintentar (antes el estado quedaba clavado en "Instalando…").
     */
    fun onAppResumedAfterInstall() {
        if (_updateState.value !is UpdateState.Installing) return
        transferInProgress = false
        val current = getCurrentVersion()
        val pending = lastCheckResult
        if (pending != null && pending.remoteVersion.versionCode > current.versionCode) {
            _updateState.value = UpdateState.UpdateAvailable(pending)
            cleanupStaleDownloads()
        } else {
            // Sin resultado previo en memoria: vuelve a comprobar para ofrecer el botón
            _updateState.value = UpdateState.Idle
            scope.launch { checkForUpdate() }
        }
    }

    /**
     * Instala APK usando Intent (Android 8+ usa FileProvider)
     * MISMO keystore = datos preservados automáticamente
     */
    private fun installApk(file: File): Result<Unit> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !ctx.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(settingsIntent)
                _updateState.value = UpdateState.Error(
                    "Permite instalar aplicaciones de esta fuente y vuelve a tocar Actualizar"
                )
                return Result.failure(IllegalStateException(
                    "Permite instalar aplicaciones de esta fuente y vuelve a tocar Actualizar"
                ))
            }

            val uri: Uri
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                uri = FileProvider.getUriForFile(
                    ctx,
                    "${ctx.packageName}.fileprovider",
                    file
                )
            } else {
                uri = Uri.fromFile(file)
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            // Verificar que hay actividad para manejar el intent
            val pm = ctx.packageManager
            if (intent.resolveActivity(pm) != null) {
                ctx.startActivity(intent)
                _updateState.value = UpdateState.Installing
                Result.success(Unit)
            } else {
                _updateState.value = UpdateState.Error("No hay instalador de paquetes")
                Result.failure(Exception("No package installer"))
            }
        } catch (e: Exception) {
            Log.e("UpdateManager", "installApk failed", e)
            _updateState.value = UpdateState.Error(e.message ?: "Error instalando")
            Result.failure(e)
        }
    }

    /**
     * In-app updates via Play Core (requiere Play Store instalado)
     * Útil si la app está en Play Store (internal/closed testing)
     * NOTA: Requiere dependencias adicionales de Play Core
     */
    fun startPlayStoreUpdate(activity: Activity, requestCode: Int = 1001) {
        // Play Core in-app updates - disabled for now due to API complexity
        // Use direct APK download from GitHub Releases instead
        Log.d("UpdateManager", "Play Store update not implemented - use direct download")
    }
    
    /**
     * Abre GitHub Releases en navegador (fallback manual)
     */
    fun openReleasesPage(activity: Activity) {
        val uri = Uri.parse("https://github.com/$repoOwner/$repoName/releases")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    /**
     * Abre el repositorio principal de B-Chess en GitHub.
     */
    fun openRepoPage(activity: Activity) {
        val uri = Uri.parse("https://github.com/$repoOwner/$repoName")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    /**
     * Verifica si la app fue actualizada recientemente (para mostrar "novedades")
     */
    fun checkIfUpdated(): Boolean {
        val prefs = ctx.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
        val lastVersionCode = prefs.getLong("last_version_code", 0)
        val current = getCurrentVersion().versionCode
        
        if (current > lastVersionCode) {
            prefs.edit().putLong("last_version_code", current).apply()
            return true
        }
        return false
    }

    fun clearUpdateState() {
        _updateState.value = UpdateState.Idle
    }
}

// ===== Data Classes =====

data class VersionInfo(
    val versionCode: Long,
    val versionName: String
)

/**
 * Diagnostico del canal de actualizacion.
 *
 * @param source URL del manifiesto que respondio correctamente (vacio si ninguno).
 * @param errors lista "host: motivo" de los origenes que fallaron.
 */
data class ManifestDiagnostics(
    val source: String = "",
    val errors: List<String> = emptyList()
) {
    /** Host del origen que respondio, o texto vacio. */
    val sourceHost: String
        get() = try {
            if (source.isBlank()) "" else (java.net.URI(source).host ?: source)
        } catch (_: Exception) {
            source
        }
}

sealed interface UpdateState {
    object Idle : UpdateState
    object Checking : UpdateState
    object UpToDate : UpdateState
    data class UpdateAvailable(val result: UpdateCheckResult) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data class Downloaded(val file: File) : UpdateState
    object Installing : UpdateState
    object Installed : UpdateState
    data class Error(val message: String) : UpdateState
}

data class UpdateCheckResult(
    val hasUpdate: Boolean,
    val currentVersion: VersionInfo,
    val remoteVersion: VersionInfo,
    val releaseName: String,
    val releaseNotes: String,
    val apkUrl: String?,
    val apkSize: Long,
    val isPrerelease: Boolean,
    val sha256: String? = null
) {
    fun formattedSize(): String = formatBytes(apkSize)

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_000_000 -> "${(bytes / 1_000_000.0).toString().take(4)} MB"
            bytes >= 1_000 -> "${(bytes / 1_000.0).toString().take(4)} KB"
            else -> "$bytes bytes"
        }
    }
}