# 011 — Insights upgrades: the story of a month and a year

Status: done (8695956)
Release: v1.5
Changes: 010 R5 (the intro line), R6 (the cards' order, now R8's three rules), R7 and R9 (the dot's number gets its "out of"; the
line and dot end at yesterday, T2; no days under the name, T1),
R18 and R19 (Habits' rows become pills; a habit's page gets the same switch as Insights). 003 R5 and 006's Habits list
(rows with a subtitle become pills in sections; the order inside a section is still creation order).
Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "011 · Insights upgrades": ten
screens.

## Problem
The insights are good, but they don't tell a story: the story of what you are doing best and what you are doing worst.
The graphs are not sorted to tell you this. Also, the number of checked habits means very little when you don't know
what to compare it to, so 6 is different from 6 out of 15.
There's another story that needs to be told, that of what you achieved in the past months. When you are using the app
you don't know where you are right now compared to previous months. This could be fixed by having yearly statistics.
Now the habits are increasing, and they are tied to the Insights pages, but the Habits page uses large rectangles for
habits, which doesn't convey their nature (having many habits) or that they are clickable. So redesign the Habits page
to use more elegant pills for habits, applying the best design practices.

## Requirements (PM)
- R1: Show the "out of" number next to the number of times the habit was tracked in the month. Let the designer decide
  where it appears and how, based on the best design practices.
- R2: When opening the Insights section for the current month, the graphs are sorted by the percentage of completion,
  descending, from best to worst.
- R3: Add support for the Insights page to toggle between the current month and the whole year. Let the designer decide
  how to toggle, based on the best design principles; they are free to choose any solution as long as one page contains
  only one type of statistics: either the current month or the past 12 months.
- R4: Habits on the Habits page should be in smaller containers; the PM recommends pills. They should convey that they
  are clickable, navigating to the habit's Insights graph.

After the first design, the PM answered and asked for changes:
- U1: The "out of" beside the gold dot, "8 / 19", is the number meant (Q1). *(R10; T2 later made it "8 / 18", today
  left out)*
- U2: No "All habits" chart (Q2). *(R12 removed)*
- U3: The sort order is three rules, each deciding a tie of the one before: (1) month(habit), the last month the habit
  was tracked, most recent first; (2) percentage(habit), its success in that month, highest first; (3) the habit's
  name, alphabetically. *(R8)*
- U4: Lines instead of bars in the 12 months' view. *(R14)*
- U5: Remove the copy about the sort order from both views' intro lines; use user-friendly copy. *(R9, R11; after
  the build)*

After the build, the TL asked for changes (20 December 2026):
- T1: No "a of b days" under a habit's name, on the month's cards or the year's. *(R10, R13)*
- T2: Only the dot's x / y is left, and today is out of it: ticking today changes neither the percentage nor x. The
  month's line and gold dot end at yesterday. *(R10; changes 010 R9, "today's tick counts at once")*

## The design
Insights keeps its tab, top bar and cards (010). What changes is the order of the cards, the number beside the gold
dot, a switch between the month and the last 12 months, and the Habits tab, which becomes a cloud of pills.

### One switch, two stories (R3)
- R5: **A segmented button under the top bar:** "This month" and "12 months", full width less the 16 dp margins, 40 dp
  tall, 20 dp corners, a 1 dp line border. The chosen half is sage with an emerald check (18 dp) before its text and ink
  text, 14 sp semibold; the other is transparent with moss text. 12 dp below it starts the page's intro line. A
  segmented button is the Material control for two views of the same content, and it says what the other view is
  before anyone taps (tabs inside a tab would compete with the tab bar; a menu would hide the choice).
- R6: **Each view is a page of its own.** "This month" shows only this month's cards (010, with R8 to R10 below);
  "12 months" shows only the year (R11 to R17). Nothing of one view appears in the other (R3).
- R7: **The choice is remembered while the app is open:** leaving Insights and coming back, or opening a habit's page
  from Habits, shows the view last chosen. When the app starts, it is "This month". TalkBack reads "This month, selected,
  1 of 2" and "12 months, 2 of 2".

