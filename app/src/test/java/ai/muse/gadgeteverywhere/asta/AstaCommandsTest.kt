package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.commands.CommandRouter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Task 2.4: facade routing (the table is empty until tasks 3.x register handlers). */
class AstaCommandsTest {
    private val echo: (Unit, JSONObject) -> JSONObject = { _, p -> JSONObject().put("echo", p) }

    @Test
    fun names_reflect_registered_handlers() {
        val r = CommandRouter<Unit>(mapOf("mood" to echo, "timer" to echo))
        assertEquals(setOf("mood", "timer"), r.names)
    }

    @Test
    fun dispatch_calls_matching_handler_with_params() {
        val r = CommandRouter<Unit>(mapOf("mood" to echo))
        val out = r.dispatch(Unit, "mood", JSONObject().put("mood", "calm"))
        assertEquals("calm", out.getJSONObject("echo").getString("mood"))
    }

    @Test
    fun unknown_name_fails_like_bridge_fallback() {
        val r = CommandRouter<Unit>(mapOf("mood" to echo))
        try {
            r.dispatch(Unit, "glance.set", JSONObject())
            fail("expected error")
        } catch (e: IllegalStateException) {
            assertEquals("unsupported native command", e.message)
        }
    }

    @Test
    fun handler_errors_propagate_for_bridge_to_report() {
        val boom: (Unit, JSONObject) -> JSONObject = { _, _ -> throw IllegalArgumentException("unknown_mood") }
        val r = CommandRouter<Unit>(mapOf("mood" to boom))
        try {
            r.dispatch(Unit, "mood", JSONObject())
            fail("expected error")
        } catch (e: IllegalArgumentException) {
            assertEquals("unknown_mood", e.message)
        }
    }

    @Test
    fun names_do_not_change_after_construction() {
        val src = mutableMapOf("mood" to echo)
        val r = CommandRouter<Unit>(src)
        src["timer"] = echo
        assertTrue("timer" !in r.names)
    }
}
