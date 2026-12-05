package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.UiTestKit.controller
import ai.muse.gadgeteverywhere.asta.UiTestKit.dp
import ai.muse.gadgeteverywhere.asta.UiTestKit.findByDescription
import ai.muse.gadgeteverywhere.asta.UiTestKit.findText
import ai.muse.gadgeteverywhere.asta.UiTestKit.launchAt
import ai.muse.gadgeteverywhere.asta.UiTestKit.settle
import ai.muse.gadgeteverywhere.asta.commands.AstaCommands
import ai.muse.gadgeteverywhere.asta.commands.NoteStore
import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.commands.QuickActionsFile
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Screen E v2 (tasks 3.13–3.15): tiles from the file, fixed Catatan, notes list, both orientations. */
@RunWith(AndroidJUnit4::class)
class ToolsScreenTest {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun setUp() {
        UiTestKit.sessionAtIdle()
        AstaCommands.quickActionsFile(ctx).write(
            QuickActionsFile.toJson(listOf(QuickAction("gym", "Mulai gym", "fitness_center"), QuickAction("lampu", "Lampu", "lightbulb"))),
        )
        val notes = JSONObject().put("version", 1).put("notes", JSONArray()
            .put(JSONObject().put("id", "old").put("text", "beli beras").put("created_ms", 1L))
            .put(JSONObject().put("id", "new").put("text", "beli sabun cuci").put("created_ms", 2L)))
        AstaCommands.notesFile(ctx).write(notes)
    }

    @After fun tearDown() {
        AstaCommands.quickActionsFile(ctx).file.delete()
        AstaCommands.notesFile(ctx).file.delete()
        UiTestKit.restoreSession()
    }

    private fun checkTilesAndNotes(widthDp: Float, heightDp: Float) {
        launchAt(widthDp, heightDp).use { sc ->
            val c = controller(sc)
            sc.onActivity { c.navigate(AstaScreen.TOOLS) }
            settle()
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                for (label in listOf("Mulai gym", "Lampu", "Catatan")) {
                    val tile = findByDescription(page, label)
                    assertNotNull("$label tile", tile)
                    assertTrue("$label >= 64 dp", dp(tile!!) >= 63.5f)
                }
                assertNotNull(findByDescription(page, AstaText.BACK))
                findByDescription(page, "Catatan")!!.performClick()
            }
            settle()
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                val newer = findText(page, "beli sabun cuci")!!
                val older = findText(page, "beli beras")!!
                val a = IntArray(2)
                val b = IntArray(2)
                newer.getLocationInWindow(a)
                older.getLocationInWindow(b)
                assertTrue("newest first", a[1] < b[1])
                // Delete the newest (first delete button).
                UiTestKit.allViews(page).first { it.contentDescription?.toString() == AstaText.NOTE_DELETE }.performClick()
            }
            settle()
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                assertNull(findText(page, "beli sabun cuci"))
                assertNotNull(findText(page, "beli beras"))
                assertEquals(listOf("old"), NoteStore.read(AstaCommands.notesFile(ctx))!!.notes.map { it.id })
            }
        }
    }

    @Test fun landscape_tiles_and_notes() = checkTilesAndNotes(817f, 393f)

    @Test fun portrait_tiles_and_notes() = checkTilesAndNotes(393f, 817f)

    @Test fun tap_quick_action_shows_short_feedback() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity { c.navigate(AstaScreen.TOOLS) }
            settle()
            sc.onActivity { findByDescription(c.screens.currentPage!!.view, "Mulai gym")!!.performClick() }
            settle(200L)
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                // "Terkirim" when the runtime bridge is up, an honest "not sent" otherwise.
                val shown = findText(page, AstaText.SENT) ?: findText(page, AstaText.NOT_SENT)
                assertNotNull(shown)
                assertEquals(View.VISIBLE, shown!!.visibility)
            }
        }
    }

    @Test fun empty_file_keeps_v1_empty_state_plus_notes_tile() {
        AstaCommands.quickActionsFile(ctx).file.delete()
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity { c.navigate(AstaScreen.TOOLS) }
            settle()
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                assertNotNull(findText(page, AstaText.BACK))
                assertNotNull(findText(page, AstaText.emptySentence(AstaScreen.TOOLS)))
                assertNotNull(findByDescription(page, "Catatan"))
            }
        }
    }
}
