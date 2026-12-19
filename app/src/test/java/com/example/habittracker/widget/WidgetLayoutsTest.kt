package com.example.habittracker.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * A home screen shows a widget only if every view in its layouts is one that widgets allow. One that isn't, such as
 * Space, makes the launcher say "Couldn't add widget", and no build step or lint check notices it.
 */
class WidgetLayoutsTest {
    /** The views that widgets can hold on Android 8 (the app's minimum) and later. */
    private val allowed = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout",
        "AnalogClock", "Button", "Chronometer", "ImageButton", "ImageView", "ProgressBar", "TextView",
        "ViewFlipper", "ListView", "GridView", "StackView", "AdapterViewFlipper", "ViewStub",
    )

    private val res = File("src/main/res")

    private fun widgetLayouts(): List<File> {
        val info = parse(File(res, "xml/today_widget_info.xml"))
        val fromInfo = listOf("initialLayout", "previewLayout").map { info.getAttribute("android:$it").removePrefix("@layout/") }
        val code = File("src/main/java/com/example/habittracker/widget").walk().filter { it.extension == "kt" }.joinToString { it.readText() }
        val fromCode = Regex("""R\.layout\.(\w+)""").findAll(code).map { it.groupValues[1] }
        return (fromInfo + fromCode).distinct().map { File(res, "layout/$it.xml") }
    }

    private fun parse(file: File): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement

    private fun Element.tags(): List<String> {
        val children = childNodes
        return listOf(tagName) + (0 until children.length).mapNotNull { children.item(it) as? Element }.flatMap { it.tags() }
    }

    @Test fun `007 R12 - every widget layout, the preview included, holds only views that widgets allow`() {
        val layouts = widgetLayouts()
        assertEquals(8, layouts.size) // 4 widths, 2 kinds of tile, the empty states and the preview
        for (layout in layouts) {
            assertTrue("$layout is missing", layout.exists())
            val wrong = parse(layout).tags().filter { it !in allowed }
            assertEquals("${layout.name} has views that a widget can't show", emptyList<String>(), wrong)
        }
    }
}
