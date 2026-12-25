package com.jarvis.music

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class YouTubeEntry(val title: String, val subtitle: String, val url: String)

object YouTubeApi {
    private const val BASE = "https://youtube.googleapis.com/youtube/v3/"

    fun loadSection(token: String, section: String): List<YouTubeEntry> {
        val path = when (section) {
            "Curtidas" -> "videos?part=snippet&myRating=like&maxResults=25"
            "Playlists" -> "playlists?part=snippet&mine=true&maxResults=25"
            "Inscrições" -> "subscriptions?part=snippet&mine=true&maxResults=25"
            "Perfil" -> "channels?part=snippet,statistics&mine=true"
            else -> return emptyList()
        }
        val root = request(path, token)
        val items = root.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val snippet = item.optJSONObject("snippet") ?: JSONObject()
            when (section) {
                "Curtidas" -> item.optString("id").takeIf { it.isNotBlank() }?.let { id ->
                    YouTubeEntry(snippet.optString("title", "Vídeo"), snippet.optString("channelTitle", "Canal"), "https://www.youtube.com/watch?v=$id")
                }
                "Playlists" -> item.optString("id").takeIf { it.isNotBlank() }?.let { id ->
                    YouTubeEntry(snippet.optString("title", "Playlist"), snippet.optString("description", ""), "https://www.youtube.com/playlist?list=$id")
                }
                "Inscrições" -> snippet.optJSONObject("resourceId")?.optString("channelId")?.takeIf { it.isNotBlank() }?.let { id ->
                    YouTubeEntry(snippet.optString("title", "Canal"), snippet.optString("description", ""), "https://www.youtube.com/channel/$id")
                }
                "Perfil" -> {
                    val stats = item.optJSONObject("statistics") ?: JSONObject()
                    YouTubeEntry(
                        snippet.optString("title", "Meu canal"),
                        "Inscritos: ${stats.optString("subscriberCount", "oculto")} • Vídeos: ${stats.optString("videoCount", "0")}",
                        "https://www.youtube.com/channel/${item.optString("id")}"
                    )
                }
                else -> null
            }
        }
    }

    private fun request(path: String, token: String): JSONObject {
        val connection = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "YouTube API HTTP $code")
            }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}