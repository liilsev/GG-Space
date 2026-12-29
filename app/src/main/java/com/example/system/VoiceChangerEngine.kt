package com.example.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class VoiceParams(
    val preset: VoicePreset = VoicePreset.NATURAL,
    val pitchSt: Float = 0f,
    val warmth: Float = 0f,
    val fxMix: Float = 0f,
    val reverb: Float = 0f
)

enum class VoiceEngineMode {
    IDLE,
    RECORDING,
    PLAYING,
    LIVE_MONITOR
}

class VoiceChangerEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 24000
        private const val MAX_RECORD_SECONDS = 20
        private const val MAX_RECORD_SAMPLES = SAMPLE_RATE * MAX_RECORD_SECONDS
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val _mode = MutableStateFlow(VoiceEngineMode.IDLE)
    val mode: StateFlow<VoiceEngineMode> = _mode.asStateFlow()

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private val _recordedDurationSec = MutableStateFlow(0f)
    val recordedDurationSec: StateFlow<Float> = _recordedDurationSec.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val _statusError = MutableStateFlow<String?>(null)
    val statusError: StateFlow<String?> = _statusError.asStateFlow()

    @Volatile
    private var liveParams = VoiceParams()

    @Volatile
    private var recordedSamples: ShortArray = ShortArray(0)

    fun updateParams(params: VoiceParams) {
        liveParams = params
    }

    fun hasRecording(): Boolean = recordedSamples.isNotEmpty()

    fun stopAll() {
        activeJob?.cancel()
        activeJob = null
        _mode.value = VoiceEngineMode.IDLE
        _level.value = 0f
        _playbackProgress.value = 0f
    }

    fun clearRecording() {
        if (_mode.value == VoiceEngineMode.PLAYING || _mode.value == VoiceEngineMode.RECORDING) {
            stopAll()
        }
        recordedSamples = ShortArray(0)
        _recordedDurationSec.value = 0f
        _playbackProgress.value = 0f
    }

    @SuppressLint("MissingPermission")
    fun startRecording() {
        stopAll()
        _statusError.value = null
        _mode.value = VoiceEngineMode.RECORDING
        _recordedDurationSec.value = 0f

        activeJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)
            val bufferBytes = ByteArray(minBuf)
            val captured = ByteArrayOutputStream(SAMPLE_RATE * 2 * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _statusError.value = "Microphone unavailable — check audio permission."
                _mode.value = VoiceEngineMode.IDLE
                return@launch
            }

            try {
                recorder.startRecording()
                val maxBytes = MAX_RECORD_SAMPLES * 2
                while (isActive && captured.size() < maxBytes) {
                    val read = recorder.read(bufferBytes, 0, bufferBytes.size)
                    if (read > 0) {
                        captured.write(bufferBytes, 0, read)
                        _level.value = computeRmsNormalized(bufferBytes, read)
                        _recordedDurationSec.value = (captured.size() / 2f) / SAMPLE_RATE
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                val raw = captured.toByteArray()
                val sampleCount = raw.size / 2
                val shorts = ShortArray(sampleCount)
                ByteBuffer.wrap(raw, 0, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                recordedSamples = shorts
                _recordedDurationSec.value = sampleCount.toFloat() / SAMPLE_RATE
                _level.value = 0f
                if (_mode.value == VoiceEngineMode.RECORDING) {
                    _mode.value = VoiceEngineMode.IDLE
                }
            }
        }
    }

    fun startPlayback() {
        val src = recordedSamples
        if (src.isEmpty()) {
            _statusError.value = "Record a short voice clip first."
            return
        }
        stopAll()
        _statusError.value = null
        _mode.value = VoiceEngineMode.PLAYING

        activeJob = scope.launch {
            val chunkSize = 512
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                _statusError.value = "Audio playback unavailable."
                _mode.value = VoiceEngineMode.IDLE
                return@launch
            }

            val dsp = VoiceDspProcessor(SAMPLE_RATE)
            val outChunk = ShortArray(chunkSize)
            try {
                track.play()
                var offset = 0
                while (isActive && offset < src.size) {
                    val count = minOf(chunkSize, src.size - offset)
                    val p = liveParams
                    dsp.configure(p)
                    var sumSq = 0.0
                    for (i in 0 until count) {
                        val s = src[offset + i] / 32768f
                        val y = dsp.processSample(s, p)
                        sumSq += (y * y).toDouble()
                        outChunk[i] = (y * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    }
                    track.write(outChunk, 0, count)
                    offset += count
                    _playbackProgress.value = (offset.toFloat() / src.size).coerceIn(0f, 1f)
                    _level.value = (sqrt(sumSq / count).toFloat() * 3.2f).coerceIn(0f, 1f)
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                _level.value = 0f
                _playbackProgress.value = 0f
                if (_mode.value == VoiceEngineMode.PLAYING) {
                    _mode.value = VoiceEngineMode.IDLE
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLiveMonitor() {
        stopAll()
        _statusError.value = null
        _mode.value = VoiceEngineMode.LIVE_MONITOR

        activeJob = scope.launch {
            val chunkSize = 384
            val recMin = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)
            val trkMin = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recMin
                )
            }.getOrNull()

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(trkMin)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED ||
                track == null || track.state != AudioTrack.STATE_INITIALIZED
            ) {
                runCatching { recorder?.release() }
                runCatching { track?.release() }
                _statusError.value = "Could not start live mic monitor."
                _mode.value = VoiceEngineMode.IDLE
                return@launch
            }

            val inBuf = ShortArray(chunkSize)
            val outBuf = ShortArray(chunkSize)
            val dsp = VoiceDspProcessor(SAMPLE_RATE)

            try {
                recorder.startRecording()
                track.play()
                while (isActive) {
                    val read = recorder.read(inBuf, 0, chunkSize)
                    if (read > 0) {
                        val p = liveParams
                        dsp.configure(p)
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val y = dsp.processSample(inBuf[i] / 32768f, p)
                            sumSq += (y * y).toDouble()
                            outBuf[i] = (y * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                        }
                        track.write(outBuf, 0, read)
                        _level.value = (sqrt(sumSq / read).toFloat() * 3.4f).coerceIn(0f, 1f)
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { track.stop() }
                runCatching { track.release() }
                _level.value = 0f
                if (_mode.value == VoiceEngineMode.LIVE_MONITOR) {
                    _mode.value = VoiceEngineMode.IDLE
                }
            }
        }
    }

    fun exportAndShareWav(params: VoiceParams) {
        val src = recordedSamples
        if (src.isEmpty()) {
            _statusError.value = "Record a voice clip before sharing."
            return
        }
        scope.launch {
            runCatching {
                val dsp = VoiceDspProcessor(SAMPLE_RATE)
                dsp.configure(params)
                val out = ShortArray(src.size)
                for (i in src.indices) {
                    val y = dsp.processSample(src[i] / 32768f, params)
                    out[i] = (y * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                val dir = File(context.cacheDir, "voice_clips").apply { mkdirs() }
                val file = File(dir, "apex_voice_${params.preset.name.lowercase()}.wav")
                writeWavFile(file, out, SAMPLE_RATE)

                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/wav"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Apex Voice (${params.preset.label})")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(share, "Share Voice Clip").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure {
                _statusError.value = "Could not export voice clip."
            }
        }
    }

    private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcm.putShort(s)

        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(pcm.array())
        }
    }

    private fun computeRmsNormalized(bytes: ByteArray, length: Int): Float {
        val count = length / 2
        if (count <= 0) return 0f
        var sumSq = 0.0
        var i = 0
        while (i + 1 < length) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort() / 32768.0
            sumSq += sample * sample
            i += 2
        }
        return (sqrt(sumSq / count).toFloat() * 3.8f).coerceIn(0f, 1f)
    }

    fun release() {
        stopAll()
    }
}

/**
 * Real-time vocal DSP processor combining:
 *  - Dual-tap Hann-windowed granular pitch shifter (preserves natural speed)
 *  - Robert Bristow-Johnson biquad EQ / formant shaping bank
 *  - Character FX (Radio band-pass, Mech ring-mod + metallic comb, Titan sub-octave + drive)
 *  - Schroeder dual-comb + all-pass room reverb
 *  - Smooth RMS noise gate & tanh soft limiter
 */
private class VoiceDspProcessor(private val sampleRate: Int) {

    private val pitchShifter = GranularPitchShifter(sampleRate)
    private val hpRumble = BiquadFilter()
    private val lowShelf = BiquadFilter()
    private val midFormant = BiquadFilter()
    private val airShelf = BiquadFilter()
    private val radioHp = BiquadFilter()
    private val radioLp = BiquadFilter()
    private val subLp = BiquadFilter()

    // Metallic comb for Cyber Mech
    private val mechBuf = FloatArray((sampleRate * 0.009f).toInt().coerceAtLeast(32))
    private var mechIdx = 0
    private var ringPhase = 0.0

    // Sub-octave divider for Dark Titan
    private var prevSignPos = false
    private var subFlip = 1f

    // Schroeder-style dual comb + all-pass reverb
    private val comb1 = FloatArray((sampleRate * 0.0297f).toInt().coerceAtLeast(64))
    private val comb2 = FloatArray((sampleRate * 0.0371f).toInt().coerceAtLeast(64))
    private val allPass = FloatArray((sampleRate * 0.0067f).toInt().coerceAtLeast(32))
    private var c1Idx = 0
    private var c2Idx = 0
    private var apIdx = 0

    private var gateEnv = 0f
    private var lastConfig: VoiceParams? = null

    init {
        hpRumble.setHighPass(sampleRate, 85f, 0.707f)
        radioHp.setHighPass(sampleRate, 380f, 0.85f)
        radioLp.setLowPass(sampleRate, 3100f, 0.85f)
        subLp.setLowPass(sampleRate, 170f, 0.8f)
    }

    fun configure(p: VoiceParams) {
        if (p == lastConfig) return
        lastConfig = p
        val w = p.warmth.coerceIn(-1f, 1f)
        lowShelf.setLowShelf(sampleRate, 190f, (-w * 8.5f))
        midFormant.setPeaking(sampleRate, if (w >= 0f) 1450f else 920f, 1.0f, w * 4.5f)
        airShelf.setHighShelf(sampleRate, 5000f, (w * 5.0f))
    }

    fun processSample(raw: Float, p: VoiceParams): Float {
        // 1. Clean low rumble
        var x = hpRumble.process(raw)

        // 2. Smooth noise gate so pauses stay silent
        val absX = abs(x)
        gateEnv = if (absX > gateEnv) gateEnv * 0.85f + absX * 0.15f else gateEnv * 0.9992f + absX * 0.0008f
        val gateGain = if (gateEnv < 0.0045f) (gateEnv / 0.0045f).coerceIn(0f, 1f) else 1f
        x *= gateGain

        // 3. True speed-preserving pitch shift
        val ratio = 2.0.pow((p.pitchSt.coerceIn(-12f, 12f) / 12.0)).toFloat()
        x = if (abs(p.pitchSt) >= 0.08f) pitchShifter.process(x, ratio) else x

        // 4. Formant / tonal EQ shaping
        x = lowShelf.process(x)
        x = midFormant.process(x)
        x = airShelf.process(x)

        // 5. Character FX per preset
        val fx = p.fxMix.coerceIn(0f, 1f)
        if (fx > 0.01f) {
            when (p.preset) {
                VoicePreset.TACTICAL_RADIO -> {
                    val radio = radioLp.process(radioHp.process(x))
                    val gritty = tanh((radio * 2.4f).toDouble()).toFloat() * 0.85f
                    x = x * (1f - fx) + gritty * fx
                }
                VoicePreset.MECH_ROBOT -> {
                    val carrier = sin(ringPhase).toFloat()
                    ringPhase += (2.0 * PI * 78.0) / sampleRate
                    if (ringPhase > 2.0 * PI) ringPhase -= 2.0 * PI
                    val ringMod = x * (0.45f + 0.55f * carrier)
                    val delayed = mechBuf[mechIdx]
                    mechBuf[mechIdx] = ringMod + delayed * 0.52f
                    mechIdx = (mechIdx + 1) % mechBuf.size
                    val mech = (ringMod * 0.65f + delayed * 0.45f)
                    x = x * (1f - fx) + mech * fx
                }
                VoicePreset.TITAN_DEMON -> {
                    val signPos = x >= 0f
                    if (signPos && !prevSignPos) subFlip = -subFlip
                    prevSignPos = signPos
                    val sub = subLp.process(subFlip * abs(x) * 1.4f)
                    val driven = tanh(((x + sub * 0.55f) * 2.1f).toDouble()).toFloat() * 0.92f
                    x = x * (1f - fx) + driven * fx
                }
                VoicePreset.PRO_DEEP -> {
                    val warm = tanh((x * 1.45f).toDouble()).toFloat() * 0.95f
                    x = x * (1f - fx * 0.6f) + warm * (fx * 0.6f)
                }
                else -> {
                    val gentle = tanh((x * (1f + fx * 0.45f)).toDouble()).toFloat()
                    x = x * (1f - fx * 0.3f) + gentle * (fx * 0.3f)
                }
            }
        }

        // 6. Dual-comb + all-pass reverb
        val rev = p.reverb.coerceIn(0f, 1f)
        if (rev > 0.01f) {
            val feedback = (0.35f + rev * 0.42f).coerceIn(0f, 0.78f)
            val d1 = comb1[c1Idx]
            val d2 = comb2[c2Idx]
            comb1[c1Idx] = x + d1 * feedback
            comb2[c2Idx] = x + d2 * (feedback * 0.92f)
            c1Idx = (c1Idx + 1) % comb1.size
            c2Idx = (c2Idx + 1) % comb2.size
            val wetComb = (d1 + d2) * 0.5f

            val apOut = -0.5f * wetComb + allPass[apIdx]
            allPass[apIdx] = wetComb + 0.5f * apOut
            apIdx = (apIdx + 1) % allPass.size

            x = x * (1f - rev * 0.38f) + apOut * (rev * 0.62f)
        }

        // 7. Gentle output limiter (no digital clipping)
        return tanh((x * 1.15f).toDouble()).toFloat().coerceIn(-0.98f, 0.98f)
    }
}

private class GranularPitchShifter(sampleRate: Int) {
    private val bufSize = 4096
    private val bufMask = bufSize - 1
    private val ring = FloatArray(bufSize)
    private var writePos = 0
    private val windowSize = (sampleRate * 0.042f).toFloat().coerceIn(512f, 1536f)
    private var phase = 0f

    fun process(input: Float, pitchRatio: Float): Float {
        ring[writePos] = input
        val rate = (1f - pitchRatio) / windowSize
        phase += rate
        if (phase >= 1f) phase -= 1f
        if (phase < 0f) phase += 1f

        val phase2 = (phase + 0.5f).let { if (it >= 1f) it - 1f else it }
        val delay1 = 8f + phase * windowSize
        val delay2 = 8f + phase2 * windowSize

        val w1 = 0.5f * (1f - cos(2.0 * PI * phase).toFloat())
        val w2 = 0.5f * (1f - cos(2.0 * PI * phase2).toFloat())

        val s = readInterpolated(delay1) * w1 + readInterpolated(delay2) * w2
        writePos = (writePos + 1) and bufMask
        return s
    }

    private fun readInterpolated(delay: Float): Float {
        val pos = writePos - delay
        val i0 = kotlin.math.floor(pos).toInt()
        val frac = pos - i0
        val s0 = ring[i0 and bufMask]
        val s1 = ring[(i0 + 1) and bufMask]
        return s0 + (s1 - s0) * frac
    }
}

private class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f

    fun setHighPass(sr: Int, freq: Float, q: Float) {
        val w0 = 2.0 * PI * freq / sr
        val alpha = sin(w0) / (2.0 * q)
        val c = cos(w0)
        val a0 = 1.0 + alpha
        b0 = (((1.0 + c) / 2.0) / a0).toFloat()
        b1 = ((-(1.0 + c)) / a0).toFloat()
        b2 = (((1.0 + c) / 2.0) / a0).toFloat()
        a1 = ((-2.0 * c) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun setLowPass(sr: Int, freq: Float, q: Float) {
        val w0 = 2.0 * PI * freq / sr
        val alpha = sin(w0) / (2.0 * q)
        val c = cos(w0)
        val a0 = 1.0 + alpha
        b0 = (((1.0 - c) / 2.0) / a0).toFloat()
        b1 = ((1.0 - c) / a0).toFloat()
        b2 = (((1.0 - c) / 2.0) / a0).toFloat()
        a1 = ((-2.0 * c) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun setPeaking(sr: Int, freq: Float, q: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val alpha = sin(w0) / (2.0 * q)
        val c = cos(w0)
        val a0 = 1.0 + alpha / a
        b0 = ((1.0 + alpha * a) / a0).toFloat()
        b1 = ((-2.0 * c) / a0).toFloat()
        b2 = ((1.0 - alpha * a) / a0).toFloat()
        a1 = ((-2.0 * c) / a0).toFloat()
        a2 = ((1.0 - alpha / a) / a0).toFloat()
    }

    fun setLowShelf(sr: Int, freq: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val c = cos(w0)
        val sqrtA2 = 2.0 * sqrt(a) * (sin(w0) / 2.0 * sqrt(2.0))
        val a0 = (a + 1.0) + (a - 1.0) * c + sqrtA2
        b0 = ((a * ((a + 1.0) - (a - 1.0) * c + sqrtA2)) / a0).toFloat()
        b1 = ((2.0 * a * ((a - 1.0) - (a + 1.0) * c)) / a0).toFloat()
        b2 = ((a * ((a + 1.0) - (a - 1.0) * c - sqrtA2)) / a0).toFloat()
        a1 = ((-2.0 * ((a - 1.0) + (a + 1.0) * c)) / a0).toFloat()
        a2 = (((a + 1.0) + (a - 1.0) * c - sqrtA2) / a0).toFloat()
    }

    fun setHighShelf(sr: Int, freq: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val c = cos(w0)
        val sqrtA2 = 2.0 * sqrt(a) * (sin(w0) / 2.0 * sqrt(2.0))
        val a0 = (a + 1.0) - (a - 1.0) * c + sqrtA2
        b0 = ((a * ((a + 1.0) + (a - 1.0) * c + sqrtA2)) / a0).toFloat()
        b1 = ((-2.0 * a * ((a - 1.0) + (a + 1.0) * c)) / a0).toFloat()
        b2 = ((a * ((a + 1.0) + (a - 1.0) * c - sqrtA2)) / a0).toFloat()
        a1 = ((2.0 * ((a - 1.0) - (a + 1.0) * c)) / a0).toFloat()
        a2 = (((a + 1.0) - (a - 1.0) * c - sqrtA2) / a0).toFloat()
    }

    fun process(input: Float): Float {
        val out = b0 * input + z1
        z1 = b1 * input - a1 * out + z2
        z2 = b2 * input - a2 * out
        return out
    }
}
