package com.jarvis.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var listeningStatus by mutableStateOf("Microfone desligado")
    private var micPermissionLauncher: androidx.activity.result.ActivityResultLauncher<String>? = null
    private lateinit var youtubeAuthorizationLauncher: ActivityResultLauncher<IntentSenderRequest>
    private var youtubeAccessToken: String? = null
    private var youtubeConnected by mutableStateOf(false)
    private var youtubeStatus by mutableStateOf("Conecte sua conta Google.")
    private var youtubeEntries by mutableStateOf<List<YouTubeEntry>>(emptyList())
    private var youtubeSection by mutableStateOf("Curtidas")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        micPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startListening()
            else {
                listeningStatus = "Permissão do microfone negada"
                say("Preciso da permissão do microfone para ouvir você.")
            }
        }

        youtubeAuthorizationLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val resultIntent = result.data
            if (resultIntent != null) {
                runCatching {
                    Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(resultIntent)
                }.onSuccess { authorization ->
                    acceptYouTubeToken(authorization.accessToken)
                }.onFailure { error ->
                    val statusCode = (error as? com.google.android.gms.common.api.ApiException)?.statusCode
                    android.util.Log.e("JARVIS_YOUTUBE_AUTH", "Google authorization failed", error)
                    youtubeStatus = when (statusCode) {
                        10 -> "OAuth incorreto (erro 10). Confira pacote e SHA-1 no Google Cloud."
                        12501 -> "O Google informou que o login foi cancelado."
                        null -> "Falha na autorização Google: ${error.message ?: "erro desconhecido"}"
                        else -> "Google recusou a autorização (código $statusCode)."
                    }
                }
            } else {
                android.util.Log.w("JARVIS_YOUTUBE_AUTH", "Authorization returned no data; resultCode=${result.resultCode}")
                youtubeStatus = if (result.resultCode == RESULT_CANCELED) {
                    "Google fechou a autorização sem retorno. Confira o OAuth Android (pacote + SHA-1)."
                } else {
                    "A autorização terminou sem dados (código ${result.resultCode})."
                }
            }
        }

        player = ExoPlayer.Builder(this).build()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("pt", "BR"))
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    listeningStatus = "Voz em português não disponível neste aparelho"
                }
            }
        }

        setContent {
            JarvisTheme {
                JarvisScreen(
                    player = player!!,
                    listeningStatus = listeningStatus,
                    onListen = { startListening() },
                    youtubeStatus = youtubeStatus,
                    youtubeConnected = youtubeConnected,
                    youtubeEntries = youtubeEntries,
                    youtubeSection = youtubeSection,
                    onConnectYouTube = { connectYouTube() },
                    onLoadYouTubeSection = { loadYouTubeSection(it) },
                    onOpenYouTubeItem = { openYouTubeItem(it) },
                    onDisconnectYouTube = { disconnectYouTube() }
                )
            }
        }
    }

    private fun connectYouTube() {
        youtubeStatus = "Abrindo autorização segura do Google..."
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/youtube.readonly")))
            .build()
        Identity.getAuthorizationClient(this).authorize(request)
            .addOnSuccessListener { authorization ->
                if (authorization.hasResolution()) {
                    val pending = authorization.pendingIntent
                    if (pending != null) youtubeAuthorizationLauncher.launch(
                        IntentSenderRequest.Builder(pending.intentSender).build()
                    ) else youtubeStatus = "O Google não retornou a tela de autorização."
                } else acceptYouTubeToken(authorization.accessToken)
            }
            .addOnFailureListener { youtubeStatus = "Falha no login. Confira a configuração OAuth do Google Cloud." }
    }

    private fun acceptYouTubeToken(token: String?) {
        if (token.isNullOrBlank()) {
            youtubeStatus = "O Google não forneceu acesso. Tente novamente."
            return
        }
        youtubeAccessToken = token
        youtubeConnected = true
        youtubeStatus = "Conta conectada. Carregando curtidas..."
        loadYouTubeSection("Curtidas")
    }

    private fun loadYouTubeSection(section: String) {
        youtubeSection = section
        val token = youtubeAccessToken
        if (token.isNullOrBlank()) {
            youtubeStatus = "Conecte sua conta Google primeiro."
            return
        }
        youtubeStatus = "Carregando $section..."
        lifecycleScope.launch {
            runCatching { withContext(Dispatchers.IO) { YouTubeApi.loadSection(token, section) } }
                .onSuccess {
                    youtubeEntries = it
                    youtubeStatus = if (it.isEmpty()) "Nenhum item encontrado." else "${it.size} itens carregados."
                }
                .onFailure { youtubeStatus = "Falha ao carregar. Confira se a YouTube Data API v3 está ativada." }
        }
    }

    private fun openYouTubeItem(entry: YouTubeEntry) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(entry.url))) }
    }

    private fun disconnectYouTube() {
        val token = youtubeAccessToken
        if (!token.isNullOrBlank()) {
            runCatching { Identity.getAuthorizationClient(this).clearToken(ClearTokenRequest.builder().setToken(token).build()) }
        }
        youtubeAccessToken = null
        youtubeConnected = false
        youtubeEntries = emptyList()
        youtubeStatus = "Sessão encerrada neste app."
    }

    private fun say(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            listeningStatus = "Reconhecimento de voz indisponível"
            say("O reconhecimento de voz não está disponível neste aparelho.")
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            listeningStatus = "Aguardando permissão do microfone"
            micPermissionLauncher?.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
                    recognizer.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            listeningStatus = "Estou ouvindo... fale agora"
                        }

                        override fun onBeginningOfSpeech() {
                            listeningStatus = "Ouvindo sua voz..."
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            // O Android controla automaticamente o ganho do microfone.
                        }
                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            listeningStatus = "Entendi sua fala, processando..."
                        }

                        override fun onError(error: Int) {
                            listeningStatus = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Erro no áudio. Verifique o microfone."
                                SpeechRecognizer.ERROR_CLIENT -> "Falha ao iniciar. Toque para tentar novamente."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão do microfone necessária."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "Sem conexão com a internet para reconhecer a voz."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Não reconheci a frase. Fale normalmente e confira se o microfone está desobstruído."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O microfone está ocupado. Tente novamente."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Toque e fale logo depois."
                                else -> "Não consegui ouvir. Toque para tentar novamente."
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val phrase = matches?.firstOrNull()?.trim().orEmpty()
                            if (phrase.isBlank()) {
                                listeningStatus = "Não consegui entender. Tente de novo."
                                return
                            }
                            listeningStatus = "Você disse: $phrase"
                            handleVoiceCommand(phrase.lowercase(Locale("pt", "BR")))
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                            if (!partial.isNullOrBlank()) listeningStatus = "Ouvindo: $partial"
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
                // Usa reconhecimento online quando disponível para melhorar a compreensão da fala.
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }

            listeningStatus = "Conectando ao reconhecimento de voz..."
            speechRecognizer?.startListening(intent)
        } catch (exception: Exception) {
            listeningStatus = "Erro ao abrir o microfone. Tente novamente."
            speechRecognizer?.cancel()
        }
    }

    private fun handleVoiceCommand(command: String) {
        val p = player ?: return
        when {
            listOf("pausa", "pause", "pausar", "para", "pare", "parar", "silêncio", "silencio",
                "desliga a música", "desligar a música", "chega de música").any { it in command } -> {
                p.pause()
                say("Música pausada.")
            }
            listOf("continua", "continue", "continuar", "retoma", "retomar", "volta a tocar",
                "toca", "toque", "pode tocar", "reproduzir").any { it in command } -> {
                p.play()
                say("Continuando.")
            }
            "o que está tocando" in command || "qual música" in command || "que música" in command -> {
                say(p.mediaMetadata.title?.toString() ?: "Ainda não tem música selecionada.")
            }
            else -> say("Não entendi esse comando. Você pode pedir para pausar ou continuar.")
        }
    }

    override fun onPause() {
        speechRecognizer?.cancel()
        if (listeningStatus.startsWith("Ouvindo") || listeningStatus.startsWith("Estou ouvindo") ||
            listeningStatus.startsWith("Conectando")) {
            listeningStatus = "Microfone desligado"
        }
        super.onPause()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        player?.release()
        super.onDestroy()
    }
}

