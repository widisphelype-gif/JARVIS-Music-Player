package com.jarvis.music

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

data class MusicTrack(
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val previewUrl: String
)

object MusicSearchApi {
    // iTunes Search API: fornece metadados, capas e prévias oficiais de músicas.
    // As prévias são trechos curtos; não representam streaming completo.
    fun search(term: String): List<MusicTrack> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = URL("https://itunes.apple.com/search?term=$encoded&entity=song&limit=25&country=BR")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "JARVIS-Music-Player/1.0")
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Music search HTTP $code")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            return (0 until results.length()).mapNotNull { index ->
                val item = results.optJSONObject(index) ?: return@mapNotNull null
                val preview = item.optString("previewUrl").takeIf { it.startsWith("https://") }
                    ?: return@mapNotNull null
                val title = item.optString("trackName").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artist = item.optString("artistName", "Artista desconhecido")
                val artwork = item.optString("artworkUrl100")
                    .replace("100x100bb", "300x300bb")
                MusicTrack(
                    title = title,
                    artist = artist,
                    album = item.optString("collectionName", ""),
                    artworkUrl = artwork,
                    previewUrl = preview
                )
            }
        } finally {
            connection.disconnect()
        }
    }
}
