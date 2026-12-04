package ai.muse.gadgeteverywhere.asta

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Static manifest check for spec home-launcher (task 2.1). Gradle runs JVM tests with cwd = app/. */
class HomeManifestTest {
    private val android = "http://schemas.android.com/apk/res/android"

    private fun homeActivity(): Element {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val acts = doc.getElementsByTagName("activity")
        for (i in 0 until acts.length) {
            val e = acts.item(i) as Element
            if (e.getAttributeNS(android, "name") == ".asta.ui.HomeActivity") return e
        }
        error("HomeActivity not declared")
    }

    private fun names(f: Element, tag: String): Set<String> {
        val n = f.getElementsByTagName(tag)
        return (0 until n.length).map { (n.item(it) as Element).getAttributeNS(android, "name") }.toSet()
    }

    private fun filters(e: Element): List<Pair<Set<String>, Set<String>>> {
        val list = e.getElementsByTagName("intent-filter")
        return (0 until list.length).map { i ->
            val f = list.item(i) as Element
            names(f, "action") to names(f, "category")
        }
    }

    @Test
    fun home_filter_has_main_home_default() {
        val f = filters(homeActivity())
        assertTrue(f.any { (a, c) ->
            "android.intent.action.MAIN" in a &&
                "android.intent.category.HOME" in c && "android.intent.category.DEFAULT" in c
        })
    }

    @Test
    fun launcher_filter_unchanged_and_separate() {
        val launcher = filters(homeActivity()).filter { (_, c) -> "android.intent.category.LAUNCHER" in c }
        assertEquals(1, launcher.size)
        assertTrue("android.intent.category.LEANBACK_LAUNCHER" in launcher[0].second)
        assertTrue("android.intent.category.HOME" !in launcher[0].second)
    }

    @Test
    fun still_single_top_and_exported() {
        val e = homeActivity()
        assertEquals("singleTop", e.getAttributeNS(android, "launchMode"))
        assertEquals("true", e.getAttributeNS(android, "exported"))
    }
}
