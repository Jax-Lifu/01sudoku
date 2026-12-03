package com.flytech.sudoku.ui

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flytech.sudoku.model.VoicePersona
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class VoicePersonaTest {
    private fun voice(name: String, locale: Locale, network: Boolean = false, features: Set<String> = emptySet()) =
        Voice(name, locale, Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, network, features)

    @Test fun personasChooseDistinctInstalledVoicesForEnglishAndJapanese() {
        for (locale in listOf(Locale.US, Locale.JAPAN)) {
            val local = List(4) { voice("voice-$it", locale) }
            val all = local.reversed().toSet() + setOf(
                voice("foreign", Locale.FRENCH),
                voice("missing", locale, features = setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)),
                voice("online", locale, network = true)
            )
            assertEquals(local, VoicePersona.entries.map { selectInstalledVoice(all, locale, it) })
            for (persona in VoicePersona.entries) {
                assertEquals(local.first(), selectInstalledVoice(setOf(local.first()), locale, persona))
                assertNull(selectInstalledVoice(emptySet(), locale, persona))
            }
        }
        assertEquals(4, VoicePersona.entries.map { it.ttsPitch to it.ttsRate }.distinct().size)
    }
}
