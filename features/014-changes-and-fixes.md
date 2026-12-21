# 014 — Changes and fixes: no join, renaming in one month, 6 months on Insights

Status: done
Release: v1.6
Changes: 012 R11 to R13, R27's third item, R36, R37 and R46 (the join, removed); 006 R2 (Rename changes one month,
not every month); 009 R22 (dragging rows on <Month> habits, a fix); 012 R31 to R33 (the goal editor: "Value", no red
boxes, a shorter whole-month line); 011 R5 to R7 and R23 (a third view, "6 months", on Insights and a habit's page; no "This month" on the page of a
habit not in this month); 013 R11 and R12 (the readout's height and the hairline on the year's chart); 010 R13 (This
month's hairline: moss, over the area, R28).
Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "014 · Changes and fixes": 12 boards.

## Problem
The app has some issues in its screens that need fixing, or changing to a better experience.

- **The join confuses.** Users came back saying that "Make it a goal of…" (joining a habit into another one as its
  goal, 012) is hard to understand. We are taking it out.
- **Rename reaches too far.** Renaming a habit on a month's habits page renames it in every month, past ones
  included. People rename when their habit changes ("Project 1H" becomes "Project" in September); they expect that
  month to change, not the months where it really was "Project 1H".
- **Bugs and rough edges:** rows on <Month> habits can't be dragged (holding one lets go after a second); the goal
  editor shows Time's boxes in red as soon as it opens, before anything is typed; the line about the whole month is
  long and hard to follow; "Words" doesn't say what kind of goal it is.
- **Insights has a month and a year, nothing between.** Six months is the span people look at to see whether a habit
  holds.
- **The year's chart, when touched:** the hairline that marks the month only shows between the point and the 100%
  line, so on a 100% month it can't be seen, and the readout sits very close to points at 100%.

## Requirements

### No join (removes 012's join)
- R1: **"Make it a goal of…" is gone:** not in a habit's ⋯ menu on <Month> habits (012 R27 keeps "Set goal" or
  "Change goal" and Delete only), and its page (012 R36), summary and Undo (012 R37) are gone. Renaming to a name that
  is taken no longer offers to join (012 R46): see R2. **Habits already joined stay as they are:** nothing is split
  back, and their checkmarks and goals stay.

### Rename changes one month (changes 006 R2)
- R2: **Rename on <Month> habits renames the habit in that month only.** Other months keep the old name. Example:
  "Project 1H" is tracked in September, November and December, and no habit is called "Project". Renaming it to
  "Project" on September habits gives September "Project", November and December "Project 1H". Habits lists both.
  "Project 1H" leaves Habits only once November and December are renamed too, and no month has it.
- R3: **What moves with the name:** that month's checkmarks and its goal (012), and the habit keeps its place in that
  month's order (009 R20). Other months, their checkmarks and goals don't change. It is one save (001 R18), with a
  snackbar and Undo, as Delete has (005 R12).
- R4: **A new name makes a new habit; a name that exists uses that habit.** Names compare as today (letter case and
  spaces at the ends ignored, 006 R13), archived habits included.
  - A name nobody uses: a new habit with that name, tracked in that month only.
  - The name of a habit not in that month: that month becomes that habit's, with its checkmarks and goal; the
    habit's other months stay. Example: "Project" exists in October; renaming September's "Project 1H" to "Project"
    gives "Project" September and October.
  - The name of a habit already in that month: refused, as today: "“Project” is already in September." Save stays off.
- R5: **A habit left with no month and no checkmarks leaves Habits.** One that has no month but still has checkmarks
  stays, archived, as today (006).
- R6: **The sheet says it:** the rename hint becomes "Only September changes. Other months keep “Project 1H”." (the
  designer may word it). A habit in the month's "Not tracked" section has no month to rename in, so its ⋯ has no
  Rename (TL, Q2).
- R7: **Everything that shows the name follows the month:** Month, the widget, Insights and a habit's page. On
  Insights, September counts for "Project" and November and December for "Project 1H".

### Dragging on <Month> habits (fix, 009 R22)
- R8: **Holding a row lifts it until the finger lets go.** Pressing the handle, or a long press anywhere on the row,
  lifts it (009 R22); it follows the finger, rows make room, and it drops where the finger leaves the screen. It never
  drops by itself while the finger is down, however long it is held still.

