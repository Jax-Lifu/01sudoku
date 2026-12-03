package com.flytech.sudoku.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleStartEffect
import com.flytech.sudoku.model.VoicePersona
import com.flytech.sudoku.viewmodel.FeedbackEvent
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private enum class HapticKind {
    PICKUP,
    TICK,
    CONFIRM,
    UNIT_COMPLETE,
    REJECT,
    WRONG,
    GAME_OVER,
    VICTORY
}

private enum class SoundClip {
    PICKUP,
    NOTE,
    CORRECT,
    UNIT_COMPLETE,
    REJECT,
    WRONG,
    GAME_OVER,
    VICTORY
}

private data class ToneSegment(
    val startMs: Float,
    val durationMs: Float,
    val startFreqHz: Double,
    val endFreqHz: Double,
    val amplitude: Double,
    val harmonicMix: Double = 0.15,
    val thirdHarmonicMix: Double = 0.0,
    val noiseMix: Double = 0.0,
    val decayRate: Double = 4.2
)

private class SoundEngine {
    private val sampleRate = 44100
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "sudoku-sound").apply { isDaemon = true }
    }
    private val tracks = ConcurrentHashMap<SoundClip, AudioTrack>()
    private val clipDurationsMs = ConcurrentHashMap<SoundClip, Long>()
    private val pendingStops = ConcurrentHashMap<SoundClip, ScheduledFuture<*>>()

    @Volatile
    private var released = false

    init {
        executor.execute {
            if (!released) {
                buildClips()
            }
        }
    }

    private fun buildClips() {
        val defs = mapOf(
            SoundClip.PICKUP to listOf(
                ToneSegment(0f, 24f, 380.0, 540.0, 0.20, 0.10, decayRate = 6.0)
            ),
            SoundClip.NOTE to listOf(
                ToneSegment(0f, 22f, 460.0, 390.0, 0.17, 0.12, decayRate = 7.0)
            ),
            SoundClip.CORRECT to listOf(
                ToneSegment(0f, 95f, 648.0, 659.25, 0.27, 0.14, thirdHarmonicMix = 0.04, decayRate = 5.5)
            ),
            SoundClip.UNIT_COMPLETE to listOf(
                ToneSegment(0f, 95f, 523.25, 523.25, 0.24, 0.14, decayRate = 4.5),
                ToneSegment(62f, 105f, 659.25, 659.25, 0.28, 0.14, decayRate = 4.2),
                ToneSegment(124f, 150f, 783.99, 783.99, 0.32, 0.16, decayRate = 3.8)
            ),
            SoundClip.REJECT to listOf(
                ToneSegment(0f, 46f, 220.0, 175.0, 0.22, 0.18, decayRate = 6.5)
            ),
            SoundClip.WRONG to listOf(
                ToneSegment(0f, 75f, 250.0, 215.0, 0.35, 0.24, thirdHarmonicMix = 0.10, decayRate = 3.8),
                ToneSegment(72f, 105f, 190.0, 155.0, 0.38, 0.26, thirdHarmonicMix = 0.12, decayRate = 3.6)
            ),
            SoundClip.GAME_OVER to listOf(
                ToneSegment(0f, 150f, 329.63, 318.0, 0.32, 0.20, thirdHarmonicMix = 0.08, decayRate = 3.2),
                ToneSegment(140f, 160f, 261.63, 250.0, 0.34, 0.22, thirdHarmonicMix = 0.10, decayRate = 3.0),
                ToneSegment(285f, 240f, 196.0, 172.0, 0.38, 0.24, thirdHarmonicMix = 0.12, decayRate = 2.6)
            ),
            SoundClip.VICTORY to listOf(
                // Rising major fanfare: C5 -> E5 -> G5 -> C6
                ToneSegment(0f, 130f, 523.25, 523.25, 0.24, 0.14, decayRate = 4.0),
                ToneSegment(90f, 140f, 659.25, 659.25, 0.26, 0.14, decayRate = 3.8),
                ToneSegment(180f, 160f, 783.99, 783.99, 0.28, 0.16, decayRate = 3.6),
                ToneSegment(270f, 420f, 1046.50, 1046.50, 0.30, 0.16, thirdHarmonicMix = 0.06, decayRate = 2.8),
                // Warm sustain harmony
                ToneSegment(270f, 380f, 659.25, 659.25, 0.18, 0.12, decayRate = 3.0),
                ToneSegment(270f, 380f, 783.99, 783.99, 0.18, 0.12, decayRate = 3.0),
                // Firework pop + shimmer bursts
                ToneSegment(265f, 55f, 180.0, 90.0, 0.22, 0.10, noiseMix = 0.65, decayRate = 6.5),
                ToneSegment(285f, 210f, 1567.98, 1567.98, 0.14, 0.10, decayRate = 4.5),
                ToneSegment(560f, 60f, 210.0, 95.0, 0.20, 0.10, noiseMix = 0.65, decayRate = 6.5),
                ToneSegment(580f, 340f, 2093.0, 2093.0, 0.15, 0.10, decayRate = 3.8)
            )
        )

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        for ((clip, segments) in defs) {
            runCatching {
                val pcm = synthesize(segments)
                val byteCount = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                val written = track.write(pcm, 0, pcm.size)
                if (written > 0) {
                    tracks[clip] = track
                    val durationMs = (segments.maxOfOrNull { it.startMs + it.durationMs } ?: 30f).toLong()
                    clipDurationsMs[clip] = durationMs
                } else {
                    track.release()
                }
            }
        }
    }

    private fun synthesize(segments: List<ToneSegment>): ShortArray {
        val totalMs = segments.maxOfOrNull { it.startMs + it.durationMs } ?: 30f
        val totalSamples = ((totalMs / 1000f) * sampleRate).toInt().coerceAtLeast(1)
        val mix = DoubleArray(totalSamples)
        var noiseSeed = 0x5DEECE66DL

        for (seg in segments) {
            val startIdx = ((seg.startMs / 1000f) * sampleRate).toInt().coerceAtLeast(0)
            val segSamples = ((seg.durationMs / 1000f) * sampleRate).toInt().coerceAtLeast(1)
            val attackSamples = min(segSamples / 5, (0.004 * sampleRate).toInt().coerceAtLeast(1))
            var phase = 0.0
            for (i in 0 until segSamples) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val progress = i.toDouble() / segSamples.toDouble()
                val freq = seg.startFreqHz + (seg.endFreqHz - seg.startFreqHz) * progress
                phase += 2.0 * PI * freq / sampleRate
                val attackEnv = if (i < attackSamples) i.toDouble() / attackSamples.toDouble() else 1.0
                val decayEnv = exp(-seg.decayRate * progress)
                val noiseSample = if (seg.noiseMix > 0.0) {
                    noiseSeed = (noiseSeed * 6364136223846793005L + 1442695040888963407L)
                    val bits = ((noiseSeed ushr 33) and 0xFFFFL).toDouble() / 32768.0
                    bits - 1.0
                } else {
                    0.0
                }
                val wave = sin(phase) +
                    seg.harmonicMix * sin(phase * 2.0) +
                    seg.thirdHarmonicMix * sin(phase * 3.0) +
                    seg.noiseMix * noiseSample
                mix[idx] += wave * seg.amplitude * attackEnv * decayEnv
            }
        }

        return ShortArray(totalSamples) { i ->
            (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun play(clip: SoundClip) {
        if (released) return
        val track = tracks[clip] ?: return
        runCatching {
            executor.execute {
                if (released) return@execute
                runCatching {
                    pendingStops.remove(clip)?.cancel(false)
                    if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                        track.pause()
                        track.stop()
                    }
                    track.reloadStaticData()
                    track.play()
                    val delayMs = (clipDurationsMs[clip] ?: 60L) + 35L
                    pendingStops[clip] = executor.schedule({
                        if (!released) {
                            runCatching {
                                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                                    track.stop()
                                }
                            }
                        }
                    }, delayMs, TimeUnit.MILLISECONDS)
                }
            }
        }
    }

    fun release() {
        released = true
        pendingStops.values.forEach { it.cancel(false) }
        pendingStops.clear()
        runCatching { executor.shutdownNow() }
        tracks.values.forEach { track ->
            runCatching {
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    track.stop()
                }
                track.release()
            }
        }
        tracks.clear()
    }
}