### One order for both views (R2, U3)
- R8: **Insights sorts its cards by three rules, in turn** (U3); when two habits tie on one rule, the next decides:
  1. **The last month it was tracked, most recent first.** month(habit) is the last month, up to the current one, that
     tracks the habit (006 R9). In "This month" every card is tracked this month, so this rule never separates them;
     in "12 months" habits tracked this month come first, then those last tracked in November, and so on.
  2. **The percentage in that month, highest first.** percentage(habit) is the habit's completion in month(habit):
     Month's own figure (005 R6, 010 R7) for the current month, which leaves out today and has none on the 1st and 2nd
     (010 R17); a past month's ticks ÷ its days. A habit with no percentage yet ties with every other one that has
     none, and comes after those that have one.
  3. **The name, alphabetically,** as the phone's language sorts (a collator: case and accents ignored, so "read" and
     "Read" sit together and Arabic names sort by the Arabic alphabet).
  Because the current month's percentage leaves out today, ticking today never moves a card while you are looking at
  it; the order changes overnight. On the 1st and 2nd, "This month" is in alphabetical order (rule 3).
  A habit's page from Habits shows one card, so it has no order. Habits itself keeps its sections and creation order
  (R20).

### This month (R1, R2)
- R9: **The intro line** (U5): "How December is going. Each step up is a day you ticked; the top line is the whole
  month." The same on every day of the month. It doesn't explain the order: the cards show it.
- R10: **The dot's number gets its "out of"** (R1, U1, T2): the line and the gold dot end at yesterday, the last
  finished day, and beside the dot "8 / 18": the days ticked before today, then " / " and the finished days, the same
  two numbers as the percentage (005 R6, 010 R7). Ticking today moves nothing on the card until midnight. On the 1st
  nothing is finished: no line, no dot, no label. The first number is 12 sp semibold ink, " / 18" is 12 sp regular
  moss, both with the paper halo. It sits right of the dot, or left of it when the dot is in the last 40 dp of the
  plot. The card's head is the name and the percentage only (T1); "Percentage from Dec 3" stays on the 1st and 2nd,
  and a habit's page keeps "Not tracked in December" for a past month (010 R20). TalkBack's card sentence keeps the
  days: "Read. 8 of 18 days, 44 percent." (010 R14 without "A perfect month would be at 19 today").

### 12 months: where you are now (R3)
- R11: **What the view shows:** the last 12 months, ending with the current one (in December: January to December; in
  March: April to March). One card per habit tracked in at least one of those months (archived habits and habits
  never tracked are not there), in R8's order. Intro line (U5): "Your last 12 months. Each point shows how much of that
  month you ticked." A habit's page on "12 months" (R23) has the same line.
- R12: *(Removed: there is no "All habits" card, U2.)*
- R13: **A habit's card:** paper, 18 dp corners, as 010 R6: the habit's name (16 sp semibold, nothing under it, T1)
  and its 12 months' percentage on the right (24 sp bold): ticks out of finished days, in the months that tracked
  it. TalkBack still reads the days (R17). The chart is 96 dp tall.
- R14: **A line through the months** (U4). The plot spans the card less its 16 dp padding (296 dp on a 360 dp phone),
  with 12 equal slots; each month's point is at its slot's centre, as high as the month's percentage of 100%. The
  points are joined by a 2 dp emerald line with round joins, the area under it is sage, and each past month has a
  4 dp emerald dot, so a month tracked alone between two gaps is still a visible point. The current month is a gold
  dot (8 dp, 2 dp paper ring), as today is on the month's chart (010 R9), with its percentage ending at the dot ("44%",
  12 sp semibold ink, paper halo): 10 dp above the dot, or 20 dp below it when the month before was higher, so the
  label never sits on the line coming in. 100% is a 1 dp line at the top of the plot, labelled "100%" (R29) just above
  it at its start (11 sp moss): a point can be in any corner of the plot, so the label sits outside it (010 V3's
  lesson); a 16 dp band above the plot leaves room for it and for the current month's value at 100%. A hairline at 0.
- R15: **Months without a value.** A month that didn't track the habit has no point: the line breaks there, and a 6 dp
  dash sits on the baseline in line colour, so a gap reads as "not tracked" and not as 0%. A month tracked but never
  ticked is a point at 0. The current month on the 1st and 2nd has no percentage yet (010 R17): a dash, and its label
  in ink. Months before the app's first data are blank, with no dash.
