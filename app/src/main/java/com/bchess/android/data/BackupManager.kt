package com.bchess.android.data

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Copia de seguridad local de B-Chess en un único archivo JSON.
 *
 * Incluye perfil (nombre, bio y foto), historial de partidas y todos los
 * ajustes. Sirve para desinstalar/reinstalar sin perder datos cuando Android
 * no permite actualizar por un cambio de firma.
 */
object BackupManager {

    private const val APP_TAG = "B-Chess"
    private const val FORMAT = 1

    data class ImportResult(
        val ok: Boolean,
        val gamesImported: Int,
        val message: String
    )

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "B-Chess-backup-$stamp.json"
    }

    /** Serializa perfil, ajustes e historial a JSON legible. */
    fun exportJson(context: Context, prefs: AppPreferences): String {
        val root = JSONObject()
        root.put("app", APP_TAG)
        root.put("format", FORMAT)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("version", currentVersionName(context))

        val profile = JSONObject()
            .put("name", prefs.profileName)
            .put("bio", prefs.profileBio)
            .put("photo", prefs.profilePhotoBase64)
            .put("configured", prefs.profileConfigured)
        root.put("profile", profile)

        val settings = JSONObject()
            .put("sound", prefs.soundEnabled)
            .put("volume", prefs.soundVolume)
            .put("soundPack", prefs.soundPack.name)
            .put("theme", prefs.boardTheme.name)
            .put("pieceSet", prefs.pieceSet.name)
            .put("language", prefs.language.name)
            .put("sharePhoto", prefs.privacy.sharePhoto)
            .put("shareHistory", prefs.privacy.shareHistory)
            .put("sharePgn", prefs.privacy.sharePgn)
            .put("strength", prefs.strengthPercent)
            .put("aiSpeed", prefs.aiSpeed)
            .put("vibrateCheck", prefs.vibrateOnCheck)
            .put("vibrateTurn", prefs.vibrateOnMyTurn)
            .put("progressive", prefs.progressiveLevel)
            .put("progressiveWins", prefs.progressiveWins)
            .put("checkSignal", prefs.checkSignal)
            .put("moveIndicators", prefs.moveIndicators)
            .put("showCoordinates", prefs.showCoordinates)
            .put("premove", prefs.premoveEnabled)
            .put("timeMs", prefs.defaultTimeMs)
            .put("incMs", prefs.defaultIncrementMs)
        root.put("settings", settings)

        root.put("history", GameHistoryStore.toJsonArray(GameHistoryStore.load(context)))
        return root.toString(2)
    }

    /** Restaura perfil, ajustes e historial desde el JSON exportado. */
    fun importJson(context: Context, prefs: AppPreferences, json: String): ImportResult {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            return ImportResult(false, 0, "El archivo no es una copia de seguridad válida")
        }
        if (root.optString("app") != APP_TAG) {
            return ImportResult(false, 0, "El archivo no pertenece a B-Chess")
        }

        root.optJSONObject("profile")?.let { profile ->
            if (profile.has("name")) prefs.setProfileName(profile.optString("name"))
            if (profile.has("bio")) prefs.setProfileBio(profile.optString("bio"))
            if (profile.has("photo")) prefs.setProfilePhotoBase64(profile.optString("photo"))
            if (profile.optBoolean("configured", false)) prefs.completeProfile()
        }

        root.optJSONObject("settings")?.let { settings -> applySettings(prefs, settings) }

        val historyArray = root.optJSONArray("history")
        val games = if (historyArray != null) {
            GameHistoryStore.importRecords(
                context,
                GameHistoryStore.recordsFromJson(historyArray.toString())
            )
        } else {
            0
        }

        val message = if (games > 0) {
            "Datos restaurados correctamente ($games partidas nuevas)"
        } else {
            "Datos restaurados correctamente"
        }
        return ImportResult(true, games, message)
    }

    private fun applySettings(prefs: AppPreferences, s: JSONObject) {
        if (s.has("sound")) prefs.setSoundEnabled(s.optBoolean("sound", prefs.soundEnabled))
        if (s.has("volume")) prefs.setSoundVolume(s.optInt("volume", prefs.soundVolume))

        s.optString("soundPack").takeIf { it.isNotBlank() }?.let { name ->
            runCatching { SoundPack.valueOf(name) }.getOrNull()?.let { prefs.setSoundPack(it) }
        }
        s.optString("theme").takeIf { it.isNotBlank() }?.let { name ->
            runCatching { BoardTheme.valueOf(name) }.getOrNull()?.let { prefs.setBoardTheme(it) }
        }
        s.optString("pieceSet").takeIf { it.isNotBlank() }?.let { name ->
            runCatching { PieceSet.valueOf(name) }.getOrNull()?.let { prefs.setPieceSet(it) }
        }
        s.optString("language").takeIf { it.isNotBlank() }?.let { name ->
            runCatching { AppLanguage.valueOf(name) }.getOrNull()?.let { prefs.setLanguage(it) }
        }

        prefs.setPrivacy(
            PrivacySettings(
                sharePhoto = s.optBoolean("sharePhoto", prefs.privacy.sharePhoto),
                shareHistory = s.optBoolean("shareHistory", prefs.privacy.shareHistory),
                sharePgn = s.optBoolean("sharePgn", prefs.privacy.sharePgn)
            )
        )

        if (s.has("strength")) prefs.setStrengthPercent(s.optInt("strength", prefs.strengthPercent))
        if (s.has("aiSpeed")) prefs.setAiSpeed(s.optString("aiSpeed", prefs.aiSpeed))
        if (s.has("vibrateCheck")) prefs.setVibrateOnCheck(s.optBoolean("vibrateCheck", prefs.vibrateOnCheck))
        if (s.has("vibrateTurn")) prefs.setVibrateOnMyTurn(s.optBoolean("vibrateTurn", prefs.vibrateOnMyTurn))
        if (s.has("progressive")) prefs.setProgressiveLevel(s.optBoolean("progressive", prefs.progressiveLevel))
        if (s.has("progressiveWins")) prefs.setProgressiveWins(s.optInt("progressiveWins", prefs.progressiveWins))
        if (s.has("checkSignal")) prefs.setCheckSignal(s.optBoolean("checkSignal", prefs.checkSignal))
        if (s.has("moveIndicators")) prefs.setMoveIndicators(s.optBoolean("moveIndicators", prefs.moveIndicators))
        if (s.has("showCoordinates")) prefs.setShowCoordinates(s.optBoolean("showCoordinates", prefs.showCoordinates))
        if (s.has("premove")) prefs.setPremoveEnabled(s.optBoolean("premove", prefs.premoveEnabled))
        if (s.has("timeMs") || s.has("incMs")) {
            prefs.setDefaultTime(
                s.optLong("timeMs", prefs.defaultTimeMs),
                s.optLong("incMs", prefs.defaultIncrementMs)
            )
        }
    }

    private fun currentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "desconocida"
    } catch (_: Exception) {
        "desconocida"
    }
}
