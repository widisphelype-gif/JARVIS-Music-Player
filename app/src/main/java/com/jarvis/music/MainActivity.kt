package com.jarvis.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.os.ParcelFileDescriptor
import android.media.AudioFormat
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedButton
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
import java.text.Normalizer

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var noiseAudioSource: NoiseReducedAudioSource? = null
    private var noiseAudioReadEnd: ParcelFileDescriptor? = null
    private var noiseCancellationEnabled by mutableStateOf(true)
    private var noiseCancellationStatus by mutableStateOf("Cancelamento de ruído preparado")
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
                JarvisModernScreen(
                    player = player!!,
                    listeningStatus = listeningStatus,
                    searchStatus = searchStatus,
                    musicResults = musicResults,
                    currentTrackName = currentTrackName,
                    isPlaying = isPlaying,
                    wakeWordEnabled = wakeWordEnabled,
                    noiseCancellationEnabled = noiseCancellationEnabled,
                    noiseCancellationStatus = noiseCancellationStatus,
                    onNoiseCancellationChanged = { enabled -> noiseCancellationEnabled = enabled; noiseCancellationStatus = if (enabled) "Redução de ruído ativada quando suportada" else "Redução de ruído desativada" },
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

    private fun searchMusic(query: String, autoPlayFirst: Boolean = false) {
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
                } else if (autoPlayFirst) {
                    playTrack(tracks.first())
                    "Encontrei ${tracks.size} resultados. Tocando a primeira opção."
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
                        override fun onEndOfSpeech() { listeningStatus = "Entendi sua fala, pesquisando..."; noiseAudioSource?.stopCapture() }
                        override fun onError(error: Int) {
                            stopNoiseAudioSource()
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
                            stopNoiseAudioSource()
                            val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.map { it.trim() }.orEmpty()
                            val phrase = candidates.firstOrNull { it.isNotBlank() }.orEmpty()
                            if (phrase.isBlank()) {
                                listeningStatus = "Não consegui entender. Tente novamente."
                                if (wakeWordEnabled) voiceHandler.postDelayed({
                                    if (wakeWordEnabled) startListening(!listeningForCommand)
                                }, 700)
                                return
                            }
                            val normalized = normalizeVoiceText(phrase)
                            if (wakeWordEnabled && !listeningForCommand) {
                                val wakeWords = listOf("jarvis", "javis", "jarves", "ja vis")
                                val found = wakeWords.mapNotNull { word ->
                                    normalized.indexOf(word).takeIf { it >= 0 }?.let { it to word.length }
                                }.minByOrNull { it.first }
                                if (found != null) {
                                    val commandAfterWake = normalized.substring(found.first + found.second).trim()
                                    if (commandAfterWake.isNotBlank()) {
                                        listeningForCommand = true
                                        listeningStatus = "Comando reconhecido: $commandAfterWake"
                                        handleVoiceCommand(commandAfterWake)
                                        listeningForCommand = false
                                        voiceHandler.postDelayed({
                                            if (wakeWordEnabled) startListening(true)
                                        }, 1_500)
                                    } else {
                                        listeningForCommand = true
                                        listeningStatus = "JARVIS ativado. Pode falar."
                                        say("Sim, senhor?")
                                        voiceHandler.postDelayed({
                                            if (wakeWordEnabled && listeningForCommand) startListening(false)
                                        }, 1_800)
                                    }
                                } else {
                                    listeningStatus = "Diga: Jarvis."
                                    voiceHandler.postDelayed({
                                        if (wakeWordEnabled && !listeningForCommand) startListening(true)
                                    }, 600)
                                }
                                return
                            }
                            listeningStatus = "Você disse: $phrase"
                            handleVoiceCommand(normalized)
                            if (wakeWordEnabled) {
                                listeningForCommand = false
                                voiceHandler.postDelayed({
                                    if (wakeWordEnabled) startListening(true)
                                }, 1_500)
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
            if (noiseCancellationEnabled && Build.VERSION.SDK_INT >= 33) {
                runCatching {
                    val source = NoiseReducedAudioSource()
                    val readEnd = source.start()
                    noiseAudioSource = source
                    noiseAudioReadEnd = readEnd
                    intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readEnd)
                    intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16_000)
                    noiseCancellationStatus = if (source.noiseSuppressorEnabled) "Cancelamento de ruído ativo" else "Microfone ativo; filtro do aparelho indisponível"
                }.onFailure {
                    stopNoiseAudioSource()
                    noiseCancellationStatus = "Usando redução de ruído padrão do Android"
                }
            } else if (noiseCancellationEnabled) {
                noiseCancellationStatus = "Usando processamento padrão do Android"
            }
            listeningStatus = "Conectando ao reconhecimento de voz..."
            speechRecognizer?.startListening(intent)
        } catch (exception: Exception) {
            listeningStatus = "Erro ao abrir o microfone. Tente novamente."
            speechRecognizer?.cancel()
        }
    }

    private fun stopNoiseAudioSource() {
        runCatching { noiseAudioSource?.stop() }
        noiseAudioSource = null
        runCatching { noiseAudioReadEnd?.close() }
        noiseAudioReadEnd = null
    }

    private fun normalizeVoiceText(value: String): String {
        return Normalizer.normalize(value.lowercase(Locale("pt", "BR")), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun handleVoiceCommand(command: String) {
        val clean = command.trim()
        val playPrefixes = listOf(
            "toca musica ", "toque musica ", "tocar musica ", "toca ", "toque ", "tocar ",
            "coloca ", "coloque ", "reproduz ", "reproduzir ", "quero ouvir ", "bota "
        )
        val playPrefix = playPrefixes.firstOrNull { clean.startsWith(it) }
        val requestedTrack = playPrefix?.let { clean.removePrefix(it).trim() }
            ?.removePrefix("musica ")?.removePrefix("a musica ")?.trim().orEmpty()

        when {
            listOf("pausa", "pause", "pausar", "para", "pare", "parar", "silencio",
                "desliga a musica", "desligar a musica", "chega de musica")
                .any { clean == it || clean.startsWith("$it ") } -> {
                player?.pause()
                isPlaying = false
                say("Música pausada.")
            }
            requestedTrack.isNotBlank() -> {
                searchMusic(requestedTrack, autoPlayFirst = true)
                say("Procurando $requestedTrack.")
            }
            listOf("continua", "continue", "continuar", "retoma", "retomar",
                "volta a tocar", "pode tocar", "play").any { clean == it } -> {
                val p = player
                if (p != null && p.mediaItemCount > 0) {
                    p.play()
                    isPlaying = true
                    say("Continuando a reprodução.")
                } else {
                    say("Ainda não escolhemos uma música. Diga: toca, seguido do nome da música.")
                }
            }
            clean == "o que esta tocando" || clean == "qual musica" || clean == "que musica" -> {
                say(currentTrackName)
            }
            listOf("pesquisa ", "pesquisar ", "procura ", "procurar ", "buscar ", "busca ")
                .any { clean.startsWith(it) } -> {
                val prefix = listOf("pesquisa ", "pesquisar ", "procura ", "procurar ", "buscar ", "busca ")
                    .first { clean.startsWith(it) }
                val query = clean.removePrefix(prefix).trim()
                if (query.isNotBlank()) {
                    searchMusic(query)
                    say("Pesquisando $query.")
                } else say("Qual música você quer pesquisar?")
            }
            else -> askJarvis(clean.removePrefix("jarvis ").trim())
        }
    }

    private fun askJarvis(prompt: String) {
        if (prompt.isBlank()) {
            say("Pode falar. O que você precisa?")
            return
        }
        listeningStatus = "JARVIS está pensando..."
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { AiAssistantApi.ask(this@MainActivity, prompt) }
            }.onSuccess { answer ->
                listeningStatus = "JARVIS respondeu."
                say(answer)
            }.onFailure { error ->
                val message = error.message ?: "Não consegui acessar a inteligência artificial."
                listeningStatus = message
                say(message)
                android.util.Log.e("JARVIS_AI", "AI request failed", error)
            }
        }
    }

    override fun onPause() {
        wakeWordEnabled = false
        listeningForCommand = false
        voiceHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        stopNoiseAudioSource()
        if (listeningStatus.startsWith("Ouvindo") || listeningStatus.startsWith("Estou ouvindo") ||
            listeningStatus.startsWith("Conectando")) listeningStatus = "Microfone desligado"
        super.onPause()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        stopNoiseAudioSource()
        tts?.stop()
        tts?.shutdown()
        player?.release()
        super.onDestroy()
    }
}

