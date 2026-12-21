package com.example.habittracker.ui

import androidx.compose.ui.graphics.Color
import com.example.habittracker.domain.Year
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

    @Test fun `009 R16 - Settings says Version 1,6, the v1,6 release`() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionName = \"1.6\""))
        assertTrue(gradle.contains("versionCode = 5"))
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
        assertFalse("replaced by 011 U5's insights_intro_month", "insights_intro" in s)
        assertEquals("%1\$d days", plural("insights_ceiling", "other"))
        assertEquals("No habits in %1\$s yet", s["insights_empty"])
        assertEquals("Add habits", s["insights_add"])
        assertEquals("Percentage from %1\$s", s["insights_percentage_from"])
        assertEquals("%1\$s · %2\$d days", plural("insights_readout", "other"))
        assertFalse("no perfect month today: the dot is on yesterday (011, TL)", File(res, "values/strings.xml").readText().contains("insights_card_a11y\""))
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

    @Test fun `011 AC9 R15 - the year's line breaks at a month without a value`() {
        val values = listOf(null, null, 40, 60, null, 0, 20, null, null, 70, null, null)
        assertEquals(listOf(listOf(2, 3), listOf(5, 6), listOf(9)), YearGeometry.runs(values))
    }

    @Test fun `011 R14 R16 - 12 slots, mirrored in Arabic, from 100 percent at the top to 0 at the bottom`() {
        assertEquals(w / 24, YearGeometry.x(0, w, rtl = false), 0.01f)
        assertEquals(w - w / 24, YearGeometry.x(11, w, rtl = false), 0.01f)
        assertEquals("the current month on the left in Arabic", w / 24, YearGeometry.x(11, w, rtl = true), 0.01f)
        assertEquals(16f, YearGeometry.y(100, top = 16f, height = 96f), 0.01f)
        assertEquals(112f, YearGeometry.y(0, top = 16f, height = 96f), 0.01f)
        assertEquals(11, YearGeometry.monthAt(w - 1f, w, rtl = false))
        assertEquals(11, YearGeometry.monthAt(1f, w, rtl = true))
        assertEquals(0, YearGeometry.monthAt(10f, w, rtl = false))
        val letters = Year.months(java.time.LocalDate.of(2026, 12, 19)).joinToString(" ") { YearGeometry.letter(it, java.util.Locale.ENGLISH) }
        assertEquals("J F M A M J J A S O N D", letters)
    }

    @Test fun `013 R15 - no value beside the current month's gold dot on 12 months`() {
        val chart = File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        val yearChart = chart.substringAfter("private fun YearChart").substringBefore("private fun YearReadout")
        assertFalse(yearChart.contains("drawValue("))
        assertFalse(yearChart.contains("values[last]?.let"))
    }

    @Test fun `011 R10 - the dot's label is right of it, or left of it in the plot's last 40 dp`() {
        assertTrue(ChartGeometry.labelAfter(200f, w, rtl = false, edge = 40f))
        assertFalse(ChartGeometry.labelAfter(270f, w, rtl = false, edge = 40f))
        assertFalse("mirrored", ChartGeometry.labelAfter(20f, w, rtl = true, edge = 40f))
        val (text, first) = ChartGeometry.outOf("%2\$d ÷ %1\$d", "8", "19")
        assertEquals("a language may put the numbers the other way", "19 ÷ 8", text)
        assertEquals("8", text.substring(first))
    }

    @Test fun `011 R24 - both views and the pills use the palette, light and dark`() {
        assertEquals(Color(0xFF1F3D2F), DarkColors.primaryContainer)
        assertEquals(Color(0xFF8CC5A6), DarkColors.primary)
        assertEquals(Color(0xFF15241D), DarkColors.surfaceContainerLowest)
        assertEquals(Color(0xFF2A3D33), DarkColors.outlineVariant)
        val screens = listOf("InsightsScreen.kt", "HabitsScreen.kt").joinToString { File("src/main/java/com/example/habittracker/ui/$it").readText() }
        for (role in listOf("colors.primaryContainer", "colors.primary", "colors.outlineVariant", "colors.surfaceContainerLowest")) {
            assertTrue(role, screens.contains(role))
        }
    }

    @Test fun `011 Notes - the texts of the spec`() {
        val s = strings()
        assertEquals("This month", s["insights_view_month"])
        assertEquals("12 months", s["insights_view_year"])
        assertEquals("How %1\$s is going. Each step up is a day you ticked; the top line is the whole month.", s["insights_intro_month"])
        assertFalse("insights_intro_sorted" in s)
        assertEquals("%1\$d / %2\$d", s["insights_dot_out_of"])
        assertEquals("Your last 12 months. Each point shows how much of that month you ticked.", s["insights_year_intro"])
        assertFalse("R29: the phone's percent format", "insights_ceiling_100" in s)
        assertEquals("%1\$s · today", s["insights_readout_today"])
        assertEquals("Counts tomorrow", s["insights_readout_counts_tomorrow"])
        assertEquals("%1\$s, today, counts tomorrow", s["insights_day_today_a11y"])
        assertEquals("Your line starts tomorrow", s["insights_starts_tomorrow"])
        assertEquals("Not tracked in the last 12 months", s["insights_year_none"])
        assertEquals("%1\$s. Not tracked in the last 12 months.", s["insights_year_none_a11y"])
        assertFalse("the readout shows no days", "insights_month_readout" in s)
        assertEquals("%1\$s so far", s["insights_month_now"])
        assertEquals("%1\$s not tracked", s["insights_month_not_tracked"]) // 013 R6: one line, "Jul not tracked"
        // 013 R4: the card's sentence names its month, and the 12 months' total isn't read.
        assertFalse("insights_year_a11y" in s)
        assertEquals("%1\$s. %2\$s so far, %3\$d of %4\$d days, %5\$d percent.", s["insights_year_a11y_now"])
        assertEquals("%1\$s. %2\$s, %3\$d of %4\$d days, %5\$d percent.", s["insights_year_a11y_month"])
        assertEquals("%1\$s. %2\$s so far. Percentage from %3\$s.", s["insights_year_a11y_from"])
        assertEquals("Tracked in %1\$s (%2\$d)", s["habits_section_now"])
        assertEquals("Not in %1\$s (%2\$d)", s["habits_section_earlier"])
        assertEquals("%1\$s · %2\$s", s["habits_pill_last"])
        assertEquals("%1\$s, tracked in %2\$s", s["habits_pill_now_a11y"])
    }

    @Test fun `011 R18 R19 - pills flow and wrap, look pressed, and open the chart`() {
        val habits = File("src/main/java/com/example/habittracker/ui/HabitsScreen.kt").readText()
        assertTrue(habits.contains("FlowRow("))
        assertTrue(habits.contains("RoundedCornerShape(20.dp)"))
        assertTrue(habits.contains(".heightIn(min = 40.dp)"))
        assertTrue("4 dp of touch area above and below: 48 dp targets, rows 8 dp apart", habits.contains(".padding(vertical = 4.dp)"))
        assertTrue(habits.contains("if (pressed) colors.primaryContainer else colors.surfaceContainerLowest"))
        assertTrue(habits.contains("maxLines = 1"))
        assertTrue(habits.contains("overflow = TextOverflow.Ellipsis"))
    }

    @Test fun `011 R10 R13 - no days copy under a habit's name, on the month's cards or the year's (TL's change)`() {
        val month = File("src/main/java/com/example/habittracker/ui/InsightsChart.kt").readText()
        val subtitle = month.substringAfter("val subtitle = if (percentage == null) {").substringBefore("} else null")
        assertTrue(subtitle.contains("R.string.insights_percentage_from"))
        assertFalse("daysOf" in subtitle)
        val year = File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        // Under the name only the goal, or "Percentage from Dec 3" on the 1st and 2nd (013 R3): never days.
        assertTrue(year.contains("title, percentage, subtitle = startsLater,"))
        assertTrue(year.contains("R.string.insights_percentage_from, fromDay(it.month)"))
        assertFalse(File(res, "values/strings.xml").readText().contains("insights_year_sub"))
    }

    @Test fun `011 R28 - a card's head is one row, the name and the percentage on one baseline, 12 dp above the chart`() {
        val chart = File("src/main/java/com/example/habittracker/ui/InsightsChart.kt").readText()
        val card = chart.substringAfter("internal fun InsightsCard(")
        assertTrue(card.contains("alignByBaseline()"))
        assertTrue(card.contains("verticalArrangement = Arrangement.spacedBy(12.dp)"))
        assertTrue("one line, ending …", card.contains("maxLines = 1, overflow = TextOverflow.Ellipsis"))
        assertTrue("the year's card uses the same head", File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText().contains("InsightsCard("))
    }
}
