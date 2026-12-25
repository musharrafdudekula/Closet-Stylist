package com.example.data

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val VOICE_TAG = "VoiceAudioService"
private const val TRANSCRIBE_MODEL = "gemini-3.5-flash-lite"
private const val MAX_AUDIO_BYTES = 18 * 1024 * 1024 // Stay safely below 20MB inline limit

/**
 * Records a short voice note into a temporary cache file (MPEG-4/AAC) and transcribes
 * it using Firebase AI Logic (`gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`).
 * Temporary audio files are always deleted immediately after transcription.
 */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    val isRecording: Boolean
        get() = recorder != null

    fun start(): Result<Unit> {
        stopAndDiscard()
        return try {
            val file = File.createTempFile("closet_voice_", ".m4a", context.cacheDir)
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(16_000)
            mr.setAudioEncodingBitRate(48_000)
            mr.setOutputFile(file.absolutePath)
            mr.setMaxDuration(60_000)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(VOICE_TAG, "Failed to start MediaRecorder", e)
            stopAndDiscard()
            Result.failure(IllegalStateException("Couldn't access the microphone."))
        }
    }

    /** Stops recording and returns the recorded bytes (and deletes the temp file). */
    fun stopAndReadBytes(): Result<ByteArray> {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr == null || file == null) {
            return Result.failure(IllegalStateException("No active recording."))
        }
        return try {
            try {
                mr.stop()
            } catch (e: RuntimeException) {
                Log.w(VOICE_TAG, "Recording was too short to stop cleanly", e)
                return Result.failure(IllegalStateException("Hold a little longer and try speaking again."))
            } finally {
                mr.reset()
                mr.release()
            }
            if (!file.exists() || file.length() == 0L) {
                return Result.failure(IllegalStateException("No audio was captured."))
            }
            if (file.length() > MAX_AUDIO_BYTES) {
                return Result.failure(IllegalStateException("That recording was too long. Keep it under a minute."))
            }
            Result.success(file.readBytes())
        } catch (e: Exception) {
            Log.e(VOICE_TAG, "Failed to read recorded audio", e)
            Result.failure(IllegalStateException("Couldn't read the recording."))
        } finally {
            runCatching { file.delete() }
        }
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
    }
}

object AudioTranscriber {
    private val transcribeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TRANSCRIBE_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    suspend fun transcribeMp4(audioBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        if (audioBytes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No audio was recorded."))
        }
        try {
            val prompt = content {
                inlineData(audioBytes, "audio/mp4")
                text(
                    "Transcribe what is said in this audio recording accurately. " +
                        "Output ONLY the spoken words with clean punctuation. " +
                        "If there is only silence or background noise, return an empty string.",
                )
            }
            val text = withTimeout(30_000L) {
                val buf = StringBuilder()
                transcribeModel.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString().trim()
            }
            Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(VOICE_TAG, "Audio transcription failed [${rootCauseLabel(e)}]", e)
            Result.failure(IllegalStateException(friendlyAiError(e, "Couldn't transcribe that recording.")))
        }
    }
}