@Composable
private fun JarvisLegacyScreen(
    player: ExoPlayer,
    listeningStatus: String,
    searchStatus: String,
    musicResults: List<MusicTrack>,
    currentTrackName: String,
    isPlaying: Boolean,
    wakeWordEnabled: Boolean,
    noiseCancellationEnabled: Boolean,
    noiseCancellationStatus: String,
    onNoiseCancellationChanged: (Boolean) -> Unit,
    onListen: () -> Unit,
    onSearch: (String) -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onPickLocal: (android.net.Uri) -> Unit,
    onTogglePlayback: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onPickLocal(uri)
        }
    }
    val bg = Color(0xFF101114)
    val surface = Color(0xFF1C1D21)
    val muted = Color(0xFFB7B8C0)
    val accent = Color(0xFFB9A2FF)

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, secondary = Color(0xFF9ED9D2), background = bg, surface = surface)) {
        Scaffold(
            containerColor = bg,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onListen,
                    containerColor = if (wakeWordEnabled) accent else Color(0xFF34323D),
                    contentColor = Color.White
                ) { Icon(Icons.Default.Mic, contentDescription = "Ativar voz do JARVIS") }
            },
            bottomBar = {
                Column {
                    if (currentTrackName != "Nenhuma música selecionada") {
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFF292A30)).clickable { onTogglePlayback() }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(currentTrackName, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                Text(if (isPlaying) "Tocando agora" else "Pausado", color = muted, style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Reproduzir ou pausar", tint = accent)
                        }
                    }
                    NavigationBar(containerColor = Color(0xFF191A1E)) {
                        NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                        NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Search, null) }, label = { Text("Buscar") })
                        NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Biblioteca") })
                        NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ajustes") })
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("JARVIS", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text(listOf("Sua música, do seu jeito", "Encontre o que quer ouvir", "Sua coleção musical", "Personalize sua experiência")[selectedTab], color = muted)
                    }
                    Surface(shape = RoundedCornerShape(50), color = Color(0xFF292A30)) {
                        Icon(Icons.Default.Mic, contentDescription = "Voz", tint = accent, modifier = Modifier.padding(12.dp))
                    }
                }

                when (selectedTab) {
                    0 -> {
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF292633))) {
                            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("ASSISTENTE JARVIS", color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("O que vamos ouvir hoje?", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(if (wakeWordEnabled) "Palavra-chave ativa. Diga “Jarvis” para chamar o assistente." else "Toque no microfone para ativar a voz.", color = Color(0xFFD0CBDC))
                                Text(listeningStatus, color = accent, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick = onListen, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Mic, null)
                                    Text(if (wakeWordEnabled) "  Desativar voz" else "  Ativar “Jarvis”")
                                }
                            }
                        }
                        Text("ACESSO RÁPIDO", color = muted, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Card(Modifier.weight(1f).clickable { selectedTab = 1 }, colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Search, null, tint = accent)
                                    Text("Buscar músicas", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Encontre uma faixa", color = muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Card(Modifier.weight(1f).clickable { selectedTab = 2 }, colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.LibraryMusic, null, tint = accent)
                                    Text("Biblioteca", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Arquivos e contas", color = muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (currentTrackName != "Nenhuma música selecionada") {
                            Text("CONTINUAR OUVINDO", color = muted, fontWeight = FontWeight.Bold)
                            Card(Modifier.fillMaxWidth().clickable { onTogglePlayback() }, colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(20.dp)) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(currentTrackName, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text(if (isPlaying) "Em reprodução" else "Pausado", color = muted)
                                    }
                                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = accent)
                                }
                            }
                        }
                    }
                    1 -> {
                        Text("PESQUISAR", color = muted, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(24.dp), label = { Text("Música, artista ou álbum") })
                        Button(onClick = { onSearch(searchQuery) }, enabled = searchQuery.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Search, null)
                            Text("  Buscar")
                        }
                        Text(searchStatus, color = muted, style = MaterialTheme.typography.bodySmall)
                        musicResults.forEach { track ->
                            Card(onClick = { onPlayTrack(track) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(18.dp)) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AsyncImage(model = track.artworkUrl, contentDescription = "Capa da música", modifier = Modifier.height(58.dp).fillMaxWidth(0.18f))
                                    Column(Modifier.weight(1f)) {
                                        Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                        Text(track.artist, color = muted, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Icon(Icons.Default.PlayArrow, null, tint = accent)
                                }
                            }
                        }
                    }
                    2 -> {
                        Text("SUA BIBLIOTECA", color = muted, fontWeight = FontWeight.Bold)
                        Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.FolderOpen, null, tint = accent)
                                Text("Músicas do celular", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                Text("Escolha arquivos de áudio armazenados no aparelho.", color = muted)
                                Button(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir arquivos") }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("CONTAS CONECTADAS", color = accent, fontWeight = FontWeight.Bold)
                                Text("Spotify", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                Text("Conecte sua conta e veja os recursos liberados pela API.", color = muted)
                                Button(onClick = { context.startActivity(Intent(context, SpotifyActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("Conectar Spotify") }
                                Button(onClick = { context.startActivity(Intent(context, MusicServicesActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("Ver todos os serviços") }
                            }
                        }
                    }
                    else -> {
                        Text("PREFERÊNCIAS", color = muted, fontWeight = FontWeight.Bold)
                        Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Serviços de música", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                Text("Escolha e configure os serviços que deseja usar no JARVIS.", color = muted)
                                Button(onClick = { context.startActivity(Intent(context, MusicServicesActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("Gerenciar serviços") }
                                Button(onClick = { context.startActivity(Intent(context, SpotifyActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("Conta Spotify") }
                                Button(onClick = { context.startActivity(Intent(context, AiSettingsActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("Configurar inteligência artificial") }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("CONTROLE POR VOZ", color = accent, fontWeight = FontWeight.Bold)
                                Text("Diga “Jarvis” para chamar o assistente e depois fale seu comando.", color = muted)
                                Text(listeningStatus, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) { Text(if (wakeWordEnabled) "Desativar microfone" else "Ativar palavra-chave") }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(72.dp))
            }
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