### The goal editor (changes 012 R31 to R33)
- R9: **No red until there is something wrong.** Opening the editor, or choosing Time, shows Hours and Minutes empty
  in their normal colours, with no error. While no time is given (both empty, or 0 h 0 min), "Set goal" (or "Save") is
  off and nothing is red. A time that is out of range once typed (over 24 hours) still shows "Between 1 minute and 24
  hours" under the fields. The same for Value: empty is "Set goal" off, never red.
- R10: **"Words" becomes "Value"**: the segmented button reads "Value | Time", and Value's empty error, if it shows,
  says "Write a value". A value is still any few words: "2 pages", "in the mosque", "in the morning".
- R11: **The whole-month line is short.** In place of "All of December's ticks will count at 4 rubʿ, the 1st to the
  14th too.": "**4 rubʿ** counts for all of December, days already ticked too." and, for No goal, "December will have
  no goal, days already ticked too." Same box, same rule for when it shows (012 R33). The designer may word it.

### Insights: 6 months (changes 011 R5 to R7)
- R12: **A third view, "6 months"**, between "This month" and "12 months": the last 6 months, ending with the current
  one (in December: July to December). It is the "12 months" view over half the span: the same cards, order (011 R8),
  head figure (013 R1, R14), lines per goal, legend and labels (012 R17, R40 to R43), readout (013 R6 to R13), and the
  same empty states, said for 6 months ("Not tracked in the last 6 months", 011 R30). A habit is on it when it was
  tracked in the last 6 months.
- R13: **Six months have room:** the designer decides what the wider slots show (for example the months' short names
  "Jul Aug Sep…" in place of single letters) and how the three choices fit on a 360 dp phone at 200 % font.
- R14: **The choice is remembered** as today (011 R7); a habit's page has the views of R17 and R18.
  TalkBack reads "6 months, 2 of 3" and the cards as on "12 months", for 6 months.

### The year's chart when touched (changes 013 R11, R12)
- R15: **The hairline marks the whole month,** as on "This month"'s chart (010 R13): from the top of the plot down to
  the baseline, behind the line and its dots, in the same colour and width as This month's. It shows at every value,
  100% and 0% included, and for a month not tracked. Same on "6 months".
- R16: **More room between the readout and points at 100%:** at least 8 dp between the readout's bottom and the top of
  the highest dot or marker at 100% (the 8 dp markers of 012 R41 included). The designer sets the exact space; the
  plot doesn't move while touching (013 R11).

### A habit's page from Habits (changes 011 R23)
- R17: **"6 months" on a habit's page too:** the page opened from a pill on Habits has the same switch as Insights,
  "This month | 6 months | 12 months", and "6 months" shows that habit's card over the last 6 months, with the taller
  chart (160 dp), legend and head of the page's "12 months" view (011 R23, 012 R44, 013 R14).
- R18: **A habit not in this month has no "This month" view** (fix). The page of a habit in "Not in December" or
  "Archived" on Habits (011 R20) shows no "This month" choice and no current month's statistics: its switch is
  "6 months | 12 months". When the choice remembered (R14) is "This month", the page opens on "6 months", and the
  remembered choice stays "This month" for Insights and other pages. A habit tracked this month keeps the three views;
  a habit never tracked has no switch (010 R21).