- R16: **Labels:** under each slot, the month's first letter (11 sp moss): "J F M A M J J A S O N D"; the current
  month's in ink semibold. Arabic mirrors the chart: the current month is on the left, and labels are the months' short
  Arabic names when the app is translated.
- R17: **Touch to read a month,** as 010 R13: touching the chart, or dragging along it, shows a vertical hairline on
  the nearest month and a label above it: "Mar · 19 of 31 days" and "60%", or "Jul · not tracked". The current month
  says "Dec so far · 8 of 18 days". TalkBack reads each card as "Read. 12 months, 214 of 293 days, 73 percent.
  December 44 percent." and swiping inside the chart moves month by month.

### Habits: a cloud of pills (R4)
- R18: **Each habit is a pill.** Height 40 dp, 20 dp corners, paper, 1 dp line border; the name (15 sp medium, ink, one
  line, ending "…" past the screen's width) and then a chevron › (16 dp, moss); 16 dp before the name, 10 dp after the
  chevron, 6 dp between them. Pills flow in rows, wrapping, 8 dp apart both ways, so the 48 dp touch target is met by
  the pill and its spacing. A habit's name decides its pill's width: five habits fit on two lines instead of five rows,
  and twenty fit on one screen.
- R19: **They look and act like buttons:** the chevron says "opens", and a press turns the pill sage with an emerald
  border (and the ripple). A tap opens the habit's page (010 R18 to R22), on the view chosen in R7. TalkBack reads
  "Read, tracked in December. Button, opens its chart."
- R20: **Sections replace the subtitles.** The rows' subtitles ("Tracked in December", "Last tracked in November",
  "Never tracked") can't fit in a pill, so they become headings (13 sp semibold moss, 32 dp tall, the count in brackets):
  "Tracked in December (5)", then "Not in December (3)" for habits no longer tracked this month (each pill there has its
  last month after the name, 13 sp moss: "Meditate · Oct"), then "Archived (2)", collapsed each time as before (006 R7).
  A section with no habits isn't shown. Inside each section, creation order (003 R5).
- R21: **The intro line:** "Every habit you have created. Tap one to see its chart; to change them, open a month's
  habits." (as now). The mark ends the top bar (009 R15).
- R22: **Long names, Arabic and big text.** A pill is never wider than the screen less the margins (328 dp on a 360 dp
  phone); a longer name ends with "…" and TalkBack reads it whole. An Arabic name is written right to left inside its pill,
  but the chevron follows the app's layout, not the name: it points right in English and left only in an Arabic
  layout, where the pills also flow from the right. At 200 % font a pill grows with its
  text (52 dp), and the rows simply wrap more.

### A habit's page (010 R19, R20)
- R23: **The page from Habits has the same segmented button** under its top bar, and shows only one view: "This month"
  is 010 R19 and R20 unchanged, with the dot's "8 / 18" (R10, T2); "12 months" is that habit's card from R13, with a taller
  chart (160 dp). A habit never tracked (010 R21) has no switch.

### Dark theme
- R24: Both views and Habits use the dark palette: segmented button sage `#1F3D2F` with mint check; the year's line `#8CC5A6`, area
  `#1F3D2F`, dots `#8CC5A6`, current month `#E0B85E`; pills paper `#15241D` with border `#2A3D33`, pressed `#1F3D2F` with a mint border.

### After T1 and T2 (designer, 20 December 2026; built the same day)
- R25: **The bold day is the dot's day.** Under the month's plot, the label in ink semibold moves from today to
  yesterday, the day the dot is on, so "18" under the dot matches "/ 18" beside it (changes 010 R12). Other day labels
  within 3 days of it are hidden, as before.
- R26: **Today explains itself when touched.** Touching today's column shows the readout (010 R13) "Dec 19 · today"
  and "Counts tomorrow", so a tick that doesn't move the line yet isn't a surprise. Days after today show nothing.
  TalkBack on today's slot: "December 19, today, counts tomorrow."
- R27: **The 1st has an empty chart with a reason.** No line, dot or label (R10); in the middle of the plot, "Your
  line starts tomorrow" (13 sp moss, centred). The head shows "—" and "Percentage from Jan 3" (R28). On the 2nd the
  line is day 1 and the dot "1 / 1" or "0 / 1".