internal fun selectInstalledVoice(voices: Set<Voice>, locale: Locale, persona: VoicePersona): Voice? {
    val available = voices.filter {
        it.locale.language == locale.language && !it.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
    }
    val regional = available.filter { it.locale.country == locale.country }
    val choices = regional.ifEmpty { available }.sortedBy { it.name }
    return if (choices.isEmpty()) null else choices[persona.ordinal % choices.size]
}

internal class VictoryVoiceSpeaker(private val appContext: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingSpeak: Runnable? = null
    private var mediaPlayer: MediaPlayer? = null

    private data class SpeechRequest(val text: String, val locale: Locale, val persona: VoicePersona)
    private var ready = false
    private var tts: TextToSpeech? = null
    private var pendingTtsAfterInit: SpeechRequest? = null

    private fun ensureTtsAndSpeak(request: SpeechRequest) {
        if (ready) {
            speakWithReadyTts(request)
            return
        }
        pendingTtsAfterInit = request
        if (tts != null) return
        tts = runCatching {
            TextToSpeech(appContext) { status ->
                mainHandler.post { onTtsInitialized(status) }
            }
        }.onFailure { pendingTtsAfterInit = null }.getOrNull()
    }

    private fun onTtsInitialized(status: Int) {
        val queued = pendingTtsAfterInit
        pendingTtsAfterInit = null
        ready = status == TextToSpeech.SUCCESS
        if (!ready) {
            tts?.shutdown()
            tts = null
            return
        }
        tts?.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        queued?.let(::speakWithReadyTts)
    }

    private fun speakWithReadyTts(request: SpeechRequest) {
        val engine = tts ?: return
        val (text, locale, persona) = request
        runCatching {
            if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) return
            selectInstalledVoice(engine.voices.orEmpty(), locale, persona)?.let { engine.voice = it }
            engine.setPitch(persona.ttsPitch)
            engine.setSpeechRate(persona.ttsRate)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sudoku_feedback")
        }
    }

    fun playAssetDelayed(assetPath: String, delayMs: Long = 320L) {
        stop()
        val task = Runnable {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                MediaPlayer().apply {
                    mediaPlayer = this
                    setAudioAttributes(attrs)
                    appContext.assets.openFd(assetPath).use { afd ->
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                    setOnCompletionListener { mp ->
                        runCatching { mp.release() }
                        if (mediaPlayer === mp) mediaPlayer = null
                    }
                    setOnErrorListener { mp, _, _ ->
                        runCatching { mp.release() }
                        if (mediaPlayer === mp) mediaPlayer = null
                        true
                    }
                    setOnPreparedListener { mp ->
                        if (mediaPlayer === mp) mp.start()
                    }
                    prepareAsync()
                }
            }.onFailure {
                runCatching { mediaPlayer?.release() }
                mediaPlayer = null
            }
        }
        pendingSpeak = task
        mainHandler.postDelayed(task, delayMs)
    }

    fun speakDelayed(text: String, locale: Locale, persona: VoicePersona, delayMs: Long) {
        if (text.isBlank()) return
        stop()
        val task = Runnable {
            ensureTtsAndSpeak(SpeechRequest(text, locale, persona))
        }
        pendingSpeak = task
        mainHandler.postDelayed(task, delayMs)
    }

    fun stop() {
        pendingSpeak?.let { mainHandler.removeCallbacks(it) }
        pendingSpeak = null
        pendingTtsAfterInit = null
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { tts?.stop() }
    }
}

