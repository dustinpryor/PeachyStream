package com.peachystream.iptv.data.simkl

object SimklConfig {
    const val CLIENT_ID = "c6c45580926b8b15198187779713facc2bc01d02842f2590d985077688e7678d"
    const val APP_NAME = "peachystream"
    const val API_BASE = "https://api.simkl.com"
    const val OAUTH_SCOPES = "media:read media:write"
    const val VERIFICATION_BASE_URL = "https://simkl.com/pin"
    const val SIMKL_HOME_URL = "https://simkl.com"

    fun simklWebUrl(simklType: String, simklId: Long, slug: String = ""): String {
        if (simklId <= 0L) return SIMKL_HOME_URL
        val segment = when (simklType.lowercase()) {
            "movie", "movies" -> "movies"
            "anime" -> "anime"
            else -> "tv"
        }
        val cleanSlug = slug.trim().trim('/')
        return if (cleanSlug.isNotBlank()) {
            "https://simkl.com/$segment/$simklId/$cleanSlug"
        } else {
            "https://simkl.com/$segment/$simklId"
        }
    }
}