- R28: **The head is one row.** Without the days (T1), the name (16 sp semibold, one line, "…") and the percentage
  (24 sp bold) share a baseline, 12 dp above the chart, so each card is 18 dp shorter and more of the list shows. On
  the 1st and 2nd only, "Percentage from Jan 3" stays under the name (13 sp moss): it says why there's a "—", and it
  isn't an "a of b days". A habit's page keeps "Not tracked in December" in its intro line (010 R20).
- R29: **Percent signs follow the phone.** Every percentage, the year's "100%" ceiling included, uses the phone's
  percent format: "44%", "100%" in English, and Arabic's own form when translated. "100 %" with a space goes.
- R30: **A habit last tracked more than 12 months ago,** opened from Habits on "12 months": its card has the name and
  "—", and the plot is empty but for "Not tracked in the last 12 months" (13 sp moss, centred): no line, no dashes.
  TalkBack: "Journal. Not tracked in the last 12 months."

## Acceptance criteria
- AC1 (R8): Given December 19 with five habits at 89, 44, 50, 44 and 17 % in Month's order Drink water, Read, Walk,
  Stretch, Journal, when Insights opens on "This month", then the cards are Drink water, Walk, Read, Stretch, Journal
  (Read and Stretch tie at 44 %, and the name decides).
- AC2 (R8): Given Read's card is shown, when today is ticked on Month and Insights is opened again, then the order of
  the cards is the same as before the tick.
- AC3 (R8, R9): Given January 2, when Insights opens, then the cards are in alphabetical order.
- AC4 (R10, T2): Given Read has 8 ticks before December 19 and one on the 19th, when its card is shown on the 19th,
  then the dot is on December 18 and its label reads "8 / 18".
- AC5 (R5, R6, R7): Given Insights on "This month", when "12 months" is tapped, then only the habits' year cards show; when the Habits tab and then Insights are opened, "12 months" is still chosen; after the app
  restarts, "This month" is chosen.
- AC6 (R11, R13): Given a habit tracked only in October and an archived habit, when "12 months" is shown, then the
  first has a card and the second has none.
- AC7 (R8): Given on December 19 Walk tracked this month at 50 %, Meditate last tracked in October at 90 %, Yoga last
  tracked in November at 20 % and Read tracked this month at 50 %, when "12 months" is shown, then the cards are Read,
  Walk, Yoga, Meditate (rule 1 first: month; rule 2 inside a month; rule 3 between Read and Walk).
- AC8 (R13): Given Read tracked from March to December 19 with 214 ticks, then its card counts 214 of 293 days in 10 months
  (TalkBack says so; the head shows only 73 %, T1) (finished days: March to November, 275, plus 18 days of December).
- AC9 (R15): Given Walk not tracked in July and tracked but never ticked in August, then the line breaks at July, which
  shows a dash on the baseline, and August is a point at 0.
- AC10 (R8): Given two habits tracked this month, "alef" and "Bā", both without a percentage on December 2, then
  "alef" comes before "Bā" (case and accents ignored), and an Arabic-named habit sorts by the Arabic alphabet among
  Arabic names.
- AC11 (R18 to R20): Given habits tracked in December, others last tracked in October, and archived ones, when Habits
  opens, then three sections show with their counts, the pills inside in creation order, and Archived collapsed.
- AC12 (R19, R23): Given Insights on "12 months", when a pill is tapped on Habits, then the habit's page opens on
  "12 months".
- AC13 (R14, R16, R17, R22, RTL): Manual check on a device: the line, its gaps, dots and colours, touch readouts, TalkBack's card
  sentences, Arabic (mirrored chart, pills flowing from the right), 200 % font on a 360 dp phone.
- AC14 (R25): Given December 19, then the bold day label under each month chart is "18", under the dot.
- AC15 (R26): Given December 19, when today's column is touched, then the readout says "Dec 19 · today" and "Counts
  tomorrow".
- AC16 (R27, R28): Given January 1, then each card shows "—", "Percentage from Jan 3" and "Your line starts tomorrow",
  and no line or dot.
- AC17 (R30): Given Journal last tracked 14 months ago, when its page opens on "12 months", then it shows "—" and "Not
  tracked in the last 12 months".
- AC18 (R29): Given an English phone, then every percentage on Insights, the year's ceiling included, is written
  "44%" and "100%", with no space.