## The design
*(Designer, 2026-12-21. Boards are numbered as on the canvas page "014 · Changes and fixes". Sizes in dp and sp,
colours by their palette name. The PM's R1 to R18 stand; the design continues from R19.)*

### December habits and Rename (boards 1 to 3)
- R19: **The ⋯ menu** of a tracked habit: Set or Change goal, Rename, the moves, Delete when the habit can be deleted
  (012 R27 less the join). A "Not tracked" row has no Rename (R6); its menu holds only Delete, when the habit has no
  checkmarks. **A row whose menu would be empty has no ⋯ button**, and a 44 dp space in its place keeps the Track
  buttons in line (Meditate, ticked in October). *(R1, R6)*
- R20: **The rename hint** is the name field's helper text, under the field and left of the counter, in moss, from the
  moment the sheet opens: "Only December changes. Other months keep “Drink water”." (the month on screen, the name as it
  was). Save is on once the name is new and not taken in that month. After Save, the snackbar says "Renamed in
  December", with Undo (R3). *(R6)*
- R21: **A name already in the month** replaces the hint with the error, in terracotta, with the field's outline and
  label: "“Project” is already in December." Save is off; nothing else is offered. A name used only in other months
  shows the hint, as any new name. *(R4)*

### The goal editor (boards 4 to 6)
- R22: **"Value | Time"**, the helper under Value unchanged ("A few words: how much, how or when"). The whole-month box,
  goal in bold: "**4 rubʿ** counts for all of December, days already ticked too."; No goal: "December will have no
  goal, days already ticked too." *(R10, R11)*
- R23: **Nothing typed is not an error.** Time opens with Hours focused, both fields empty in their normal outlines, and
  the line under them says only "From 1 minute to 24 hours."; once a time is typed it reads "Written 1 h 30 min
  everywhere. From 1 minute to 24 hours." as in 012. Set goal is off while there's no time (empty, or 0 h 0 min).
  *(R9)*
- R24: **Out of range is red:** the field that makes it so (Hours at 25) gets a terracotta outline and label, and the
  line under the fields becomes "Between 1 minute and 24 hours" with an alert icon. Set goal stays off. *(R9)*

### Insights, 6 months (boards 7 to 9, 11, 12)
- R25: **The switch** is three equal segments, "This month | 6 months | 12 months", the chosen one sage with the check,
  as 011's. On 360 dp each is 109 dp wide. When a label doesn't fit on one line at the current font size (200 %), every
  label may wrap to two lines, centred; the switch grows to the tallest, and the check is left out so the words fit,
  the sage fill showing the choice. It mirrors in Arabic. A habit's page has the same switch (R17); a habit not in this
  month has two equal halves, "6 months | 12 months" (R18). *(R13, R17, R18)*
- R26: **Six slots, short names:** the chart's width in six; each slot is labelled with the month's short name in the
  phone's language ("Jul Aug Sep Oct Nov Dec"), 11 sp moss, the current month's ink semibold. At 200 % (22 sp) they still
  fit on 360 dp. Plot heights as on 12 months: 95 dp on Insights, 160 dp on a habit's page. Everything else is 12
  months' (R12). *(R13)*
- R27: **The intro** on 6 months: "Your last 6 months. Each point shows how much of that month you ticked." *(R12)*

### Touching a month (board 10, changes 013 R11 and R12)
- R28: **The hairline** is 1 dp, solid moss (onSurfaceVariant), from the 100% line to the baseline at the month's x,
  drawn over the sage area and under the lines and markers, at any value and for a month not tracked. Moss on sage is
  5:1, so it shows inside the green area as well as above it *(TL, 2026-12-21: onSurface at 50 % under the area hid
  it)*. This month's chart uses the same colour and order, so the two charts keep one hairline (R15). *(R15)*
- R29: **The readout's bottom is 14 dp above the 100% line**: the largest marker reaches 6 dp above it (the current
  month's 8 dp gold dot with its 2 dp ring), so 8 dp stay clear. The band above the plot is the readout's height plus 16 dp (2 dp
  above it, 14 under): 40 dp at 100 % font, 56 dp at 200 %. Same on 6 and 12 months. *(R16)*

## Acceptance criteria
- AC1 (R1): Given a tracked habit on December habits, when its ⋯ opens, then there is no "Make it a goal of…".
- AC2 (R1): Given "Project" and "Project 1H", when "Project 1H" is renamed to "project" on December habits and
  "Project" is in December, then the sheet shows "“Project” is already in December.", Save is off and no join is
  offered.
- AC3 (R1): Given a data file with two habits joined by 012, when the app opens, then the joined habit has every
  checkmark and goal it had.
- AC4 (R2, R3): Given "Project 1H" in September, November and December and no "Project", when it is renamed to
  "Project" on September habits, then September shows "Project" with September's checkmarks and goal, in the same
  place; November and December show "Project 1H" with theirs; Habits lists both.
- AC5 (R2, R5): Given AC4, when November and December are renamed to "Project" too, then "Project 1H" is no longer on
  Habits, and "Project" has every checkmark from the three months.
- AC6 (R4): Given "Project" in October only, when September's "Project 1H" is renamed to "project", then "Project" is
  in September and October, with each month's checkmarks, and keeps its name as written.
- AC7 (R3): Given AC4, when Undo is tapped on the snackbar, then September is "Project 1H" again with its checkmarks
  and goal, and "Project" is gone from Habits.
- AC8 (R5): Given "Read" tracked only in September, when it is renamed "Reading" in September, then "Read" is gone
  from Habits; given "Read" with checkmarks in August, which no longer tracks it (006), it stays on Habits.
- AC9 (R6): Given a habit in December's "Not tracked" section, when its ⋯ opens, then it has no Rename; a tracked
  habit's Rename sheet says "Only December changes. Other months keep “<name>”."
- AC10 (R7): Given AC4, then the widget in September (if shown) and Insights count September for "Project" and
  November and December for "Project 1H".
- AC11 (R8): Given December habits with three tracked habits, when the handle of the first is pressed and held still
  for 3 s and then moved below the third, then the row stays lifted all along and drops last on release; the same
  with a long press on the row.
- AC12 (R9): Given the goal editor, when it opens and Time is chosen, then no field and no text is red and "Set goal"
  is off; when Hours is 1, "Set goal" is on; when Hours is 25, "Between 1 minute and 24 hours" shows.
- AC13 (R10): Given the goal editor, then the segmented button reads "Value | Time".
- AC14 (R11): Given December 15 with Quran ticked 12 times, when "4 rubʿ" is chosen, then the box says "4 rubʿ counts
  for all of December, days already ticked too."; for No goal, "December will have no goal, days already ticked too."
- AC15 (R12, R14): Given December, when "6 months" is chosen, then each card's chart has July to December, the head
  figure is the same as on "12 months", and a habit last tracked in March isn't there; leaving and coming back keeps
  "6 months".
- AC16 (R12): Given Quran "2 rubʿ" until October and "4 rubʿ" from November, then "6 months" shows two lines, a legend
  and the "4 rubʿ" label, as "12 months" does for those months.
- AC17 (R15, R28): Given a month at 100%, when it is touched on "12 months" or "6 months", then the hairline runs from
  the 100% line to the baseline through its point, in moss, over the area and under the line and markers; This month's
  chart draws its hairline the same way.
- AC18 (R16): Given a month at 100% with an 8 dp marker, when it is touched, then the readout's bottom is at least
  8 dp above the marker's top.
- AC19 (R12, R13, R15, R16, R17, R18, R25, R26, R28, R29, RTL): Manual check on a 360 dp phone, light and dark,
  Arabic, at 100 % and 200 % font: the three choices and the page's two, "6 months"' slots and labels, the hairline
  and the readout's space; dragging rows on December habits (R8).
- AC20 (R17): Given Read tracked in December, when its pill on Habits is tapped and "6 months" chosen, then its page
  shows Read's card for July to December with the 160 dp chart.
- AC21 (R18): Given Meditate in "Not in December" and "This month" chosen on Insights, when its pill is tapped, then
  its page shows "6 months | 12 months" with "6 months" chosen and nothing of December's month view; back on Insights,
  "This month" is still chosen. The same for an archived habit.

## Edge cases
- **Midnight:** a rename applies to the month on screen; one done on December 31 at 23:59 changes December only.
- **Month and year boundaries:** a new month starts with the month before's habits (001 R1, 002 R9), so a habit
  renamed in December starts January with the new name. "6 months" moves on a month on the 1st, as "12 months" does;
  in January it spans August to January, across the year.
- **An empty month:** nothing to rename or drag; "6 months" shows 011's empty state when no habit was tracked in 6
  months.
- **Many habits:** renaming one month's habit adds a habit to Habits; many such renames make Habits longer until
  every month is renamed (R5).
- **Arabic / RTL text:** Arabic names rename and compare as today; "6 months" mirrors like "12 months"; the hint and
  error read right to left.
- **The app killed mid-save:** a rename moves one month's checkmarks and goal in one save: after a crash either all
  of it happened or none (001 R18). No change to the data file's format.
- **The device clock changing:** the rename uses the month on screen, not the clock; "6 months" ends with the current
  month as the phone's date says, as "12 months" does.
- **Renaming back:** renaming September's "Project" back to "Project 1H" makes September "Project 1H" again (R4), and
  "Project" leaves Habits if no month has it (R5).
- **A goal moving to another habit:** if the habit taking the month has a goal written the same way, the month uses
  it; otherwise the goal is added to that habit's goals (012 R3). The old habit keeps its list.
- **A habit joined before (R1)** renames month by month like any other.

## Out of scope
- Renaming a habit in every month at once. If people miss it after trying 014, a new feature can add it (for example
  from Habits).
- Splitting habits that 012 joined.
- Other spans (3 months, all time).

## Open questions
- Q1 (designer): boards for R6 (the rename hint), R11 (the line's wording), R12 to R14, R17 and R18 (the three-way
  switch, the page's two-way one, and 6 months' chart at 360 dp and 200 % font), R15 and R16. R1, R2 to R5, R7 to R10
  need no new board.
  **Answered (designer, 2026-12-21):** boards 1 to 12 on the canvas page "014 · Changes and fixes", written as R19 to
  R29 under The design. Boards 1, 4 and 5 also show R1, R9 and R10. Reviewed by the PM and accepted by the TL
  (2026-12-21).
- Q2 (TL): R6 removes Rename from "Not tracked" rows, so a habit can only be renamed where it is tracked. Fine, or
  should it rename the habit everywhere from there?
  **Answered (TL, 2026-12-21): removed from "Not tracked", as R6.**
- Q3 (engineer, for the TL, not blocking): renaming a habit to its own name in another letter case ("project 1h" to
  "Project 1H") can't change one month only, since names compare ignoring case (006 R13): it would make two habits of
  one name. Built as "not a new name": Save stays off, nothing is said (R20), so letter case can't be corrected from
  Rename any more. If that is missed, a case-only change could rename the habit in every month.

## Decisions
- 2026-12-21 (PM): R9 keeps the error for a time over 24 hours, because a button that is off with no reason confuses;
  only "nothing typed yet" stops being red.
- 2026-12-21 (PM): R4 lets a rename move a month into an existing habit not in that month. That is the rename doing
  what it says in that month; refusing it would force a new name. Renaming to a habit already in the month is still
  refused, as joining two habits in one month is what 012's join did.
- **Accepted (TL, 2026-12-21)**, after the PM's review of the designer's R19 to R29 and the 12 boards on the canvas
  page "014 · Changes and fixes". The design matches R1 to R18. Not reviewed by the principal engineer (only if the TL
  asks).

## Notes for the engineer
- **The data file:** the edge cases say 014 doesn't change its format. If moving one month's checkmarks and goal to
  another habit (R3, R4) or removing a habit (R5) needs a change after all, it is a new `HabitJsonCodec` version with a
  migration and a test that reads version 4 (CLAUDE.md), and the spec's edge case is updated.
- **Plot heights:** R26 says 95 dp for "6 months" on Insights, "as on 12 months"; 011 R13 says 96 dp. Use whatever
  "12 months" uses in the code, so the two views match.
- **Removing the join:** the page, its strings and icon go (R1), but data written by a join stays readable (AC3).

**Built (engineer, 2026-12-21):**
- No change to the data file: a rename gives the month to another habit (`HabitRules.renameInMonth`), one save, and
  data version 4 reads as before (AC3). The edge case stands.
- Plot heights: "6 months" uses `YearPlotHeight` (96 dp) and `HabitPageYearPlotHeight` (160 dp), as "12 months".
- The drag (R8): the lifted row was drawn by another composable than the row at rest, so Compose made it anew and its
  gesture was cancelled. Now the row stays in place and only its look changes; a new state while a row is held no
  longer drops it either. AC11's test covers the gesture's loop (`followUntilUp`) and checks the code's shape; the
  feel on a finger is AC19's.
- AC17 and AC20 check the chart's drawing order and the page's chart height by reading the code, as 013's tests do;
  how they look is AC19's.
- Seen on the emulator (Pixel, at 1280 px and at 360 dp, 100 % and 200 % font, light and dark, Arabic): dragging
  rows by the handle and by a long press, rename with its hint, error, snackbar and Undo, the goal editor's "Value |
  Time", focus, range line and red field, Insights' and a habit's switch, 6 months' labels, the hairline and the
  readout's space. Found and fixed there:
  - A long-pressed row lifted but didn't follow the finger: the long press read the move after consuming the event,
    which made it zero. Both drags now read it through `dragStep` (AC11's second test).
  - Both segments of a switch showed a check (Value and Time, and Insights' three): the check was passed as the
    icon of the segment not chosen. Now only the chosen one has it.
  - At 200 % on 360 dp, Material's segmented buttons cut "months" to "month". Insights' switch is now drawn in
    `ViewSwitch`, the words shrink a little only when one doesn't fit, and the check shows whenever it fits beside
    every label (on 360 dp at 100 % too, R25).
  - The goal label over a 6 or 12 months chart was blank for the months with no goal; it now reads the habit's name,
    as the legend does (012 R41a).
  - At 200 %, "December habits" (and a long habit name on its page) was cut in half by the 64 dp top bar: titles are
    one line that shrinks to fit (`BarTitle`), "…" only past half size. Not from 014, but on its screens.
- Still to see on a real phone: AC19 as a whole (the drag's feel on a finger, TalkBack). Seen but not 014's: on Month
  at 200 % on 360 dp the column names break mid-word and the day numbers are cut; told the TL.