@Composable
private fun JarvisScreen(
    player: ExoPlayer,
    listeningStatus: String,
    onListen: () -> Unit,
    youtubeStatus: String,
    youtubeConnected: Boolean,
    youtubeEntries: List<YouTubeEntry>,
    youtubeSection: String,
    onConnectYouTube: () -> Unit,
    onLoadYouTubeSection: (String) -> Unit,
    onOpenYouTubeItem: (YouTubeEntry) -> Unit,
    onDisconnectYouTube: () -> Unit
) {
    var songName by remember { mutableStateOf("Nenhuma música selecionada") }
    var isPlaying by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var youtubeQuery by remember { mutableStateOf("") }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            songName = uri.lastPathSegment?.substringAfterLast('/') ?: "Áudio selecionado"
            player.play()
            isPlaying = true
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070B14)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("J.A.R.V.I.S.", color = Color(0xFF65D9FF), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("AI MUSIC SYSTEM", color = Color(0xFF8A9BB5), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(32.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(Modifier.padding(22.dp)) {
                    Text("TOCANDO AGORA", color = Color(0xFF65D9FF), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(10.dp))
                    Text(songName, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(if (isPlaying) "Reprodução ativa" else "Aguardando reprodução", color = Color(0xFF9EACC2))
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Text("  Música")
                        }
                        Button(onClick = {
                            if (player.isPlaying) { player.pause(); isPlaying = false }
                            else { player.play(); isPlaying = true }
                        }, modifier = Modifier.weight(1f)) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Text(if (isPlaying) " Pausar" else " Tocar")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { showSettings = !showSettings }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Text(if (showSettings) "  Fechar configurações" else "  Configurações")
            }
            if (showSettings) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("CONEXÕES", color = Color(0xFF65D9FF), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        Text("YouTube · Sua conta", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("Entre pelo login oficial do Google para acessar seus dados.", color = Color(0xFF9EACC2))
                        if (!youtubeConnected) {
                            Button(onClick = onConnectYouTube, modifier = Modifier.fillMaxWidth()) {
                                Text("Entrar com Google")
                            }
                            Text(youtubeStatus, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Conta conectada", color = Color(0xFF65D9FF))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("Curtidas", "Playlists", "Inscrições", "Perfil").forEach { section ->
                                    Button(onClick = { onLoadYouTubeSection(section) }, modifier = Modifier.weight(1f)) {
                                        Text(section, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Text("Seção: $youtubeSection", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(youtubeStatus, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                            youtubeEntries.forEach { entry ->
                                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1A293D))) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(entry.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        if (entry.subtitle.isNotBlank()) Text(entry.subtitle, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                                        Button(onClick = { onOpenYouTubeItem(entry) }) { Text("Abrir no YouTube") }
                                    }
                                }
                            }
                            Button(onClick = onDisconnectYouTube, modifier = Modifier.fillMaxWidth()) {
                                Text("Desconectar deste app")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = youtubeQuery,
                            onValueChange = { youtubeQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Nome da música ou vídeo") },
                            placeholder = { Text("Ex.: música para estudar") }
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val query = android.net.Uri.encode(youtubeQuery.trim())
                                if (query.isNotEmpty()) {
                                    val url = "https://www.youtube.com/results?search_query=$query"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                }
                            },
                            enabled = youtubeQuery.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Text("  Pesquisar no YouTube")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Text("  Falar com JARVIS")
            }
            Spacer(Modifier.height(10.dp))
            Text(
                listeningStatus,
                color = if (listeningStatus.contains("ouvindo", ignoreCase = true)) Color(0xFF65D9FF) else Color(0xFF9EACC2),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(6.dp))
            Text("O microfone só é ativado quando você toca no botão.", color = Color(0xFF8292AA), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF65D9FF),
            background = Color(0xFF070B14),
            surface = Color(0xFF111B2B)
        ),
        content = content
    )
}
