package com.example.habittracker.ui

import androidx.compose.ui.graphics.Color
import com.example.habittracker.ui.theme.DarkColors
import com.example.habittracker.ui.theme.DarkGridColors
import com.example.habittracker.ui.theme.LightColors
import com.example.habittracker.ui.theme.LightGridColors
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Insights' chart, tabs and words (010 R4, R5, R8 to R15, R18, Notes for the engineer). */
class InsightsLookTest {
    private val w = 296f

    @Test fun `010 R8 - the month's start is at 0 and its last day at the end, so the line fits the card`() {
        assertEquals(0f, ChartGeometry.x(0, 31, w, rtl = false))
        assertEquals(w, ChartGeometry.x(31, 31, w, rtl = false))
        assertEquals(181.4f, ChartGeometry.x(19, 31, w, rtl = false), 0.05f) // the canvas's dot on the 19th
        assertEquals(w, ChartGeometry.x(28, 28, w, rtl = false))
    }

    @Test fun `010 R11 - 0 is at the bottom, and the month's length is the ceiling at the top`() {
        assertEquals(112f, ChartGeometry.y(0, 31, 112f))
        assertEquals(0f, ChartGeometry.y(31, 31, 112f))
        assertEquals(50.6f, ChartGeometry.y(17, 31, 112f), 0.05f) // the canvas's Drink water, 17 on the 19th
        assertEquals("a perfect February touches the ceiling (AC4, AC5)", 0f, ChartGeometry.y(28, 28, 112f))
        assertEquals(56f, ChartGeometry.y(14, 28, 112f))
    }

    @Test fun `010 AC10 - in Arabic the chart is mirrored, day 1 on the right`() {
        assertEquals(w, ChartGeometry.x(0, 31, w, rtl = true))
        assertEquals(0f, ChartGeometry.x(31, 31, w, rtl = true))
        assertEquals(1, ChartGeometry.dayAt(w - 1f, 31, w, rtl = true, lastDay = 19))
        assertTrue(ChartGeometry.labelX(1, 31, w, rtl = true) > ChartGeometry.labelX(31, 31, w, rtl = true))
    }

    @Test fun `010 R13 - a touch reads the nearest day, and a day still to come shows nothing`() {
        assertEquals(1, ChartGeometry.dayAt(0f, 31, w, rtl = false, lastDay = 19))
        assertEquals(1, ChartGeometry.dayAt(9f, 31, w, rtl = false, lastDay = 19))
        assertEquals(12, ChartGeometry.dayAt(ChartGeometry.labelX(12, 31, w, rtl = false), 31, w, rtl = false, lastDay = 19))
        assertEquals(19, ChartGeometry.dayAt(181f, 31, w, rtl = false, lastDay = 19))
        assertNull(ChartGeometry.dayAt(200f, 31, w, rtl = false, lastDay = 19))
        assertEquals(31, ChartGeometry.dayAt(w + 20f, 31, w, rtl = false, lastDay = 31))
        assertEquals(2_000L, ReadoutMillis)
    }

    @Test fun `010 R11 - the ceiling's label is at its start, on the right in Arabic (v1,4 review, V3)`() {
        val chart = File("src/main/java/com/example/habittracker/ui/InsightsChart.kt").readText()
        assertTrue(chart.contains("drawText(ceilingText, topLeft = Offset(if (rtl) w - ceilingText.size.width else 0f,"))
    }

    @Test fun `009 R9 - the line between weeks is the canvas's, light and dark (v1,4 review, V2)`() {
        assertEquals(Color(0xFFE8E0CF), LightGridColors.weekLine)
        assertEquals(Color(0xFF2A3D33), DarkGridColors.weekLine)
    }

