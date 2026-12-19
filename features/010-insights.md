# 010 — Insights: how each habit grew this month

Status: in progress (on `feat/009-design-changes`, after 009; not committed)
Release: [v1.4](v1.4.md)
Changes: 009 R16 and 002's tabs (a fourth tab, Insights); 003's reserved row tap on Habits (003 R18, "Out of scope"),
now used to open a habit's chart. 005 R6 (Month's percentage waits for the 3rd, R17).
Reads 009 R20 (the month's order) and doesn't change it.
Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "010 · Insights": ten screens.

## Problem
Up to now the habit tracker is a simple tracking application; we are supposed to add important and useful insights and
analytics. Let's start with a graph showing the growth of fulfilling the habits over the month, in a separate page.

## Requirements (PM)
- R1: There is a graph for each habit that shows, for each day, how many times it has been ticked since the beginning
  of the month, along with a percentage of completion. The logic is as follows:
  1. For a day X that's not in the future, its data point is sum(completed(i)) for i = 1 up to X. completed(i) is 0
     when the habit is unticked on day i, otherwise 1. *(The PM's draft read "up to 28, 29, 30, 31 based on the number
     of days in the month"; the example below shows that X is meant.)*
     For example, if days 1, 3 and 5 are ticked, then f(1) = 1, f(2) = 1, f(3) = 2, f(4) = 2, f(5) = 3, and if today
     is the 28th, all points up to today equal 3, and the completion percentage shows 11 %, because today is not
     counted (3 of the days 1 to 27).
  2. The percentage is the completion up to and including yesterday.
  3. Each graph fits the width of the page, in the way the designer sees appropriate and in line with the design
     principles.
  4. The page has a graph for each habit tracked in the current month.
- R2: This lets people see their progress: a horizontal line shows a stall, and a perfect month is a 45° line, where
  each point is the previous one + 1.
- R3: The page is called Insights; if the designer feels strongly about another name, they can decide. *(Kept:
  Insights.)*

After the first design, the PM asked for three changes:
- U1: Lose the dashed line and just show the ceiling. *(R11)*
- U2: Make habits clickable on the Habits page; they go directly to that habit's insight graph. *(R18 to R22)*
- U3: Start the percentage only from the 3rd day. *(R17; Month too, Q2)*

## The design
### Where it lives (R3)
- R4: **Insights is a fourth tab,** between Month and Habits: Month, Insights, Habits, Settings. Its icon is a line
  rising in steps. Analytics will grow beyond this first chart, so it gets a place of its own rather than a button on
  Month (Material allows 3 to 5 tabs; 360 dp gives each 84 dp, enough for "Insights" at 12 sp).
- R5: **The top bar** says "Insights" and ends with the mark, as Habits does (009 R15). Under it, one line in moss
  names the month and explains the chart: "December so far. Each line climbs one step for every day ticked; the top
  line is every day of the month."

### One card per habit (R1.3, R1.4)
- R6: **Each habit tracked this month has a card,** in the month's order (009 R20), the same order as Month's
  columns. Cards are paper, 18 dp corners, 16 dp from the screen's edges and 12 dp apart, so the chart spans the
  page's width less the margins (328 dp on a 360 dp phone).
- R7: **The card's head:** the habit's name (16 sp, semibold) with "12 of 18 days" under it (13 sp, moss), and the
  percentage on the right (24 sp, bold, ink). The percentage is exactly Month's (005 R6): days ticked ÷ finished
  days, rounded to a whole number; today is not counted (R1.2). "12 of 18 days" uses the same two numbers.

### The chart (R1.1, R2)
- R8: **A line of the running total, day by day.** The x axis runs from the start of the month to its last day (28 to
  31); the y axis from 0 to the number of days in the month. The line starts at 0 at the month's start and, at each
  day up to today, is the number of days ticked so far (R1.1). A ticked day is a step up of one; a missed day is
  flat (R2). Line: 2 dp, emerald, round joins; the area under it is sage, so the total reads as an amount.
- R9: **Today is a gold dot** (8 dp, with a 2 dp paper ring) at the end of the line, with its value beside it. Gold
  is the app's colour for "done". The line counts today's tick at once (R1.1), even though the percentage takes it
  only tomorrow (R1.2, as 005 R6).
- R10: **The future is empty.** No line after today; the plot's background continues, so the space left in the month
  is visible.
- R11: **The ceiling is the month's length** (U1). A line across the top of the plot, 1 dp, solid, in the line colour
  (#CFC6B3), labelled at its start, just under it, "31 days" (the month's number of days, 11 sp, moss): on the left, on the
  right in Arabic. The top left is the one corner the line can never reach, so the label never meets the gold dot or
  its number, even at the end of a perfect month (release review, V3). The y axis runs from 0 to
  that number, so the ceiling is where a line would end if every day of the month were ticked. A perfect month climbs
  one step every day and touches the ceiling on the last day (R2); a habit behind it ends lower. There is no diagonal
  or other guide line.
- R12: **Quiet axes.** Day labels under the plot at 1, 8, 15, 22 and the last day (11 sp, moss), plus today's
  date in ink, semibold. A hairline at 0, and the ceiling of R11 at the top. No other y labels: the dot's value and the
  head's numbers say how many.
- R13: **Touch to read a day.** Touching the chart, or dragging along it, shows a vertical hairline on the nearest
  day and a label above it: "Dec 12 · 8 days" and "ticked" or "not ticked". Letting go hides it after 2 s. Future
  days show nothing.

### Accessibility
- R14: **TalkBack reads each card as one sentence:** "Read. 12 of 18 days, 67 percent. A perfect month would be at
  19 today." Inside the chart, swiping moves day by day: "December 12, 8 days, ticked". Colour never carries meaning
  alone: the gold dot has its number, the ceiling its label.
- R15: **Dark theme** uses the dark palette: line #8CC5A6, area #1F3D2F, dot #E0B85E, ceiling #3A5044 with its label in #A7B1A9.

### Empty and early states
- R16: **No habits this month:** the page shows the mark, "No habits in December yet", and an "Add habits" button
  that opens December habits.
- R17: **The percentage starts on the 3rd of the month** (U3). On the 1st and 2nd, one finished day or none would
  only give 0 % or 100 %, which says nothing yet. So on those two days each card shows "—" instead of the
  percentage, and "Percentage from Jan 3" instead of "1 of 1 day". The line is drawn from the 1st as usual: on the
  1st a single point at today, at 1 if ticked; on the 2nd two days. From the 3rd the card is as R7 ("1 of 2 days,
  50 %"). TalkBack says "Read. Percentage from January 3." on those days.
  - **Month waits too** (Q2; changes 005 R6): on the 1st and 2nd, the column headers show "–" under each name
    instead of a percentage, as they already did on the 1st, and TalkBack adds "percentage from January 3". From the
    3rd they show 005 R6's percentage, so Insights and Month always agree (AC6).

### A habit's chart, from Habits (U2)
- R18: **Every row on Habits opens that habit's chart.** A tap anywhere on the row (64 dp tall, full width) opens a
  page of its own, pushed over Habits; Back returns to Habits at the same scroll position. Each row ends with a
  chevron (›, moss, 20 dp) to show it can be opened. Archived habits open too (003 reserved this tap for them as well).
  TalkBack reads the row as "Read, tracked in December. Button, opens its chart."
- R19: **The page:** a top bar with Back, the habit's name as the title (two lines at most, then "…") and the mark
  (009 R15). Under it, in moss, the month it shows: "December so far" or "November". Then the habit's card, as on
  Insights (R6 to R13), with a taller chart (200 dp) because it is alone, and the same touch readout.
- R20: **Which month it shows.** The current month when the habit is tracked in it. Otherwise the last month it was
  tracked in, finished, so the line runs to the last day: "November", with "Not tracked in December" under the title
  line, and its percentage over all of November's days. A past month's card has no gold dot (there is no today in it);
  the line simply ends at the last day.
- R21: **A habit never tracked** opens the page with the mark, "Journal hasn't been tracked yet", one line ("Add it to
  a month, and its chart will grow here day by day.") and a "December habits" button that opens December habits.
- R22: **Insights and this page are the same card.** Whatever the chart shows on one, it shows on the other on the
  same day. Ticking on Month and coming back updates both.

## Acceptance criteria
- AC1 (R1.1, R8): Given a 31-day month where a habit is ticked on days 1, 3 and 5 and today is the 28th, then its
  points are 1, 1, 2, 2, 3 for days 1 to 5 and 3 for days 6 to 28, and nothing is drawn for days 29 to 31.
- AC2 (R1.2, R7): In the same case the card shows 11 % and "3 of 27 days". When today is ticked, the line's last
  point becomes 4 and the percentage stays 11 %.
- AC3 (R1.4, R6): Given December tracks Drink water, Read and Walk in that order, then Insights shows three cards in
  that order. When Walk is moved first (009 R21), the cards follow. A habit not tracked in December has no card.
- AC4 (R11): Given a habit ticked on every day so far, its line rises one step a day and the card shows 100 %; on the
  month's last day, ticked, the line touches the ceiling. The ceiling is labelled "31 days" in December, "28 days"
  in a 28-day February, and there is no diagonal line.
- AC5 (R8): A 28-day February ends its x axis at 28 and its y axis at 28; a 31-day month at 31.
- AC6 (R7, R17): Insights and Month show the same percentage for the same habit on the same day, and both show none
  on the 1st and 2nd.
- AC7 (R16): Given a month with no habits, Insights shows "No habits in December yet"; "Add habits" opens December
  habits.
- AC8 (R17): On the 1st and the 2nd, each card shows "—" and "Percentage from Jan 3", and the line shows those
  days' ticks. On the 3rd, a habit ticked on the 1st only shows "1 of 2 days" and 50 %.
  Month's column headers show "–" on the 1st and 2nd, and 50 % for that habit on the 3rd.
- AC9 (R8): When a tick on an older day is changed (008 R18, unlocked), the line changes from that day on.
- AC11 (R18, R19): Given Read is tracked in December, when its row on Habits is tapped, then Read's page opens with
  December's chart, the same as its Insights card. Back returns to Habits.
- AC12 (R20): Given Walk 30 min was last tracked in November, when its row is tapped, then its page shows November's
  whole chart, "Not tracked in December", no gold dot, and November's percentage over 30 days.
- AC13 (R18, R20): An archived habit's row opens its page like any other.
- AC14 (R21): Given Journal was never tracked, its page says "Journal hasn't been tracked yet"; "December habits"
  opens December habits.
- AC10 (R13, R14, RTL): Manual check on a device: touch and drag readouts; TalkBack's card sentence and day-by-day
  swipes; Arabic mirrors the chart (day 1 on the right) and writes the numbers and percent sign as the language does.

## Edge cases
- **Midnight:** the page updates at the date change: yesterday's tick moves into the percentage and a new day opens
  on the line. The 1st of a month switches Insights to the new month (R17).
- **Device clock changes:** the page follows the device's date, like Month.
- **Many habits:** the page scrolls; each card is about 220 dp tall.
- **Long names:** wrap to two lines; the percentage stays on the first line.
- **A habit added mid-month** is tracked for the whole month (002), so its line is flat until its first tick and its
  percentage counts all finished days, as Month's does.
- **A habit stopped this month** isn't tracked, so it has no card; its ticks are kept and come back if it is tracked
  again.
- **A habit renamed** (006 R2) keeps its chart; the page's title shows the new name.
- **A habit's page open at midnight** moves on with the day, as Insights does. If the month changes and the habit
  isn't tracked in the new month, the page switches to show the month just ended (R20).
- **A habit's page open on the 1st or 2nd of the month it's tracked in:** "—" and "Percentage from Jan 3", as R17.
- **The app killed mid-save:** the chart reads only saved ticks, as Month does.

## Out of scope
- Past months on Insights (see Q1), comparing habits on one chart, streaks, weeks, goals, and sharing or exporting.
- Insights on the widget.

## Open questions
- Q1 (PM): Should Insights let people look at past months, with Month's month switcher? The design shows the current
  month only, as R1.4 asks; a switcher can be added in the top bar later without changing the cards.
- Q2 (PM): Should Month's column percentage (005 R6) also wait for the 3rd, so the two never differ? **Yes** (R17).

## Decisions
- **A tab, not a button on Month** (R4). Month's top bar already holds the + and the lock (009 R7, R8), and insights
  are meant to grow.
- **Name kept: Insights** (R3). It is short, common in apps, and broad enough for the analytics to come.
- **A line with an area, not bars** (R8). The PM's question is growth over time, which a line answers; a running total
  of 31 bars would be noisy. The area shows the total as an amount.
- **A ceiling, not a diagonal** (R11, U1, PM). With one guide line fewer, the habit's own line stands out. The
  ceiling still shows how far the month can go, with one quiet line.
- **A page of its own, not a jump to the Insights tab** (R18 to R21). Habits lists habits that aren't tracked this
  month, and archived ones, which have no card on Insights; a page can show any habit's chart. It is also where 003
  meant a habit's own page to be, and where its history over several months can grow later. Back returns to Habits,
  as people expect from a row they opened.
- **The percentage from the 3rd, on Insights and Month** (R17, U3, Q2, PM). One finished day can only give 0 % or
  100 %. Month follows so the two screens never disagree.
- **No legend** (R8, R11). One line per chart, and the ceiling is labelled where it ends.

## Notes for the engineer
- Strings: `tab_insights` ("Insights"), `insights_intro` ("%1$s so far. Each line climbs one step for every day
  ticked; the top line is every day of the month."), `insights_ceiling` ("%1$d days"), `insights_empty` ("No habits in
  %1$s yet"), `insights_add` ("Add habits"), `insights_percentage_from` ("Percentage from %1$s", with the month's 3rd as a short date), `insights_readout`
  ("%1$s · %2$d days"), `insights_card_a11y` ("%1$s. %2$d of %3$d days, %4$d percent. A perfect month would be at %5$d
  today.").
- The percentage must come from the same code as Month's (AC6), not a second calculation.
- More strings: `habit_chart_open` ("Opens its chart"), `habit_not_tracked_now` ("Not tracked in %1$s"),
  `habit_never_tracked` ("%1$s hasn't been tracked yet"), `habit_never_tracked_hint` ("Add it to a month, and its
  chart will grow here day by day."). The month habits button reuses `month_habits` ("%1$s habits").

## Review
Build of 19 December 2026, from this spec and the canvas's 010 page (ten screens). It sits on the 009 branch, which
isn't committed yet, because it adds a tab next to 009's Settings. Nothing has been seen on a device yet.

- **How it is built:** one function works out a habit's month (`Progress.of`): the running total for each day up to
  today, the days ticked, and the percentage. Insights, a habit's page and Month all use `Progress.percentage`, so they
  can't disagree (AC6, Notes). The chart is drawn in one canvas; where its points and labels go is a small pure
  function (`ChartGeometry`), tested without a phone. No data change.
- **Unit tested:** AC1 to AC9 and AC11 to AC14, plus R2, R4, R12, R13 (which day a touch reads), R15, R17, R18, R20,
  R22, the edge cases (midnight, a habit added mid-month, renamed, deleted while its page is open, a clock moved back),
  the texts of the Notes, and Arabic's mirrored chart (AC10's geometry). 242 tests pass, including AC6 checked on every
  day of a month.
- **Do the tests notice mistakes?** 16 deliberate mistakes in the totals, the percentage, the order of the cards, a
  habit's page, the chart's geometry and Back were tried one at a time. 15 were caught at once; the one that wasn't (a
  ceiling fixed at 31 days) has a test now, which catches it.
- **Android lint:** no errors, and no new warning.
- **AC11:** the tests of 001 to 009 pass. One changed, because R17 changes it: 005 AC13 "a percentage from the 2nd" is
  now "from the 3rd".
- **Not checked yet (AC10, a device):** touching and dragging the chart, the readout hiding after 2 s, TalkBack's card
  sentence and day-by-day swipes, Arabic, and the cards' height with five habits.

Where the build differs from the spec and the canvas:

- **The percentage is written as Month writes it,** by the phone's language: "89%" in English, where the canvas draws
  "89 %". Month and Insights look the same.
- **Texts the spec doesn't list come from the canvas:** the empty page's line ("Add the habits you want to track…"),
  a habit page's line under the title ("December so far. The line climbs…", "November. Not tracked in December, so
  this is the last month it was tracked."), and Habits' hint, now "Tap one to see its chart; to change them, open a
  month's habits."
- **"1 of 1 day", "Dec 1 · 1 day", "1 day":** counts are plurals, so they read right in English and can in Arabic.
- **A past month's card,** read by TalkBack, leaves out "A perfect month would be at 30 today": there is no today in
  it. The canvas's label keeps it.
- **"Add habits" and "December habits"** open the current month's habits, and switch Month to the current month if a
  past one was showing. Back from there goes to Month, as it always does from a month's habits, not back to Insights.
- **A touch shows the readout at once,** also when the finger then scrolls the page up or down; it hides 2 s later.
- **Today's gold dot** is 2.1:1 on paper in the light theme, below the 3:1 of a mark (dark: 8.6:1). Its number beside it carries the meaning (R14), so
  the build follows the canvas. The line itself passes (9.9:1 on paper, 8.0:1 on its area; dark 8.2:1 and 6.0:1).
- **A habit's page** shows a past month as "November", or "November 2025" in another year, as Habits' rows do.

