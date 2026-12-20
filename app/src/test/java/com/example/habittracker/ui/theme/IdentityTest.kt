package com.example.habittracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** The name, the palette and its contrast (008 R1, R5, R9, R19). */
class IdentityTest {
    private val res = File("src/main/res")

    // ---- contrast (WCAG 2) ----------------------------------------------------------------------------------

    private fun channel(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int) =
        0.2126 * channel(argb shr 16 and 0xFF) + 0.7152 * channel(argb shr 8 and 0xFF) + 0.0722 * channel(argb and 0xFF)

    private fun contrast(a: Int, b: Int): Double {
        val (l1, l2) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (l1 + 0.05) / (l2 + 0.05)
    }

    /** [top] drawn over the opaque [bottom], with its alpha. */
    private fun over(top: Int, bottom: Int): Int {
        val a = (top ushr 24) / 255.0
        fun mix(shift: Int) = ((top shr shift and 0xFF) * a + (bottom shr shift and 0xFF) * (1 - a)).toInt()
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private data class Pair(val what: String, val front: Int, val back: Int, val min: Double)

    private fun text(what: String, front: Color, back: Color) = Pair(what, front.toArgb(), back.toArgb(), 4.5)
    private fun mark(what: String, front: Color, back: Color) = Pair(what, front.toArgb(), back.toArgb(), 3.0)

    private fun appPairs(dark: Boolean): List<Pair> {
        val c = if (dark) DarkColors else LightColors
        val g = if (dark) DarkGridColors else LightGridColors
        return listOf(
            text("ink on parchment", c.onBackground, c.background),
            text("ink on paper", c.onSurface, c.surfaceContainerLowest),
            text("ink on sage (today's row, the bar)", c.onSurface, c.primaryContainer),
            text("moss on paper", c.onSurfaceVariant, c.surfaceContainerLowest),
            text("moss on parchment", c.onSurfaceVariant, c.background),
            text("moss on a quiet tile", c.onSurfaceVariant, c.surfaceContainerHigh),
            text("button text on emerald", c.onPrimary, c.primary),
            text("emerald on paper (links, Done)", c.primary, c.surfaceContainerLowest),
            text("emerald on sage (Done in the bar)", c.primary, c.primaryContainer),
            text("sage's own text", c.onPrimaryContainer, c.primaryContainer),
            text("terracotta on parchment", c.error, c.background),
            text("error banner", c.onErrorContainer, c.errorContainer),
            text("a day still to come", g.futureText, c.surfaceContainerLowest),
            text("snackbar text", c.inverseOnSurface, c.inverseSurface),
            text("Unlock and Undo on the snackbar", c.inversePrimary, c.inverseSurface),
            text("dark check on the top of the gold", c.onTertiary, g.goldTop),
            text("dark check on the bottom of the gold", c.onTertiary, g.goldBottom),
            mark("open box on paper", c.primary, c.surfaceContainerLowest),
            mark("open box on sage", c.primary, c.primaryContainer),
            mark("gold box's edge on paper", g.goldEdge, c.surfaceContainerLowest),
            mark("gold box's edge on sage", g.goldEdge, c.primaryContainer),
            mark("locked box on paper", g.locked, c.surfaceContainerLowest),
            mark("outline on parchment", c.outline, c.background),
            mark("+ on sage", c.primary, c.primaryContainer),
            // 009 R9: the grid is on the screen's parchment, no longer on a paper card.
            text("a day still to come on parchment", g.futureText, c.background),
            mark("open box on parchment", c.primary, c.background),
            mark("gold box's edge on parchment", g.goldEdge, c.background),
            mark("locked box on parchment", g.locked, c.background),
            mark("open box on a moved column's tint", c.primary, g.lift),
            text("a name on a moved column's sage", c.onSurface, c.primaryContainer),
            // 010: Insights' chart. Its numbers are ink and moss on paper, above; its readout is the snackbar's.
            mark("the chart's line on paper", g.chartLine, c.surfaceContainerLowest),
            mark("the chart's line on its area", g.chartLine, g.chartArea),
        )
    }

    private fun colors(dir: String): Map<String, Int> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$dir/colors.xml"))
        val nodes = doc.getElementsByTagName("color")
        return (0 until nodes.length).map { nodes.item(it) as Element }.associate {
            val hex = it.textContent.trim().removePrefix("#")
            it.getAttribute("name") to (if (hex.length == 6) "FF$hex" else hex).toLong(16).toInt()
        }
    }

