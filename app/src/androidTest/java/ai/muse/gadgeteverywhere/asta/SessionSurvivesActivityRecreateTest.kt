package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.SpeechOutcome
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionSurvivesActivityRecreateTest {
    @Suppress("UNCHECKED_CAST")
    private fun homeActivityClass(): Class<out Activity> =
        Class.forName("ai.muse.gadgeteverywhere.asta.ui.HomeActivity") as Class<out Activity>

    @Test
    fun mic_session_survives_recreate_and_rotation() {
        val engine = FakeSpeechEngine()
        val outcomes = mutableListOf<SpeechOutcome>()
        AstaSession.outcomeHandler = { outcomes += it }
        AstaSession.attachSpeech(engine, hasPermission = { true }, hasRecognizer = { true })

        ActivityScenario.launch(homeActivityClass()).use { scenario ->
            InstrumentationRegistry.getInstrumentation().runOnMainSync { AstaSession.startListening() }
            assertTrue(engine.isListening)

            scenario.recreate()
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }

            assertTrue(engine.isListening)
            assertEquals(1, engine.startCount)
            assertEquals(0, engine.errorCount)

            engine.deliver("jam berapa")
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertEquals(SpeechOutcome.Text("jam berapa"), outcomes.last())
        }
    }
}
