package com.jarvis.music

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SpotifyLibraryItem(
    val name: String,
    val detail: String,
    val imageUrl: String,
    val uri: String,
    val kind: String
)

object SpotifyApi {
    fun fetchLibrary(accessToken: String): List<SpotifyLibraryItem> {
        val items = mutableListOf<SpotifyLibraryItem>()
        fetchJson("https://api.spotify.com/v1/me/playlists?limit=50", accessToken)
            .optJSONArray("items")?.let { array ->
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val images = item.optJSONArray("images")
                    val image = images?.optJSONObject(0)?.optString("url").orEmpty()
                    items += SpotifyLibraryItem(
                        name = item.optString("name", "Playlist"),
                        detail = "Playlist • ${item.optJSONObject("tracks")?.optInt("total", 0) ?: 0} músicas",
                        imageUrl = image,
                        uri = item.optString("uri"),
                        kind = "playlist"
                    )
                }
            }

        fetchJson("https://api.spotify.com/v1/me/tracks?limit=50", accessToken)
            .optJSONArray("items")?.let { array ->
                for (i in 0 until array.length()) {
                    val track = array.optJSONObject(i)?.optJSONObject("track") ?: continue
                    val album = track.optJSONObject("album")
                    val images = album?.optJSONArray("images")
                    val image = images?.optJSONObject(0)?.optString("url").orEmpty()
                    val artist = track.optJSONArray("artists")?.optJSONObject(0)?.optString("name")
                        ?: "Artista desconhecido"
                    items += SpotifyLibraryItem(
                        name = track.optString("name", "Música"),
                        detail = "Curtida • $artist",
                        imageUrl = image,
                        uri = track.optString("uri"),
                        kind = "track"
                    )
                }
            }
        return items
    }

    private fun fetchJson(url: String, accessToken: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Spotify API HTTP $code: $body")
            }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
