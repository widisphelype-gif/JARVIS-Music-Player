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
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("pt", "BR")
        }
        setContent {
            JarvisTheme {
                JarvisScreen(
                    player = player!!,
                    onSpeak = { say(it) },
                    onListen = { startListening() }
                )
            }
        }
    }

    private fun say(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("O reconhecimento de voz não está disponível neste aparelho.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) { }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onResults(results: Bundle?) {
                    val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty().lowercase(Locale("pt", "BR"))
                    handleVoiceCommand(phrase)
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer.startListening(intent)
        }
    }

    private fun handleVoiceCommand(command: String) {
        val p = player ?: return
        when {
            listOf("pausa", "pause", "para", "pare", "silêncio", "desliga a música").any { it in command } -> {
                p.pause(); say("Música pausada.")
            }
            listOf("continua", "continue", "retoma", "volta a tocar", "toque").any { it in command } -> {
                p.play(); say("Continuando.")
            }
            "o que está tocando" in command || "qual música" in command -> {
                say(p.mediaMetadata.title?.toString() ?: "Ainda não tem música selecionada.")
            }
            else -> say("Não entendi esse comando. Você pode pedir para pausar ou continuar.")
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        player?.release()
        super.onDestroy()
    }
}

@Composable
private fun JarvisScreen(
    player: ExoPlayer,
    onSpeak: (String) -> Unit,
    onListen: () -> Unit
) {
    var songName by remember { mutableStateOf("Nenhuma música selecionada") }
    var isPlaying by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            songName = uri.lastPathSegment?.substringAfterLast('/') ?: "Áudio selecionado"
            player.play()
            isPlaying = true
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070B14)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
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
            Spacer(Modifier.height(24.dp))
            Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Text("  Falar com JARVIS")
            }
            Spacer(Modifier.height(8.dp))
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
