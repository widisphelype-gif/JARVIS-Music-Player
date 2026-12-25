package com.jarvis.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var listeningStatus by mutableStateOf("Microfone desligado")
    private var micPermissionLauncher: androidx.activity.result.ActivityResultLauncher<String>? = null
    private var musicResults by mutableStateOf<List<MusicTrack>>(emptyList())
    private var searchStatus by mutableStateOf("Pesquise uma música ou peça ao JARVIS por voz.")
    private var currentTrackName by mutableStateOf("Nenhuma música selecionada")
    private var isPlaying by mutableStateOf(false)
    private var wakeWordEnabled by mutableStateOf(false)
    private var listeningForCommand = false
    private val voiceHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        micPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                if (wakeWordEnabled) startListening(true) else startListening()
            }
            else {
                listeningStatus = "Permissão do microfone negada"
                say("Preciso da permissão do microfone para ouvir você.")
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
                    searchStatus = searchStatus,
                    musicResults = musicResults,
                    currentTrackName = currentTrackName,
                    isPlaying = isPlaying,
                    wakeWordEnabled = wakeWordEnabled,
                    onListen = { toggleWakeWordMode() },
                    onSearch = { searchMusic(it) },
                    onPlayTrack = { playTrack(it) },
                    onPickLocal = { uri ->
                        player?.setMediaItem(MediaItem.fromUri(uri))
                        player?.prepare()
                        currentTrackName = uri.lastPathSegment?.substringAfterLast('/') ?: "Áudio local"
                        player?.play()
                        isPlaying = true
                        say("Tocando sua música.")
                    },
                    onTogglePlayback = { togglePlayback() }
                )
            }
        }
    }

    private fun searchMusic(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return
        searchStatus = "Pesquisando músicas..."
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { MusicSearchApi.search(cleanQuery) }
            }.onSuccess { tracks ->
                musicResults = tracks
                searchStatus = if (tracks.isEmpty()) {
                    "Não encontrei resultados com prévia disponível. Tente outro nome."
                } else {
                    "${tracks.size} resultados. Toque em uma música para ouvir a prévia."
                }
            }.onFailure { error ->
                searchStatus = "Não foi possível pesquisar. Verifique sua internet e tente novamente."
                android.util.Log.e("JARVIS_SEARCH", "Music search failed", error)
            }
        }
    }

    private fun playTrack(track: MusicTrack) {
        val p = player ?: return
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(android.net.Uri.parse(track.artworkUrl))
            .build()
        p.setMediaItem(
            MediaItem.Builder()
                .setUri(track.previewUrl)
                .setMediaMetadata(metadata)
                .build()
        )
        p.prepare()
        p.play()
        currentTrackName = "${track.title} — ${track.artist}"
        isPlaying = true
        say("Tocando prévia de ${track.title}.")
    }

    private fun togglePlayback() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
            isPlaying = false
            say("Música pausada.")
        } else {
            p.play()
            isPlaying = true
            say("Continuando.")
        }
    }

    private fun say(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun toggleWakeWordMode() {
        wakeWordEnabled = !wakeWordEnabled
        listeningForCommand = false
        if (wakeWordEnabled) {
            listeningStatus = "Modo palavra-chave ativo. Diga: Jarvis."
            startListening(true)
        } else {
            speechRecognizer?.cancel()
            listeningStatus = "Palavra-chave desativada"
        }
    }

    private fun startListening(forWakeWord: Boolean = false) {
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
                        override fun onReadyForSpeech(params: Bundle?) { listeningStatus = "Estou ouvindo... fale agora" }
                        override fun onBeginningOfSpeech() { listeningStatus = "Ouvindo sua voz..." }
                        override fun onRmsChanged(rmsdB: Float) = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() { listeningStatus = "Entendi sua fala, pesquisando..." }
                        override fun onError(error: Int) {
                            listeningStatus = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Erro no áudio. Verifique o microfone."
                                SpeechRecognizer.ERROR_CLIENT -> "Falha ao iniciar. Toque para tentar novamente."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão do microfone necessária."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem conexão para reconhecer a voz."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Não reconheci a frase. Tente novamente."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O microfone está ocupado. Tente novamente."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Toque e fale logo depois."
                                else -> "Não consegui ouvir. Toque para tentar novamente."
                            }
                            if (wakeWordEnabled) {
                                voiceHandler.postDelayed({
                                    if (wakeWordEnabled) startListening(!listeningForCommand)
                                }, 900)
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()?.trim().orEmpty()
                            if (phrase.isBlank()) {
                                listeningStatus = "Não consegui entender. Tente de novo."
                                return
                            }
                            val normalized = phrase.lowercase(Locale("pt", "BR"))
                            if (wakeWordEnabled && !listeningForCommand) {
                                val wakeDetected = listOf("jarvis", "já vis", "javis", "jarves").any { it in normalized }
                                if (wakeDetected) {
                                    listeningForCommand = true
                                    listeningStatus = "JARVIS ativado. Pode falar."
                                    say("Sim, senhor?")
                                    voiceHandler.postDelayed({
                                        if (wakeWordEnabled && listeningForCommand) startListening(false)
                                    }, 1_100)
                                } else {
                                    listeningStatus = "Diga: Jarvis."
                                    voiceHandler.postDelayed({
                                        if (wakeWordEnabled && !listeningForCommand) startListening(true)
                                    }, 500)
                                }
                                return
                            }
                            listeningStatus = "Você disse: $phrase"
                            handleVoiceCommand(normalized)
                            if (wakeWordEnabled) {
                                listeningForCommand = false
                                voiceHandler.postDelayed({
                                    if (wakeWordEnabled) startListening(true)
                                }, 1_200)
                            }
                        }
                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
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
        when {
            listOf("pausa", "pause", "pausar", "para", "pare", "parar", "silêncio", "silencio",
                "desliga a música", "desligar a música", "chega de música").any { it in command } -> {
                player?.pause()
                isPlaying = false
                say("Música pausada.")
            }
            listOf("continua", "continue", "continuar", "retoma", "retomar", "volta a tocar",
                "toca", "toque", "pode tocar", "reproduzir").any { it in command } -> {
                player?.play()
                isPlaying = true
                say("Continuando.")
            }
            "o que está tocando" in command || "qual música" in command || "que música" in command -> {
                say(currentTrackName)
            }
            command.startsWith("pesquisa ") || command.startsWith("pesquisar ") ||
                command.startsWith("procura ") || command.startsWith("procurar ") ||
                command.startsWith("buscar ") || command.startsWith("busca ") -> {
                val query = command.substringAfter(' ').trim()
                if (query.isNotBlank()) {
                    searchMusic(query)
                    say("Pesquisando $query.")
                } else say("Qual música você quer pesquisar?")
            }
            else -> {
                searchMusic(command.removePrefix("jarvis").trim())
                say("Vou pesquisar isso para você.")
            }
        }
    }

    override fun onPause() {
        wakeWordEnabled = false
        listeningForCommand = false
        voiceHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        if (listeningStatus.startsWith("Ouvindo") || listeningStatus.startsWith("Estou ouvindo") ||
            listeningStatus.startsWith("Conectando")) listeningStatus = "Microfone desligado"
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
    searchStatus: String,
    musicResults: List<MusicTrack>,
    currentTrackName: String,
    isPlaying: Boolean,
    wakeWordEnabled: Boolean,
    onListen: () -> Unit,
    onSearch: (String) -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onPickLocal: (android.net.Uri) -> Unit,
    onTogglePlayback: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onPickLocal(uri)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070B14)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("J.A.R.V.I.S.", color = Color(0xFF65D9FF), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("AI MUSIC SYSTEM", color = Color(0xFF8A9BB5), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { context.startActivity(Intent(context, MusicServicesActivity::class.java)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Configurações • Serviços de música")
            }
            Button(
                onClick = { context.startActivity(Intent(context, SpotifyActivity::class.java)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Spotify • Minha biblioteca")
            }
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("TOCANDO AGORA", color = Color(0xFF65D9FF), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(currentTrackName, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(if (isPlaying) "Reprodução ativa" else "Aguardando reprodução", color = Color(0xFF9EACC2))
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Text("  Arquivos")
                        }
                        Button(onClick = onTogglePlayback, modifier = Modifier.weight(1f)) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Text(if (isPlaying) " Pausar" else " Tocar")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111B2B)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("PESQUISAR MÚSICAS", color = Color(0xFF65D9FF), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Nome da música ou artista") },
                        placeholder = { Text("Ex.: The Weeknd") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onSearch(searchQuery) },
                        enabled = searchQuery.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Text("  Pesquisar dentro do JARVIS")
                    }
                    Text(searchStatus, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(musicResults) { track ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A293D)),
                                shape = RoundedCornerShape(14.dp),
                                onClick = { onPlayTrack(track) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AsyncImage(
                                        model = track.artworkUrl,
                                        contentDescription = "Capa de ${track.title}",
                                        modifier = Modifier.height(58.dp).fillMaxWidth(0.18f)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                        Text(track.artist, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                                        Text("Ouvir prévia", color = Color(0xFF65D9FF), style = MaterialTheme.typography.labelSmall)
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Tocar prévia", tint = Color(0xFF65D9FF))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Text(if (wakeWordEnabled) "  Desativar palavra-chave" else "  Ativar: diga Jarvis")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                listeningStatus,
                color = if (listeningStatus.contains("ouvindo", ignoreCase = true)) Color(0xFF65D9FF) else Color(0xFF9EACC2),
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Exemplo: diga 'pesquisa músicas do The Weeknd'.", color = Color(0xFF8292AA), style = MaterialTheme.typography.bodySmall)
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