## Edge cases
- **The 1st and 2nd:** no percentage; This month is alphabetical (R8); the current month is a dash on the year's chart (R15).
- **Month end and a new month:** on the 1st, the year view moves on a month: the oldest month drops off, the new one
  is a dash. December 31 to January 1 crosses the year without anything special: the view is always the last 12 months.
- **An empty month:** "This month" shows 010 R16's empty state, with the segmented button above it, so "12 months" is
  still reachable. With no habit tracked in 12 months, both views show that empty state.
- **A new user:** months before the first data are blank, with no dash, so the line starts where the data does
  (R15); TalkBack says how many months there are (R17).
- **Many habits:** both views scroll; Habits wraps pills. Twenty habits fit on one 360 dp screen.
- **Long and Arabic names:** one line in pills and card heads, "…" at the edge, read whole by TalkBack (R22).
- **A habit renamed:** names are global (002 R10), so its past months show the new name.
- **A habit removed from this month:** it leaves This month's cards and Habits' first section, and keeps its year card
  (R11) while one of the 12 months tracked it.
- **Killed mid-save, clock change:** nothing is stored by this feature but the switch's choice, which lives in memory
  (R7). A clock moved back or forward recomputes the views from the date.

## Out of scope
- Choosing a year or a range other than the last 12 months; comparing two habits on one chart; streaks.
- Past months on the "This month" view (010 Q1 stays open).
- Changing anything from Habits: it still only lists and opens (006 R5).

## Open questions
- Q1 (PM): R1 asks for the "out of" next to the number of times tracked. The card's head already said "12 of 18 days";
  the number beside the gold dot had none, so R10 adds it there as "8 / 19". Is that the number you meant? **Yes (U1).**
- Q2 (PM): The year view shows "All habits" first (R12), which the requirements don't ask for, because it is the one
  card that answers "where am I compared to previous months" for the whole app. Keep it? **No (U2): removed.**

## Decisions
- **After T1 and T2 (R25 to R30):** with today out of the line, the chart has to say where it stops and why: the
  bold label sits under the dot, today's readout says "Counts tomorrow", and an empty chart on the 1st says when it
  starts. One percent format answers the engineer's question; the phone's is what 010's cards already use.
- **A segmented button, not tabs or a menu (R5):** two views of the same page, both names visible, one tap; tabs would
  stack under the tab bar.