    @Test fun `009 R16 - Settings says Version 1,4 (v1,4 review, V4)`() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionName = \"1.4\""))
        assertTrue(gradle.contains("versionCode = 3"))
    }

    @Test fun `010 R12 - day labels at 1, 8, 15, 22 and the last day`() {
        assertEquals(listOf(1, 8, 15, 22, 31), ChartGeometry.labelDays(31))
        assertEquals(listOf(1, 8, 15, 22, 28), ChartGeometry.labelDays(28))
    }

    @Test fun `010 R8 R15 - the chart's colours, light and dark`() {
        with(LightGridColors) {
            assertEquals(listOf(0xFF1F4A36, 0xFFDCE9DF, 0xFFD6A94E, 0xFFCFC6B3, 0xFFE3DAC7).map(::Color), listOf(chartLine, chartArea, chartDot, chartCeiling, chartBase))
        }
        with(DarkGridColors) {
            assertEquals(listOf(0xFF8CC5A6, 0xFF1F3D2F, 0xFFE0B85E, 0xFF3A5044, 0xFF2A3D33).map(::Color), listOf(chartLine, chartArea, chartDot, chartCeiling, chartBase))
        }
        assertEquals("the ceiling's label in the dark", Color(0xFFA7B1A9), DarkColors.onSurfaceVariant)
        assertEquals(LightColors.primary, LightGridColors.chartLine)
    }

    @Test fun `010 R4 - Insights is the second tab, a habit's chart belongs to Habits, and Back goes to Habits from it`() {
        assertEquals(listOf(Screen.Month, Screen.Insights, Screen.Habits, Screen.Settings), Screen.entries.filter { it.tab == it })
        assertEquals(Screen.Habits, Screen.HabitChart.tab)
        assertEquals(Screen.Month, Screen.MonthHabits.tab)
        assertEquals(Screen.Habits, Screen.HabitChart.back)
        assertEquals(Screen.Month, Screen.Insights.back)
        assertNull(Screen.Month.back)
        val main = File("src/main/java/com/example/habittracker/MainActivity.kt").readText()
        val order = listOf("tab_month", "tab_insights", "tab_habits", "R.string.settings").map { main.indexOf(it) }
        assertEquals(order.sorted(), order)
        assertTrue(File("src/main/res/drawable/ic_insights.xml").readText().contains("M4,17 H8 V13 H12 V10 H16 V6 H20"))
    }

    private val res = File("src/main/res")
    private fun strings(): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "values/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute("name") to it.textContent.replace("\\'", "'") }
    }
    private fun plural(name: String, quantity: String): String {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "values/strings.xml"))
        val nodes = doc.getElementsByTagName("plurals")
        val p = (0 until nodes.length).map { nodes.item(it) as Element }.single { it.getAttribute("name") == name }
        val items = p.getElementsByTagName("item")
        return (0 until items.length).map { items.item(it) as Element }.single { it.getAttribute("quantity") == quantity }.textContent
    }

    @Test fun `010 Notes - the texts of the spec`() {
        val s = strings()
        assertEquals("Insights", s["tab_insights"])
        assertEquals("%1\$s so far. Each line climbs one step for every day ticked; the top line is every day of the month.", s["insights_intro"])
        assertEquals("%1\$d days", plural("insights_ceiling", "other"))
        assertEquals("No habits in %1\$s yet", s["insights_empty"])
        assertEquals("Add habits", s["insights_add"])
        assertEquals("Percentage from %1\$s", s["insights_percentage_from"])
        assertEquals("%1\$s · %2\$d days", plural("insights_readout", "other"))
        assertEquals("%1\$s. %2\$s, %3\$d percent. A perfect month would be at %4\$d today.", plural("insights_card_a11y", "other"))
        assertEquals("%1\$d of %2\$d days", plural("insights_days_of", "other"))
        assertEquals("Opens its chart", s["habit_chart_open"])
        assertEquals("Not tracked in %1\$s", s["habit_not_tracked_now"])
        assertEquals("%1\$s hasn't been tracked yet", s["habit_never_tracked"])
        assertEquals("Add it to a month, and its chart will grow here day by day.", s["habit_never_tracked_hint"])
        assertEquals("%1\$s habits", s["month_habits_title"])
        assertEquals("%1\$s, percentage from %2\$s", s["completion_from_description"])
        assertFalse("005's line for the 1st is replaced by R17's", "no_completion_description" in s)
    }

    @Test fun `010 R18 - every row on Habits opens its chart, with a chevron that turns in Arabic`() {
        val habits = File("src/main/java/com/example/habittracker/ui/HabitsScreen.kt").readText()
        assertTrue(habits.contains("onClickLabel = stringResource(R.string.habit_chart_open)"))
        assertTrue(habits.contains("R.drawable.ic_chevron"))
        assertTrue(File(res, "drawable/ic_chevron.xml").readText().contains("android:autoMirrored=\"true\""))
        assertEquals("Every habit you have created. Tap one to see its chart; to change them, open a month's habits.", strings()["habits_hint"])
    }
}
