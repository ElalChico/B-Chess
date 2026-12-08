package com.bchess.android.data

/**
 * Datos publicos del desarrollador (GitHub).
 *
 * El avatar se sincroniza siempre desde GitHub para que la app y el repo
 * muestren la misma imagen de perfil sin trabajo manual.
 */
object GitHubProfile {

    /** Perfil de GitHub del desarrollador. */
    const val PROFILE_URL = "https://github.com/ElalChico"

    /** Repositorio oficial del proyecto. */
    const val REPO_URL = "https://github.com/ElalChico/B-Chess"

    /**
     * Pagina de la ULTIMA release (siempre la mas reciente).
     * Aqui es donde el usuario encuentra los botones de descarga del APK.
     */
    const val RELEASES_URL = "https://github.com/ElalChico/B-Chess/releases/latest"

    /** Listado completo de releases. */
    const val ALL_RELEASES_URL = "https://github.com/ElalChico/B-Chess/releases"

    /**
     * Descarga directa del APK de la ultima version.
     *
     * El CI sube un alias estable llamado `B-Chess-latest.apk` en cada release,
     * asi que este enlace NO hay que tocarlo al publicar una version nueva
     * (siempre apunta al APK mas reciente).
     */
    const val LATEST_APK_URL =
        "https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk"

    /** Avatar publico de GitHub (se actualiza solo, sin cache en el repo). */
    const val AVATAR_URL = "https://github.com/ElalChico.png?size=460"

    /** Proyecto hermano: mismo juego pero sin Stockfish. */
    const val RELATED_PROJECT_NAME = "Chess-X"

    const val RELATED_PROJECT_URL = "https://github.com/ElalChico/chess-x"

    /** Descripcion corta del desarrollador. */
    const val BIO =
        "Hacking ético & OpenSource | Soberanía tecnológica al alcance de todos: herramientas propias, sin ataduras ni permisos ocultos | Comprometido con la justicia, el antiespecismo y el conocimiento al servicio de la crítica social."
}