- **"8 / 18", today left out (R10, T2):** the TL's change after the build. The dot, its label and the percentage
  count the same finished days, so ticking today moves nothing until midnight and the head needs no "of 18 days" (T1).
  *(Replaces "8 / 19, with today in the denominator", which counted today's tick at once, as 010 R9 did.)* A slash,
  short and familiar, keeps the label narrow near the plot's edge.
- **The PM's three rules apply to both Insights views (R8, U3):** one order to learn. In "This month" rule 1 ties
  everyone, so it reads as best first, then by name. Habits keeps its sections and creation order (R20): it is a list
  to find a habit in, not a ranking. The TL confirmed: Habits keeps creation order.
- **A collator for names (R8.3):** plain code-point order would put "Zinc" before "apple" and mix Arabic letters
  with their forms; the phone's collator sorts as people expect in their language.
- **The order changes overnight (R8):** the current month's percentage leaves out today, so no card jumps while
  ticking.
- **The year's line (R14, U4):** same marks as the month's chart, so the two views read alike: emerald line, sage
  area, a gold dot for now. Dots on past months keep a month tracked alone visible, since a line needs two points.
- **A dash, not a 0, for months not tracked (R15):** "not tracked" and "tracked and missed" are different stories.
- **Pills in sections (R20):** pills can't carry a subtitle, and the old subtitle was one of three states, so it
  becomes a heading. Creation order inside sections keeps 003 R5's "rows never move" spirit.
- **Accepted (2026-12-20):** the TL accepted the spec with the design on the canvas (page "011 · Insights upgrades",
  eight screens). AC1's habits were listed in the wrong Month order; fixed to match the percentages and the canvas.
- **Pills 40 dp, not Material's 32 dp chips:** names are the content, and 40 dp with 8 dp gaps meets the 48 dp target.

## Notes for the engineer
New strings (English; plurals where counted):
- `insights_view_month` "This month"; `insights_view_year` "12 months".
- `insights_intro_month` "How %1$s is going. Each step up is a day you ticked; the top line is the whole month."
  *(U5, changed after the build: replaces `insights_intro_sorted` and the 1st and 2nd's variant.)*
- `insights_dot_out_of` "%1$d / %2$d" (first number ink semibold, the rest moss; one string so Arabic can order it).
- `insights_year_intro` "Your last 12 months. Each point shows how much of that month you ticked." *(U5, changed
  after the build; also on a habit's page.)*
- `insights_year_sub` *(T1: removed; the year card's head has no line under the name.)*
- `insights_ceiling_100` "100 %". *(R29: removed; the ceiling is 100 in the phone's percent format.)*
- *(R25 to R30:)* `insights_readout_today` "%1$s · today"; `insights_readout_counts_tomorrow` "Counts
  tomorrow"; `insights_day_today_a11y` "%1$s, today, counts tomorrow"; `insights_starts_tomorrow` "Your line starts
  tomorrow"; `insights_year_none` "Not tracked in the last 12 months"; `insights_year_none_a11y` "%1$s. Not tracked
  in the last 12 months."
- `insights_month_readout` "%1$s · %2$d of %3$d days"; `insights_month_now` "%1$s so far · %2$d of %3$d days";
  `insights_month_not_tracked` "%1$s · not tracked".
- `insights_year_a11y` "%1$s. 12 months, %2$d of %3$d days, %4$d percent. %5$s %6$d percent."
- `habits_section_now` "Tracked in %1$s (%2$d)"; `habits_section_earlier` "Not in %1$s (%2$d)"; Archived as before.
- `habits_pill_last` "%1$s · %2$s" (name, short month).

Shared rules for `domain/Progress.kt`: a month's percentage per habit (R13), the last 12 months, month(habit)
and percentage(habit), and the sort with a `java.text.Collator` for names (R8). The pills are a flow row (`FlowRow`) of buttons, each with 4 dp of touch area above and below it, so every target
is at least 48 dp at any font size (the build's choice, accepted by the designer: `minimumInteractiveComponentSize`
adds nothing around a 52 dp pill at 200 %).

## Review

Build of 20 December 2026, on `main`, from this spec's **The design** (R5 to R24). The canvas wasn't opened: the
section said everything the build needed. Committed as 8695956 and released in v1.5. Nothing has been seen on a device.

- **How it is built:** `domain/Progress.kt` gains `Year` (a habit's last 12 months: `MonthPoint` per month, tracked
  or not, before the app's data or not, ticks among finished days) and `Ranking` (R8's three rules, names through a
  `java.text.Collator` at primary strength). `InsightsViewModel` keeps the switch's choice in memory (`choose`,
  `InsightsView`), shared by Insights and a habit's page (R7, R23), and works out only the chosen view's cards (R6).
  The year's chart is `ui/InsightsYearChart.kt`, with its positions in a pure `YearGeometry`; the dot's "8 / 18" is
  built by `ChartGeometry.outOf` from one string, so a language can order the numbers. Habits' sections are
  `HabitsUiState.Ready.now` and `.earlier`, worked out from the statuses; each row gets its `lastMonth`. No data
  change: `HabitJsonCodec` is untouched.
- **Unit tested:** AC1 to AC12 (`011 ACn - …` in `InsightsUpgradesTest`, `ProgressTest`, `HabitsViewModelTest`,
  `InsightsLookTest`), plus R8's "none after any", R10's 40 dp rule, R11's months, R13/R15's current month, R14's
  geometry (slots, mirrored, value below the dot), R16's letters, R24's palette, the Notes' texts, and the edge cases
  (empty month, nothing in 12 months, the 1st moving the year on, a habit removed from this month). 272 tests pass;
  lint has no errors.
- **A bug the tests caught:** AC8 found the year's ticks shared between months (one set for all of them); fixed
  before handing over.
- **Changed tests of earlier features:** 010 AC3 checked Month's order on Insights; it now checks R8's (best first,
  and a move on Month doesn't change it). 006 AC1's flow test expects the row's new `lastMonth`.
- **Removed:** `status_tracked_in` and `status_kept_in`, used only by Habits' old subtitles (R20).

Where the build differs from the spec, or adds to it:
- **The pills' 48 dp target (R18, Notes):** not `minimumInteractiveComponentSize`, which would add its own space
  around a 40 dp pill and none around a 52 dp one at 200 %. Each pill has 4 dp of touch area above and below it
  instead, and the rows no gap of their own: rows are 8 dp apart and every target is at least 48 dp, at any size.
- **Percent signs:** the ceiling is "100 %" (the Notes' string), but the values ("44%", the readout's "60%") use the
  phone's percent format, as 010's cards do. The principal or designer may want one of the two everywhere.
- **TalkBack's year sentence (R17):** two more strings for when the current month has no percentage ("…, 73
  percent.") and when the year has none yet ("Read. 12 months, 1 of 1 days.", on the 2nd for a habit new this month); and three for the month-by-month slots inside the
  chart. Pills read "Read, tracked in December", "Meditate, last tracked in October", "Yoga, archived", with the click
  label "Opens its chart".
- **A habit last tracked more than 12 months ago** opened from Habits on "12 months" shows its card with an empty line
  and "0 of 0 days · 0 months". The spec doesn't say; it's rare, and it's for the designer to decide if it needs its
  own words.

Not checked without a device (AC13, in `v1.5.md`): how the year's line, its dashes, dots and the current month's
label look; touch readouts; the segmented button's look and TalkBack's "selected, 1 of 2"; TalkBack on cards, chart
slots and pills; Arabic (mirrored chart, pills flowing from the right, chevrons); 200 % font on a 360 dp phone; dark
theme; the pills' pressed state and ripple.

**TL's changes T1 and T2 (20 December 2026), built the same day:** the days copy is gone from both cards' heads;
`Progress.of` draws up to yesterday, so the line, the gold dot, its "8 / 18" and the percentage all leave today out.
TalkBack's month card sentence lost "A perfect month would be at 19 today" (`insights_card_a11y` removed; every card
uses the "Read. 8 of 18 days, 44 percent." form) and `insights_year_sub` is removed. 010's tests that checked today's
tick on the line (AC1, AC2, AC4, AC8, R2, R22 and two edge cases) now check the new rule and say so in their names.
273 tests pass; lint has no errors. U5's intro lines are built in the round below. Still to see on a phone: the dot on yesterday, the 1st with an empty chart, and the heads with the name alone.

**The designer's update (U5, R25 to R30), built 20 December 2026:** checked against the spec and the canvas's
`InsightsFirst11` and `HabitOld11` boards (the two empty charts keep the ceiling, the baseline and the labels; no bold
day on the 1st).
- U5: one intro line for "This month", the same every day (`insights_intro_month`, replacing `insights_intro` and
  `insights_intro_sorted`); the year's new line, also on a habit's page. `InsightsUiState.Ready.bestFirst` is gone.
- R25: `ChartGeometry.boldDay` is yesterday, the dot's day; none on the 1st or under a past month.
- R26: `ChartGeometry.dayAt` also reads today in the current month: "Dec 19 · today", "Counts tomorrow"; TalkBack's
  today slot says "December 19, today, counts tomorrow".
- R27: on the 1st, "Your line starts tomorrow" in the middle of the plot (`ChartGeometry.startsTomorrow`).
- R28: both cards share `InsightsCard`: the name (one line, "…") and the percentage on one baseline, 12 dp above the
  chart; on the 1st and 2nd "Percentage from Jan 3" under the name. A habit's page no longer repeats "Not tracked in
  December" in the head: it is in the intro (TalkBack's sentence still says it).
- R29: every percentage, the ceiling included, goes through `formatPercent` (the phone's percent format);
  `insights_ceiling_100` is removed. This answers the build's percent-sign question above.
- R30: a habit with no tracked month in the 12 shows "—" and "Not tracked in the last 12 months", no dashes
  (`YearGeometry.dashes`); TalkBack reads "Journal. Not tracked in the last 12 months." This answers the build's
  "more than 12 months ago" question above.
- Tests: AC14 to AC18 added (`InsightsUpgradesTest`), R28 and the Notes' texts in `InsightsLookTest`; AC3 no longer
  checks the intro. 279 tests pass; lint has no errors. Not seen on a device: the baseline-aligned heads, today's
  readout, the two empty charts, and the new intro lines at 200 % and in Arabic.
