package com.jarvis.music

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.AuthorizationException
import net.openid.appauth.CodeVerifierUtil
import net.openid.appauth.ResponseTypeValues
import java.util.Locale

class SpotifyActivity : ComponentActivity() {
    private var authService: AuthorizationService? = null
    private var clientId by mutableStateOf("")
    private var status by mutableStateOf("Conecte sua conta Spotify para carregar sua biblioteca.")
    private var library by mutableStateOf<List<SpotifyLibraryItem>>(emptyList())
    private var isLoading by mutableStateOf(false)

    private val preferences by lazy { getSharedPreferences("jarvis_spotify", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clientId = preferences.getString("client_id", "").orEmpty()
        val savedToken = preferences.getString("access_token", null)
        if (!savedToken.isNullOrBlank()) {
            status = "Sessão salva. Atualizando sua biblioteca..."
            loadLibrary(savedToken)
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070B14)) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("SPOTIFY", color = Color(0xFF65D9FF), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Sua biblioteca dentro do JARVIS", color = Color(0xFF9EACC2))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Conectar conta", color = Color.White, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = clientId,
                                    onValueChange = { clientId = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Spotify Client ID") },
                                    placeholder = { Text("Cole aqui o Client ID do Spotify") }
                                )
                                Button(
                                    onClick = { saveClientId() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = clientId.isNotBlank()
                                ) { Text("Salvar Client ID") }
                                Button(
                                    onClick = { connectSpotify() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = clientId.isNotBlank()
                                ) { Text("Entrar com Spotify") }
                                Text(status, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sua biblioteca", color = Color.White, fontWeight = FontWeight.Bold)
                            if (isLoading) Text("Carregando...", color = Color(0xFF65D9FF))
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (library.isEmpty()) {
                                item {
                                    Text(
                                        "Suas playlists e músicas curtidas vão aparecer aqui depois do login.",
                                        color = Color(0xFF9EACC2)
                                    )
                                }
                            }
                            items(library) { item ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AsyncImage(
                                            model = item.imageUrl.takeIf { it.startsWith("https://") },
                                            contentDescription = item.name,
                                            modifier = Modifier.height(58.dp).weight(0.22f)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                            Text(item.detail, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        handleAuthorizationResponse(intent)
    }

    private fun saveClientId() {
        clientId = clientId.trim()
        preferences.edit().putString("client_id", clientId).apply()
        status = "Client ID salvo. Agora você pode conectar o Spotify."
    }

    private fun connectSpotify() {
        val id = clientId.trim()
        if (id.isBlank()) {
            status = "Primeiro informe o Spotify Client ID."
            return
        }
        saveClientId()
        try {
            val serviceConfig = AuthorizationServiceConfiguration(
                Uri.parse("https://accounts.spotify.com/authorize"),
                Uri.parse("https://accounts.spotify.com/api/token")
            )
            val verifier = CodeVerifierUtil.generateRandomCodeVerifier()
            val challenge = CodeVerifierUtil.deriveCodeVerifierChallenge(verifier)
            val request = AuthorizationRequest.Builder(
                serviceConfig,
                id,
                ResponseTypeValues.CODE,
                Uri.parse(REDIRECT_URI)
            )
                .setScopes(
                    "user-read-private",
                    "playlist-read-private",
                    "playlist-read-collaborative",
                    "user-library-read"
                )
                .setCodeVerifier(verifier, challenge, "S256")
                .build()

            authService?.dispose()
            authService = AuthorizationService(this)
            val callbackIntent = Intent(this, SpotifyActivity::class.java).apply {
                action = ACTION_SPOTIFY_AUTH
            }
            val callback = PendingIntent.getActivity(
                this,
                7401,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            status = "Abrindo a página segura de login do Spotify..."
            authService?.performAuthorizationRequest(request, callback)
        } catch (error: Exception) {
            status = "Não consegui abrir o login: ${error.localizedMessage ?: "erro desconhecido"}"
        }
    }

    private fun handleAuthorizationResponse(data: Intent?) {
        if (data?.action != ACTION_SPOTIFY_AUTH) return
        val response = AuthorizationResponse.fromIntent(data)
        val exception = AuthorizationException.fromIntent(data)
        if (response == null) {
            status = exception?.errorDescription ?: "Login cancelado ou não autorizado."
            return
        }
        status = "Login autorizado. Carregando sua biblioteca..."
        val service = authService ?: AuthorizationService(this).also { authService = it }
        service.performTokenRequest(response.createTokenExchangeRequest()) { tokenResponse, tokenException ->
            runOnUiThread {
                if (tokenResponse?.accessToken.isNullOrBlank()) {
                    status = tokenException?.errorDescription ?: "Não foi possível concluir a conexão."
                    return@runOnUiThread
                }
                preferences.edit()
                    .putString("access_token", tokenResponse?.accessToken)
                    .putString("refresh_token", tokenResponse?.refreshToken)
                    .putLong("expires_at", tokenResponse?.accessTokenExpirationTime ?: 0L)
                    .apply()
                status = "Spotify conectado! Buscando playlists e curtidas..."
                tokenResponse?.accessToken?.let { loadLibrary(it) }
            }
        }
    }

    private fun loadLibrary(token: String) {
        isLoading = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { SpotifyApi.fetchLibrary(token) }
            }.onSuccess { items ->
                library = items
                status = if (items.isEmpty()) {
                    "Conectado, mas sua biblioteca está vazia ou não foi liberada pela conta."
                } else {
                    "${items.count { it.kind == "playlist" }} playlists e ${items.count { it.kind == "track" }} músicas curtidas carregadas."
                }
            }.onFailure { error ->
                status = "Falha ao carregar biblioteca: ${error.message ?: error.javaClass.simpleName}"
                android.util.Log.e("JARVIS_SPOTIFY", "Spotify library request failed", error)
            }
            isLoading = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthorizationResponse(intent)
    }

    override fun onDestroy() {
        authService?.dispose()
        authService = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_SPOTIFY_AUTH = "com.jarvis.music.SPOTIFY_AUTH_RESPONSE"
        private const val REDIRECT_URI = "com.jarvis.music://spotify-callback"
    }
}
