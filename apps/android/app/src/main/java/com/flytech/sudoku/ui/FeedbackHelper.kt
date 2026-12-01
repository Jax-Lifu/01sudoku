package com.flytech.sudoku.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.flytech.sudoku.viewmodel.FeedbackEvent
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
    REJECT,
    VICTORY
}

private enum class SoundClip {
    PICKUP,
    NOTE,
    CORRECT,
    REJECT,
    VICTORY
}

private data class ToneSegment(
    val startMs: Float,
    val durationMs: Float,
    val startFreqHz: Double,
    val endFreqHz: Double,
    val amplitude: Double,
    val harmonicMix: Double = 0.15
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
                ToneSegment(0f, 24f, 540.0, 780.0, 0.28, 0.12)
            ),
            SoundClip.NOTE to listOf(
                ToneSegment(0f, 26f, 880.0, 820.0, 0.24, 0.18)
            ),
            SoundClip.CORRECT to listOf(
                ToneSegment(0f, 65f, 987.77, 987.77, 0.30, 0.14),
                ToneSegment(42f, 98f, 1318.51, 1318.51, 0.34, 0.16)
            ),
            SoundClip.REJECT to listOf(
                ToneSegment(0f, 50f, 215.0, 185.0, 0.34, 0.25),
                ToneSegment(60f, 62f, 175.0, 145.0, 0.34, 0.25)
            ),
            SoundClip.VICTORY to listOf(
                ToneSegment(0f, 80f, 783.99, 783.99, 0.26, 0.14),
                ToneSegment(70f, 90f, 987.77, 987.77, 0.30, 0.14),
                ToneSegment(140f, 150f, 1567.98, 1567.98, 0.34, 0.18)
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
                val decayEnv = exp(-4.2 * progress)
                val wave = sin(phase) + seg.harmonicMix * sin(phase * 2.0)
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

private object SharedSoundEngine {
    val instance: SoundEngine by lazy { SoundEngine() }
}

class FeedbackController internal constructor(
    private val view: View,
    private val audioManager: AudioManager?,
    private val vibrator: Vibrator?,
    soundEnabled: Boolean,
    hapticEnabled: Boolean
) {
    private val soundEngine: SoundEngine
        get() = SharedSoundEngine.instance
    @Volatile
    var soundEnabled: Boolean = soundEnabled

    @Volatile
    var hapticEnabled: Boolean = hapticEnabled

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
            HapticKind.CONFIRM, HapticKind.VICTORY -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            HapticKind.REJECT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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
                (kind == HapticKind.PICKUP || kind == HapticKind.TICK || kind == HapticKind.CONFIRM) -> {
                val effectId = when (kind) {
                    HapticKind.PICKUP -> VibrationEffect.EFFECT_CLICK
                    HapticKind.TICK -> VibrationEffect.EFFECT_TICK
                    HapticKind.CONFIRM -> VibrationEffect.EFFECT_DOUBLE_CLICK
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
                    HapticKind.CONFIRM -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 14L, 38L, 22L),
                            intArrayOf(0, 145, 0, 215),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 14L, 38L, 22L), -1)
                    }
                    HapticKind.REJECT -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 26L, 42L, 34L),
                            intArrayOf(0, 195, 0, 255),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 26L, 42L, 34L), -1)
                    }
                    HapticKind.VICTORY -> if (hasAmp) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 16L, 40L, 22L, 45L, 32L),
                            intArrayOf(0, 140, 0, 190, 0, 245),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 16L, 40L, 22L, 45L, 32L), -1)
                    }
                }
                vib.vibrate(effect)
            }
            else -> {
                @Suppress("DEPRECATION")
                when (kind) {
                    HapticKind.PICKUP -> vib.vibrate(14L)
                    HapticKind.TICK -> vib.vibrate(8L)
                    HapticKind.CONFIRM -> vib.vibrate(longArrayOf(0L, 14L, 38L, 22L), -1)
                    HapticKind.REJECT -> vib.vibrate(longArrayOf(0L, 26L, 42L, 34L), -1)
                    HapticKind.VICTORY -> vib.vibrate(longArrayOf(0L, 16L, 40L, 22L, 45L, 32L), -1)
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
            FeedbackEvent.NOTE -> {
                triggerHaptic(HapticKind.TICK)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.NOTE)
                }
            }
            FeedbackEvent.WRONG, FeedbackEvent.REJECTED -> {
                triggerHaptic(HapticKind.REJECT)
                if (canPlaySound()) {
                    soundEngine.play(SoundClip.REJECT)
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

    internal fun release() {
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

    val controller = remember(view, audioManager, vibrator) {
        FeedbackController(
            view = view,
            audioManager = audioManager,
            vibrator = vibrator,
            soundEnabled = soundEnabled,
            hapticEnabled = hapticEnabled
        )
    }
    SideEffect {
        controller.soundEnabled = soundEnabled
        controller.hapticEnabled = hapticEnabled
    }
    return controller
}