    private fun widgetPairs(dark: Boolean): List<Pair> {
        val c = colors("values") + if (dark) colors("values-night") else emptyMap()
        val open = { back: Int -> over(c.getValue("tile_open"), back) }
        return listOf("widget_start", "widget_end").flatMap { side ->
            val green = c.getValue(side)
            listOf(
                Pair("widget title on $side", c.getValue("widget_text"), green, 4.5),
                Pair("open tile's name on $side", over(c.getValue("tile_open_text"), open(green)), open(green), 4.5),
                Pair("open tile's outline on $side", over(c.getValue("tile_open_line"), green), green, 1.0), // a hint, R2
            )
        } + listOf("tile_done_start", "tile_done_end").map {
            Pair("ticked tile's name on $it", c.getValue("tile_done_text"), c.getValue(it), 4.5)
        }
    }

    /**
     * Below R5 and left as the designer drew it (007 R11, kept by 008 R16), for the designer to decide: at the light
     * corner of the light widget's green, a name on an open tile is 3.8:1. At the dark end it is 6.2:1.
     */
    private val knownBelow = setOf("light: open tile's name on widget_start")

    @Test fun `008 AC1 - every text has 4,5 to 1 and every mark 3 to 1, in the app and the widget, light and dark`() {
        val below = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            for (p in appPairs(dark) + widgetPairs(dark)) {
                val name = "${if (dark) "dark" else "light"}: ${p.what}"
                val ratio = contrast(p.front, p.back)
                if (ratio < p.min) below += name
                assertTrue("$name is %.2f:1".format(ratio), ratio >= p.min || name in knownBelow)
            }
        }
        assertEquals(knownBelow, below.toSet()) // and nothing else, so a fix shows here
    }

    // ---- no old identity left (008 R1) ----------------------------------------------------------------------

    /** The colours of 002, 006 and 007 that 008 replaced. #1F4A36, #8CC5A6, #CDE8D7 and the widget's are kept. */
    private val old = listOf(
        "2F6B4F", "C69941", "DCEBE1", "F7F5F0", "1A1917", "F6F5F0", "6E9A83", "A9D8BE", "E8E4DC", "FBFAF7",
        "F4F1EB", "E6E1D8", "8C867B", "2B2A27", "F4F1EA", "5F5B53", "B3261E", "F9DEDC", "410E0B", "2A4A3A",
        "0F2A1D", "EDEAE3", "3A3833", "24231F", "201F1C", "2C2B27", "F2B8B5", "601410", "8C1D18", "B5AFA4",
    )

    /** Made from the designer's vectors in design/logo-bina, whose colours are the logo's own. */
    private val fromLogo = setOf(
        "logo_light.xml", "logo_dark.xml", "ic_launcher_foreground.xml", "ic_launcher_monochrome.xml", "splash_mark.xml", "widget_emblem.xml", "mark_light.xml", "mark_dark.xml",
    )

    @Test fun `008 AC2 - no resource or code uses a colour of the old identity`() {
        val files = File("src/main").walk().filter { it.isFile && it.extension in setOf("xml", "kt") && it.name !in fromLogo }
        val found = files.flatMap { file ->
            val text = file.readText()
            old.filter { Regex("(#|0x[Ff]{2})$it", RegexOption.IGNORE_CASE).containsMatchIn(text) }.map { "${file.name}: #$it" }
        }.toList()
        assertEquals(emptyList<String>(), found)
    }

    @Test fun `008 R2 - the logo's colours are the designer's, from design-logo-bina`() {
        val svgs = File("../design/logo-bina").listFiles { f -> f.extension == "svg" }!!.joinToString { it.readText() }.uppercase()
        for (name in listOf("logo_light", "logo_dark", "mark_light", "mark_dark")) {
            for (colour in vector("drawable", name).flatMap { it.split("/") }.filter { it.isNotEmpty() }) {
                assertTrue("$name: $colour", colour in svgs)
            }
        }
    }

    @Test fun `009 - the word بناء shows in the theme chosen in Settings, whatever the phone uses`() {
        // A drawable-night logo follows the phone: with Light chosen on a dark phone, its cream word was on parchment.
        assertFalse(File(res, "drawable-night").exists())
        val word = { name: String -> (0xFF000000 or vector("drawable", name).last().substringBefore("/").removePrefix("#").toLong(16)).toInt() }
        val light = contrast(word("logo_light"), LightColors.background.toArgb())
        val dark = contrast(word("logo_dark"), DarkColors.background.toArgb())
        assertTrue("light word on parchment is %.2f:1".format(light), light >= 4.5)
        assertTrue("dark word on the dark background is %.2f:1".format(dark), dark >= 4.5)
        val ui = File("src/main/java/com/example/habittracker/ui")
        val all = ui.walk().filter { it.extension == "kt" }.joinToString { it.readText() }
        assertFalse("every logo is picked by the app's theme", Regex("R\\.drawable\\.(logo|mark)_").containsMatchIn(all.replace(File(ui, "theme/Theme.kt").readText(), "")))
    }

    // ---- the mark in the top bars and the widget (008 R16, R24) ----------------------------------------------
    /** The colours of each path of a vector drawable, or of an svg, in order: fill then stroke. */
    private fun colours(file: File, fill: String, stroke: String): List<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val paths = doc.getElementsByTagName("path")
        return (0 until paths.length).map { paths.item(it) as Element }
            .map { it.getAttribute(fill).uppercase() + "/" + it.getAttribute(stroke).uppercase() }
    }
    private fun drawable(dir: String, name: String) = File(res, "$dir/$name.xml")
    private fun svg(name: String) = colours(File("../design/logo-bina/$name.svg"), "fill", "stroke")
    private fun vector(dir: String, name: String) = colours(drawable(dir, name), "android:fillColor", "android:strokeColor")
    private fun size(dir: String, name: String): kotlin.Pair<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(drawable(dir, name)).documentElement
        return root.getAttribute("android:width") to root.getAttribute("android:height")
    }

    @Test fun `008 R24 - the top bar's mark is the light arch, and the dark one in the dark theme, 24 dp high`() {
        assertEquals(svg("mark-light"), vector("drawable", "mark_light"))
        assertEquals(svg("mark-dark"), vector("drawable", "mark_dark"))
        assertTrue(svg("mark-light") != svg("mark-dark"))
        assertEquals("38dp" to "24dp", size("drawable", "mark_light"))
        assertEquals("38dp" to "24dp", size("drawable", "mark_dark"))
    }

    @Test fun `008 R16 - the widget's mark is the dark arch with its not-yet blocks softly tinted, 26 dp high`() {
        // 009 R12: the green pier and its #21402F are gone; the next stone keeps its soft tint.
        val soft = mapOf("#3A3A24" to "#50704C")
        val expected = svg("mark-dark").map { c -> c.split("/").joinToString("/") { soft[it] ?: it } }
        assertTrue("the dark arch has its dark next stone", svg("mark-dark").any { "#3A3A24" in it })
        assertEquals(expected, vector("drawable", "widget_emblem"))
        assertEquals("41dp" to "26dp", size("drawable", "widget_emblem"))
    }

    @Test fun `008 R16 - every widget title ends with the mark, 2 dp in from the tiles' edge`() {
        val layouts = File(res, "layout").listFiles { f -> f.name.startsWith("widget_today_") || f.name == "widget_preview.xml" }!!
        assertEquals(5, layouts.size)
        for (layout in layouts) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(layout)
            val views = doc.getElementsByTagName("TextView")
            val title = (0 until views.length).map { views.item(it) as Element }.single { it.getAttribute("android:id") == "@+id/title_row" }
            assertEquals(layout.name, "@drawable/widget_emblem", title.getAttribute("android:drawableEnd"))
            assertEquals(layout.name, "2dp", title.getAttribute("android:paddingEnd"))
        }
    }

    // ---- 009: the five stones, the snackbar's action, the mark only where it belongs -----------------------
    @Test fun `009 R12 - the arch has five stones, and every logo is drawn from the designer's vectors`() {
        // Two cornerstones, one green stone, the keystone, and the next stone in two parts: outline and pale fill.
        assertEquals(6, svg("mark-light").size)
        assertEquals(svg("logo-light").take(6).map { it.substringBefore("/") }, svg("mark-light").map { it.substringBefore("/") })
        assertEquals(svg("icon-foreground-dark"), vector("drawable", "ic_launcher_foreground"))
        assertEquals("the whole logo: arch and word", 7, vector("drawable", "ic_launcher_foreground").size)
        assertEquals(svg("icon-foreground-dark"), vector("drawable", "splash_mark"))
        assertEquals(svg("logo-light"), vector("drawable", "logo_light"))
        assertEquals(svg("logo-dark"), vector("drawable", "logo_dark"))
    }

    @Test fun `009 R14 - the themed icon is the arch alone, in one colour`() {
        val mono = vector("drawable", "ic_launcher_monochrome")
        assertEquals(svg("mark-dark").size, mono.size)
        assertEquals(setOf("#FFFFFF/#FFFFFF"), mono.toSet())
    }

    @Test fun `009 AC10 - no snackbar action is gold, in either theme`() {
        val golds = setOf(LightGridColors, DarkGridColors).flatMap { listOf(it.goldTop, it.goldBottom, it.goldEdge) } +
            listOf(LightColors.tertiary, DarkColors.tertiary, Color(0xFFE4BF6A))
        assertEquals(Color(0xFF8CC5A6), LightColors.inversePrimary)
        for (scheme in listOf(LightColors, DarkColors)) assertTrue("${scheme.inversePrimary}", scheme.inversePrimary !in golds)
    }

    @Test fun `009 AC6 - Month's top bar has the + and no mark, Habits and a month's habits end with the mark`() {
        val ui = File("src/main/java/com/example/habittracker/ui")
        assertFalse(File(ui, "MonthScreen.kt").readText().contains("BrandMark("))
        assertTrue(File(ui, "HabitsScreen.kt").readText().contains("BrandMark("))
        assertTrue(File(ui, "MonthHabitsScreen.kt").readText().contains("BrandMark("))
    }

    @Test fun `009 AC3 AC9 - the lock has no word, and a locked past month names itself`() {
        assertFalse(File(res, "values/strings.xml").readText().contains("name=\"date_header\""))
        assertEquals("%1\$s is locked", string("month_locked"))
        assertEquals("Older days are locked", string("older_days_locked"))
        assertEquals("Unlock older days", string("unlock_older_days"))
        assertEquals("Lock older days", string("lock_older_days"))
    }

    // ---- the name and the widget's texts (008 R9, R19) ------------------------------------------------------

    private fun string(name: String): String {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "values/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }.single { it.getAttribute("name") == name }
            .textContent.replace("\\'", "'")
    }

    @Test fun `008 R9 - the name is بناء, the same in every language`() {
        assertEquals("بناء", string("app_name"))
        val translated = res.listFiles { f -> f.name.startsWith("values-") }!!.map { File(it, "strings.xml") }
            .filter { it.exists() && it.readText().contains("app_name") }
        assertEquals(emptyList<File>(), translated)
    }

    @Test fun `008 AC8 - the widget is called Today's habits, to tick off your habits in one tap`() {
        assertEquals("Today's habits", string("widget_name"))
        assertEquals("Tick off your habits in one tap", string("widget_description"))
    }
}
