package com.iamhk10.kec.data

import com.iamhk10.kec.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val build: Int, val url: String) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** Looks at the public "latest" GitHub release and compares its build number with this app's. The only network use in KEC. */
object UpdateChecker {
    const val RELEASE_API = "https://api.github.com/repos/iamhk10/KEC/releases/tags/latest"
    const val RELEASE_PAGE = "https://github.com/iamhk10/KEC/releases/tag/latest"

    suspend fun check(): UpdateState = withContext(Dispatchers.IO) {
        try {
            val c = URL(RELEASE_API).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "KEC-Android")
            if (c.responseCode != 200) return@withContext UpdateState.Failed("GitHub answered ${c.responseCode}")
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val remote = Regex("build:\\s*(\\d+)").find(j.optString("body"))?.groupValues?.get(1)?.toIntOrNull()
                ?: return@withContext UpdateState.Failed("The release has no build number")
            val assets = j.optJSONArray("assets")
            var url = RELEASE_PAGE
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                if (a.optString("name").endsWith(".apk")) { url = a.optString("browser_download_url", url); break }
            }
            if (remote > BuildConfig.BUILD_NUMBER) UpdateState.Available(remote, url) else UpdateState.UpToDate
        } catch (e: Exception) {
            UpdateState.Failed("No internet connection")
        }
    }
}