private object SharedSoundEngine {
    val instance: SoundEngine by lazy { SoundEngine() }
}

private object SharedVoiceSpeaker {
    @Volatile
    private var instance: VictoryVoiceSpeaker? = null

    fun ensureInitialized(appContext: Context): VictoryVoiceSpeaker {
        return instance ?: synchronized(this) {
            instance ?: VictoryVoiceSpeaker(appContext.applicationContext).also { instance = it }
        }
    }
}

class FeedbackController internal constructor(
    private val view: View,
    private val audioManager: AudioManager?,
    private val vibrator: Vibrator?,
    private val voiceSpeaker: VictoryVoiceSpeaker?,
    soundEnabled: Boolean,
    hapticEnabled: Boolean
) {
    private val soundEngine: SoundEngine
        get() = SharedSoundEngine.instance

    @Volatile
    var soundEnabled: Boolean = soundEnabled
        set(value) {
            if (field && !value) stopVoice()
            field = value
        }

    @Volatile
    var hapticEnabled: Boolean = hapticEnabled

    private var lastWrongVoiceAtMs: Long = 0L

    private fun hasExternalAudioDevice(am: AudioManager): Boolean {
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { info ->
            when (info.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    info.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        info.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        }
    }

    private fun canPlaySound(): Boolean {
        if (!soundEnabled) return false
        val am = audioManager ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL || hasExternalAudioDevice(am)
    }

    private fun triggerHaptic(kind: HapticKind) {
        if (!hapticEnabled) return
        val vib = vibrator?.takeIf { it.hasVibrator() }
        if (vib != null) {
            val played = runCatching {
                vibrateWithService(vib, kind)
            }.isSuccess
            if (played) return
        }

        val viewConstant = when (kind) {
            HapticKind.PICKUP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.KEYBOARD_PRESS
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            HapticKind.TICK -> HapticFeedbackConstants.CLOCK_TICK
            HapticKind.CONFIRM, HapticKind.UNIT_COMPLETE, HapticKind.VICTORY ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.KEYBOARD_TAP
                }
            HapticKind.REJECT, HapticKind.WRONG, HapticKind.GAME_OVER ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
        }
        view.performHapticFeedback(viewConstant)
    }

    private fun vibrateWithService(vib: Vibrator, kind: HapticKind) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (kind == HapticKind.PICKUP || kind == HapticKind.TICK ||
                    kind == HapticKind.CONFIRM || kind == HapticKind.UNIT_COMPLETE) -> {
                val effectId = when (kind) {
                    HapticKind.PICKUP, HapticKind.CONFIRM -> VibrationEffect.EFFECT_CLICK
                    HapticKind.TICK -> VibrationEffect.EFFECT_TICK
                    HapticKind.UNIT_COMPLETE -> VibrationEffect.EFFECT_DOUBLE_CLICK
                    else -> VibrationEffect.EFFECT_CLICK
                }
                vib.vibrate(VibrationEffect.createPredefined(effectId))
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                val hasAmp = vib.hasAmplitudeControl()
                val effect = when (kind) {
                    HapticKind.PICKUP -> VibrationEffect.createOneShot(
                        14L,
                        if (hasAmp) 120 else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    HapticKind.TICK -> VibrationEffect.createOneShot(
                        8L,
                        if (hasAmp) 70 else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    HapticKind.CONFIRM -> VibrationEffect.createOneShot(
                        14L,
                        if (hasAmp) 130 else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    HapticKind.UNIT_COMPLETE -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 14L, 36L, 22L),
                            intArrayOf(0, 150, 0, 220),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 14L, 36L, 22L), -1)
                    }
                    HapticKind.REJECT -> VibrationEffect.createOneShot(
                        18L,
                        if (hasAmp) 140 else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    HapticKind.WRONG -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 45L, 55L, 70L),
                            intArrayOf(0, 230, 0, 255),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 45L, 55L, 70L), -1)
                    }
                    HapticKind.GAME_OVER -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 65L, 55L, 65L, 60L, 110L),
                            intArrayOf(0, 240, 0, 240, 0, 255),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 65L, 55L, 65L, 60L, 110L), -1)
                    }
                    HapticKind.VICTORY -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 20L, 45L, 25L, 45L, 35L, 60L, 50L),
                            intArrayOf(0, 140, 0, 180, 0, 220, 0, 255),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 20L, 45L, 25L, 45L, 35L, 60L, 50L),
                            -1
                        )
                    }
                }
                vib.vibrate(effect)
            }
            else -> {
                @Suppress("DEPRECATION")
                when (kind) {
                    HapticKind.PICKUP, HapticKind.CONFIRM -> vib.vibrate(14L)
                    HapticKind.TICK -> vib.vibrate(8L)
                    HapticKind.UNIT_COMPLETE -> vib.vibrate(longArrayOf(0L, 14L, 36L, 22L), -1)
                    HapticKind.REJECT -> vib.vibrate(18L)
                    HapticKind.WRONG -> vib.vibrate(longArrayOf(0L, 45L, 55L, 70L), -1)
                    HapticKind.GAME_OVER -> vib.vibrate(longArrayOf(0L, 65L, 55L, 65L, 60L, 110L), -1)
                    HapticKind.VICTORY -> vib.vibrate(longArrayOf(0L, 20L, 45L, 25L, 45L, 35L, 60L, 50L), -1)
                }
            }
        }
    }

    fun onDragStart() {
        triggerHaptic(HapticKind.PICKUP)
        if (canPlaySound()) {
            soundEngine.play(SoundClip.PICKUP)
        }
    }

    fun onDragHoverCell() {
        triggerHaptic(HapticKind.TICK)
    }

    fun onFeedbackEvent(event: FeedbackEvent) {
        when (event) {
            FeedbackEvent.CORRECT -> {
                triggerHaptic(HapticKind.CONFIRM)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.CORRECT)
                }
            }
            FeedbackEvent.UNIT_COMPLETE -> {
                triggerHaptic(HapticKind.UNIT_COMPLETE)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.UNIT_COMPLETE)
                }
            }
            FeedbackEvent.NOTE -> {
                triggerHaptic(HapticKind.TICK)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.NOTE)
                }
            }
            FeedbackEvent.REJECTED -> {
                triggerHaptic(HapticKind.REJECT)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.REJECT)
                }
            }
            FeedbackEvent.WRONG -> {
                triggerHaptic(HapticKind.WRONG)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.WRONG)
                }
            }
            FeedbackEvent.GAME_OVER -> {
                triggerHaptic(HapticKind.GAME_OVER)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.GAME_OVER)
                }
            }
            FeedbackEvent.VICTORY -> {
                triggerHaptic(HapticKind.VICTORY)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.VICTORY)
                }
            }
        }
    }

    fun speakFeedbackVoice(
        persona: VoicePersona,
        clipId: String,
        text: String,
        locale: Locale,
        delayMs: Long = 320L
    ) {
        if (!canPlaySound()) return
        val voiceDir = when (locale.language.lowercase(Locale.ROOT)) {
            "zh" -> persona.assetDir
            "en" -> "en"
            "ja" -> "ja"
            "ko" -> "ko"
            else -> null
        }
        if (voiceDir != null) {
            voiceSpeaker?.playAssetDelayed("audio/voice/$voiceDir/$clipId.webm", delayMs)
        } else {
            voiceSpeaker?.speakDelayed(text, locale, persona, delayMs)
        }
    }

    fun speakWrongEncouragement(
        persona: VoicePersona,
        clipId: String,
        text: String,
        locale: Locale
    ) {
        if (!canPlaySound()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastWrongVoiceAtMs < 2200L) return
        lastWrongVoiceAtMs = now
        speakFeedbackVoice(persona, clipId, text, locale, delayMs = 180L)
    }

    fun previewVoicePersona(
        persona: VoicePersona,
        clipId: String,
        locale: Locale,
        fallbackText: String
    ) {
        speakFeedbackVoice(persona, clipId, fallbackText, locale, delayMs = 0L)
    }

    fun stopVoice() {
        voiceSpeaker?.stop()
    }

    internal fun release() {
        stopVoice()
        soundEngine.release()
    }
}

@Composable
fun rememberFeedbackController(
    soundEnabled: Boolean,
    hapticEnabled: Boolean
): FeedbackController {
    val view = LocalView.current
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    val voiceSpeaker = remember(context) {
        SharedVoiceSpeaker.ensureInitialized(context.applicationContext)
    }

    val controller = remember(view, audioManager, vibrator, voiceSpeaker) {
        FeedbackController(
            view = view,
            audioManager = audioManager,
            vibrator = vibrator,
            voiceSpeaker = voiceSpeaker,
            soundEnabled = false,
            hapticEnabled = hapticEnabled
        )
    }
    LifecycleStartEffect(controller, soundEnabled) {
        controller.soundEnabled = soundEnabled
        onStopOrDispose { controller.soundEnabled = false }
    }
    SideEffect {
        controller.hapticEnabled = hapticEnabled
    }
    return controller
}
