package com.jarvis.music

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.os.ParcelFileDescriptor
import java.io.FileOutputStream
import kotlin.concurrent.thread

/**
 * Captures mono 16 kHz PCM and passes it to Android speech recognition.
 * The platform NoiseSuppressor is attached to this AudioRecord session.
 */
class NoiseReducedAudioSource {
    private val sampleRate = 16_000
    private var recorder: AudioRecord? = null
    private var suppressor: NoiseSuppressor? = null
    private var input: ParcelFileDescriptor? = null
    private var output: ParcelFileDescriptor? = null
    private var writer: FileOutputStream? = null
    @Volatile private var running = false
    var noiseSuppressorEnabled: Boolean = false
        private set

    fun start(): ParcelFileDescriptor {
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        require(minBuffer > 0) { "Formato de áudio não suportado" }
        val pipe = ParcelFileDescriptor.createPipe()
        input = pipe[0]
        output = pipe[1]
        writer = FileOutputStream(output!!.fileDescriptor)

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, 4096)
        )
        check(audioRecord.state == AudioRecord.STATE_INITIALIZED) { "Não foi possível iniciar o microfone" }
        recorder = audioRecord

        if (NoiseSuppressor.isAvailable()) {
            suppressor = runCatching { NoiseSuppressor.create(audioRecord.audioSessionId) }.getOrNull()
            noiseSuppressorEnabled = runCatching {
                suppressor?.setEnabled(true) == android.media.audiofx.AudioEffect.SUCCESS
            }.getOrDefault(false)
        }

        audioRecord.startRecording()
        running = true
        thread(name = "JarvisNoiseCapture", isDaemon = true) {
            val buffer = ByteArray(maxOf(minBuffer, 2048))
            try {
                while (running) {
                    val count = audioRecord.read(buffer, 0, buffer.size)
                    if (count > 0) writer?.write(buffer, 0, count)
                    else if (count < 0) break
                }
            } catch (_: Exception) {
                // The recognizer may close its pipe when it finishes.
            } finally {
                runCatching { writer?.flush() }
            }
        }
        return input!!
    }

    fun stopCapture() {
        running = false
        runCatching { recorder?.stop() }
        runCatching { writer?.flush() }
        runCatching { writer?.close() }
        writer = null
        runCatching { output?.close() }
        output = null
        runCatching { suppressor?.release() }
        suppressor = null
        runCatching { recorder?.release() }
        recorder = null
    }

    fun stop() {
        stopCapture()
        runCatching { input?.close() }
        input = null
    }
}
