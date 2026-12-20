package com.futo.platformplayer.compose.recognition

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.sqrt

internal data class RecognizedSong(val title: String, val artist: String, val artwork: String) {
    val query get() = "$artist $title".trim()
}
internal fun parseRecognizedSong(json: JSONObject): RecognizedSong? {
    val track = json.optJSONObject("track") ?: return null
    val title = track.optString("title").trim().take(300)
    if (title.isBlank()) return null
    val image = track.optJSONObject("images")?.let { it.optString("coverarthq").ifBlank { it.optString("coverart") } }.orEmpty()
    return RecognizedSong(title, track.optString("subtitle").take(300), image.takeIf { it.startsWith("https://") }.orEmpty())
}
internal class MicrophoneSilent : IOException("No usable microphone signal")

/** Raise quiet PCM before peak extraction. Never change media volume or amplify digital silence. */
internal class CaptureGain {
    private var gain = 1.0
    fun apply(samples: ShortArray, rms: Double) {
        if (rms < 2) return
        val peak = samples.maxOf { kotlin.math.abs(it.toInt()) }.coerceAtLeast(1)
        val target = (2200 / rms).coerceIn(1.0, 12.0)
        gain = minOf(gain + (target - gain) * .12, 32767.0 / peak)
        for (i in samples.indices) samples[i] = (samples[i] * gain).toInt().toShort()
    }
}

internal class SongRecognitionClient {
    companion object { private val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS).build()
    }

    @SuppressLint("MissingPermission")
    suspend fun recognize(onLevel: (RecognitionAudioFrame) -> Unit, onSearching: () -> Unit): RecognizedSong? = withContext(Dispatchers.IO) {
        var heard = false
        repeat(2) { attempt ->
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            check(min > 0) { "Microphone format unavailable" }
            val source = if (attempt == 0) MediaRecorder.AudioSource.MIC else MediaRecorder.AudioSource.VOICE_RECOGNITION
            val fingerprint = SongFingerprint()
            val gain = CaptureGain()
            var meaningful = 0
            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(source, 16000, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 16384))
                check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
                recorder.startRecording()
                check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone did not start" }
                val deadline = android.os.SystemClock.elapsedRealtime() + 8500
                val chunk = ShortArray(512)
                var filled = 0; var total = 0
                while (total < 16000 * 6) {
                    currentCoroutineContext().ensureActive()
                    if (android.os.SystemClock.elapsedRealtime() >= deadline) throw MicrophoneSilent()
                    val n = recorder.read(chunk, filled, chunk.size - filled, AudioRecord.READ_NON_BLOCKING)
                    if (n == 0) { delay(8); continue }
                    check(n > 0) { "Microphone read failed ($n)" }
                    filled += n
                    if (filled == chunk.size) {
                        val rms = sqrt(chunk.sumOf { it.toDouble() * it } / chunk.size)
                        if (rms >= 3) meaningful++
                        if (total >= 24000 && meaningful == 0) break
                        gain.apply(chunk, rms)
                        fingerprint.feed(chunk)
                        onLevel(RecognitionAudioFrame(recognitionDisplayLevel(rms), fingerprint.visualSpectrum()))
                        total += filled; filled = 0
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                if (failure is SecurityException) throw failure
                com.futo.platformplayer.compose.diagnostics.DiagnosticLog.w("SongRecognition", "Microphone capture failed", failure)
                if (attempt == 1) throw MicrophoneSilent()
                return@repeat
            } finally {
                runCatching { recorder?.stop() }; recorder?.release(); onLevel(RecognitionAudioFrame.Silence)
            }
            currentCoroutineContext().ensureActive()
            if (meaningful < 8) {
                if (attempt == 1 && !heard) throw MicrophoneSilent()
                return@repeat
            }
            heard = true
            onSearching()
            lookup(fingerprint)?.let { return@withContext it }
        }
        null
    }

    internal suspend fun lookup(fingerprint: SongFingerprint): RecognizedSong? = withContext(Dispatchers.IO) {
            val time = System.currentTimeMillis()
            val data = JSONObject().put("signature", JSONObject().put("samplems", fingerprint.durationMs)
                .put("timestamp", time).put("uri", fingerprint.uri())).put("timestamp", time)
                .put("timezone", java.util.TimeZone.getDefault().id)
            val url = "https://amp.shazam.com/discovery/v5/en/US/android/-/tag/${UUID.randomUUID()}/${UUID.randomUUID()}?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"
            val request = Request.Builder().url(url).header("User-Agent", "Shazam/14.1.0 (Android)")
                .post(data.toString().toRequestBody("application/json".toMediaType())).build()
            val json = suspendCancellableCoroutine<JSONObject> { continuation ->
                val call = client.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) { if (continuation.isActive) continuation.resumeWithException(e) }
                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            try {
                                check(it.isSuccessful) { "Recognition HTTP ${it.code}" }
                                val body = it.body ?: error("Empty recognition response")
                                val bytes = body.byteStream().use { stream ->
                                    val output = java.io.ByteArrayOutputStream()
                                    val buffer = ByteArray(8192)
                                    while (output.size() <= 1_000_000) {
                                        val n = stream.read(buffer, 0, minOf(buffer.size, 1_000_001 - output.size()))
                                        if (n < 0) break
                                        output.write(buffer, 0, n)
                                    }
                                    output.toByteArray()
                                }
                                check(bytes.size <= 1_000_000) { "Recognition response too large" }
                                if (continuation.isActive) continuation.resume(JSONObject(String(bytes, Charsets.UTF_8)))
                            } catch (error: Exception) { if (continuation.isActive) continuation.resumeWithException(error) }
                        }
                    }
                })
            }
            parseRecognizedSong(json)
    }
}
