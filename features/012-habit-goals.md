# 012 — Habit goals: one habit that grows

Status: in progress (branch main)
Release: v1.6
Changes: 001 R1 (a month copied from the one before copies its goals too), 002 R10 (goals are global, like names),
006 R1, R2 and R11 (the <Month> habits sheets and menu gain the goal), 007 (the widget's tiles), 010 and 011 (cards
and readouts name the goal; one card per habit, whatever its goals), 011 R14 (the year's chart has a line per goal),
006 R16 (the Create sheet gains "Add a goal"), 009 (Month's header grows to 68 dp in a month with a goal), 007 R2 (a
tile with a goal shows its name on one line), 006's rename rule (renaming to a name that exists offers to
join them, R46). Builds on 011, which is done (8695956).
Design: the [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "012 · Habit goals", 20 boards:
Month light and dark, December habits and its menu, the goal sheet (earlier goals, words, time, 200 % font), Create
(closed and opened), Make it a goal of… (plain, with a shared month, after it, and from Rename), the widget, Insights
"This month" and "12 months" (light, dark), a habit's page on each view, and the chart's anatomy.

## Problem
People's habits grow. Someone reads two rubʿ of the Quran a day for a couple of months, then moves to four. Today
the app only knows habits by name, so they create a second habit, "قراءة القرآن ٤ أرباع", and their history splits
in two: two columns over time, two cards on Insights, two lines on the year's chart. The story the app should
tell, "I went from two rubʿ to four and kept it up", is cut in half, and the year view (011) shows one habit ending
and another one starting.

Users gave more examples of one habit with different goals:
- A **value**, a few words that say how much, how or when: Quran, 2 rubʿ, then 4 rubʿ; Fajr, Fajr in the mosque;
  reading in the morning.
- A **duration**, a time: project, project 1 hour, project 2 hours; reading, reading for 1 hour.

What they ask for is one habit with goals: the habit is the thing they keep up, and the goal is how much, how long
or how, which changes as they grow.

## Requirements (PM)

### What a goal is
- R1: **A habit can have goals.** A goal says what counts as done for that habit. A habit without goals works
  exactly as today, so nobody has to set one.
- R2: **A goal is one of two things, never both:**
  - **a value**: a few words the user types, like "2 pages", "4 rubʿ", "in the mosque" or "in the morning",
    written as typed (trimmed, 1–30 characters);
  - **a duration**: a time, from 1 minute to 24 hours, written the same way everywhere:

  | Duration | Written    |
  |----------|------------|
  | 15 min   | 15 min     |
  | 60 min   | 1 h        |
  | 90 min   | 1 h 30 min |
  | 120 min  | 2 h        |

- R3: **A habit's goals are its own and are global, like its name (002 R10).** Two goals of one habit can't be
  written the same way ("2 rubʿ" twice). Correcting a goal (a typo, "2 rub" to "2 rubʿ") changes it in every month
  that uses it, past months included. Different habits may have goals written the same way ("1 h" for reading and
  for project).
- R4: **A tick still means "done today", now meaning "done at that month's goal".** The app doesn't record how much
  was actually done, and doesn't give part marks.

### A goal per month
- R5: **In each month, a tracked habit has at most one goal**, or none. Month, the widget and Insights show the
  habit with that month's goal. Example: Quran is tracked September to December, with "2 rubʿ" in September and
  October and "4 rubʿ" in November and December. It is one habit: one column in each month and one card on Insights,
  whose 12 months' chart has a line for each goal (R17).
- R6: **A new month keeps the goals of the month before**, as it keeps its habits (001 R1). On January 1, Quran is
  still "4 rubʿ" until the user changes it.
- R7: **The goal is chosen in <Month> habits**, for that month only (as creating and tracking are, 006 R1). A
  tracked habit's ⋯ menu has "Set goal" (or "Change goal" when it has one), which offers:
  - the habit's earlier goals, the most recently used first, to pick again in one tap;
  - "No goal";
  - a new goal (R2).
  Changing the goal of December changes December only: November keeps its goal, and January gets December's
  (R6). In a past month this works while older days are unlocked (009 R18), as other changes there do.
- R8: **The goal is for the whole month.** Changing December's goal on the 15th makes December's ticks, the 1st to
  the 14th included, count at the new goal. The sheet says so before it is applied: "All of December's ticks will
  count at 4 rubʿ." (See Q2 for a change from a given day.)
- R9: **Creating a habit can set its first goal**, without an extra step for those who don't want one: the Create
  sheet (006 R16) has an optional goal. Typing the name of an existing habit (006 R13) offers that habit and
  doesn't ask for a goal; it is tracked with its last goal.
- R10: **A goal that no month uses can be removed** from the habit's list of earlier goals, like deleting a habit
  never ticked (006 R11). A goal that a month uses can't be removed; changing those months' goal frees it.

### One habit from two
- R11: **Two habits can become one, keeping all their checkmarks.** People who already split a habit ("Project",
  "Project 1 hour") need a way back. A habit's ⋯ menu on <Month> habits has "Make it a goal of…": the user picks
  the habit to keep and the goal the merged habit becomes. Worked example:
  - Before: "Project" tracked in September and October with no goal, 40 checkmarks; "Project 1 hour" tracked in
    November and December, 30 checkmarks.
  - The user merges "Project 1 hour" into "Project" as the goal "1 h".
  - After: one habit, "Project", tracked September to December: no goal in September and October, "1 h" in November
    and December, with all 70 checkmarks on the days they were on. "Project 1 hour" no longer exists, and its name
    is free. A snackbar offers Undo, which puts both habits back exactly as they were.
- R12: **A month where both were tracked or ticked keeps every ticked day.** If November tracked both "Project" and
  "Project 1 hour", the merge sheet says so ("Both are in November") and asks which goal the merged habit has in
  that month. A day ticked in either habit is ticked in the merged one. Before confirming, the sheet says what this
  costs: "In November, days ticked in either will count as one." (See Q1.)
- R13: The merged habit keeps the place of the habit kept, in each month's order (009 R20) and in Habits' creation
  order (011 R20).

### Where goals show
- R14: **Month** shows each habit's goal for that month with its name, when the goal fits the column whole, and the
  percentage stays the habit's percentage in that month (005 R6). A goal too wide for its column isn't shown there,
  never cut; it is still read by TalkBack and shown in <Month> habits, on the widget and on Insights (R23 to R25).
- R15: **The widget** shows the goal with the name on each tile (007).
- R16: **Insights, "This month"** (011): each card names the habit and this month's goal. The order and the numbers
  don't change.
- R17: **Insights, "12 months"** (011): one card per habit, whatever its goals, and **one line per goal on its
  chart**, so the user compares what they did at each goal over the year. Example: Fajr with no goal from January
  to June, then "in the mosque" from July to December, is one card with two lines: "Fajr" over January to June,
  and "in the mosque" over July to December, carrying on where the first ends.
  - **Each line has its own colour, marker and label**, so a goal is never told by colour alone: a legend under the
    chart names every goal and its months, and a goal's name sits above the plot where it starts (R41, R41a, R42).
    The months with no goal are a line too, labelled with the habit's name ("Fajr").
  - A line has points only in the months at its goal; each point is that month's percentage (011 R14). A month
    the habit wasn't tracked at all is still a gap with a dash on the baseline (011 R15); a month at another goal
    is no gap, since another line has it.
  - The current month's gold dot (011 R14) sits on the line of this month's goal.
  - A habit with one goal, or none, over the 12 months has one line, as in 011.
  - The readout names the month's goal: "Mar · 4 rubʿ · 19 of 31 days". The card's head keeps the habit's 12 months'
    figures over all its goals (011 R13) and adds the goal now: "4 rubʿ since Nov". Months with no goal say nothing
    about one there.
  - TalkBack's card sentence lists the goals in order: "Fajr. 12 months, 280 of 335 days, 84 percent. Fajr January
    to June, in the mosque July to December."
- R18: **Habits** (011) keeps one pill per habit, not one per goal. A habit's page names its goal in each view.
- R19: **TalkBack** reads the goal after the name: "Quran, 4 rubʿ, 12 of 18 days, 67 percent."

### Saving
- R20: **Nothing is lost on the update.** Every habit starts without goals, and every month looks as it did before.
  An older app version can't read the new file; it sets it aside (001 R19), as with any newer file.

## The design
*(Designer. Boards are numbered as on the canvas page "012 · Habit goals". Sizes in dp and sp, colours by their
palette name. The PM's R1–R20 stand; the design continues from R21.)*

### Writing a goal
- R21: **Everywhere a goal shows, it is written as typed (a value) or by R2's table (a duration)**, and always after
  the habit's name, never instead of it. On one line ("Quran · 4 rubʿ") the separator is " · "; the name and the goal
  are each a bidi-isolated run (`<bdi>`, `BidiFormatter.unicodeWrap`), so an Arabic name with an English goal, or the
  reverse, keeps each part in its own direction and the " · " sits between them in the layout's direction.
- R22: **TalkBack reads the goal after the name, with a comma** (R19): "Quran, 4 rubʿ, …". A cut goal ("in the mos…")
  is read whole.

### Month (boards 1, 2)
- R23: **The goal sits between the name and the percentage in the column's header, only when it fits whole**: 11 sp
  semibold, emerald (mint in dark), one line, centred. The name keeps its two lines (12 sp semibold) and the percentage
  stays 11 sp moss. Gaps 2 dp. *(Design feedback U1.)*
- R24: **A goal wider than its column is not shown on Month, and never cut.** It is measured at the current font size
  against the column's width less 4 dp. On 360 dp with five habits (58 dp columns) that is about 8 Latin characters:
  "4 rubʿ", "1 h", "30 min" and "ركعتان" show; "in the mosque" doesn't. The goal is still in December habits, on
  Insights and the widget, and in the header's TalkBack label. At 200 % font fewer goals fit, and that is fine.
- R25: **The header grows from 60 to 68 dp only in a month where at least one goal shows.** A month without one is
  exactly as today (R20), so moving between months may move the grid by 8 dp. A column with no goal shown has no empty
  line: its name and percentage centre in the 68 dp. At 200 % font the header grows with its text, as today. The
  header button's TalkBack label, goal shown or not: "Quran, 4 rubʿ, 12 of 14 days, 86 percent. Opens December
  habits".

### December habits and its menu (board 3)
- R26: **A tracked habit's subtitle starts with its goal**: "2 rubʿ · 12 of 14 days", the goal 13 sp semibold emerald,
  " · " and the rest 13 sp moss. A habit with no goal: as today. A not-tracked habit shows no goal ("Last tracked in
  October").
- R27: **The ⋯ menu** (a `DropdownMenu`, items 48 dp, 15 sp) gets two items, in this order:
  1. "Set goal" (no goal this month) or "Change goal", with the month's goal under it in 12 sp moss ("2 rubʿ in
     December"), and a target icon. It opens the goal sheet (R28).
  2. "Rename" (as today).
  3. "Make it a goal of…", with a merge icon; opens the page of R36. Not shown when the user has only one habit.
  4. Move up, Move down and Delete, as today (009 R23, 006 R11).
  In a locked past month (009 R18) the two new items do what other changes there do: the "December is locked"
  snackbar with Unlock.

### The goal sheet (boards 4, 5, 6, 18)
- R28: **A bottom sheet (24 dp top corners, paper), title "Quran's goal in December"**, close × at the right, and a
  14 sp moss line: "What counts as done for Quran in December. Other months keep theirs."
- R29: **"Earlier goals"** (13 sp semibold moss heading, hidden when the habit has none), then one radio row per goal
  of the habit, 56 dp min, the most recently used first (AC7): the goal 16 sp semibold, and under it 13 sp moss where
  it is used: "December's goal · used Sep to Dec" for the month's own goal, "Last used in October", or "Not used in any
  month". The month's goal starts selected. Then a row "No goal" (16 sp medium) with "Every tick counts, as before".
  Then "+ New goal" (emerald, 16 sp semibold), which opens the editor (R31) in place of the list; Back or the sheet's
  × closes the editor first, then the sheet.
- R30: **Each earlier goal has a ⋯ (44 × 48 dp)** with "Edit" and "Remove". Edit opens the editor filled with that
  goal, titled "Edit goal", with the line "The new writing shows in every month that uses it, past months included."
  (R3), and the button "Save". Remove is enabled only for a goal no month uses (R10), and removes it at once with a
  snackbar "3 rubʿ is removed." and Undo. For a goal in use it is disabled, with "Used in 4 months" under it.
- R31: **The editor**: a segmented button "Words | Time" (40 dp, as Insights' "This month | 12 months"), Words chosen
  for a new goal, and the kind of the goal being edited.
  - **Words**: one outlined field "Goal", 52 dp, 17 sp, the keyboard's text type with sentences off, helper "A few
    words: how much, how or when" and the counter "6/30". Trimmed on save; typing past 30 characters is stopped.
  - **Time**: two outlined number fields side by side, "Hours" (0–24) and "Minutes" (0–59), the number keyboard, and a
    14 sp moss line that shows how it will be written: "Written **1 h 30 min** everywhere. From 1 minute to 24 hours."
    Empty minutes count as 0.
  - Switching between Words and Time keeps what was typed in each.
- R32: **Errors** show under the field in 13 sp semibold terracotta, and the button is off while one shows:
  - "Write a few words" (Words, empty after trimming), shown only after a tap on the button;
  - "Quran already has “2 rubʿ”" (R3, a goal written the same way as another of this habit, not counting the one
    being edited); the button picks nothing; the user can choose that goal in the list instead;
  - "Between 1 minute and 24 hours" (Time, 0 min, or over 24 h 0 min).
- R33: **The whole-month line (R8)**: when the month has ticks of this habit and the chosen goal differs from the
  month's, a sage box above the button, info icon in emerald, 14 sp ink: "All of December's ticks will count at
  **4 rubʿ**, the 1st to the 14th too." For "No goal": "All of December's ticks will count with no goal." In a month
  with no ticks of the habit it is not shown.
- R34: **The button** is full width, 48 dp, emerald with paper text: "Set goal" on the list and on a new goal, "Save"
  when editing. On the list it is off until the choice differs from the month's. A tap saves once (001 R18), closes
  the sheet, and shows no snackbar (the change shows on the row). At 200 % font the sheet opens full height, scrolls,
  and keeps the button pinned at its bottom (board 18).

### Create (boards 7, 8)
- R35: **Under the name, one row: "Add a goal (optional)"**, 48 dp, emerald 15 sp semibold with a target icon and
  "(optional)" in moss. A tap shows "Goal · optional" with a "Remove" text button at its right, and the editor of R31
  under it; "Remove" puts the row back. The goal's errors (R32) keep Create off. When the name matches an existing
  habit (006 R13), the row and the editor hide, and the habit is tracked with its last goal (R9).

### Make it a goal of… (boards 9, 10, 11)
- R36: **A page, opened from the ⋯ menu, under the Month tab**, top bar "Make it a goal" with Back to December habits
  (no mark: it is a task, like a sheet). A 14 sp moss line: "“Project 1 hour” joins another habit as one of its goals.
  Every checkmark is kept." Then numbered sections, each a 14 sp semibold moss heading over a paper card:
  1. **"1 · Keep this habit"**: radio rows of every other habit: tracked this month first in their order, then the
     others by their last month, then archived ones with "Archived"; each with "Tracked Sep to Dec" or "Last tracked in
     October" under it. Nothing is chosen at first (from Rename, R46, the other habit is), and sections 2 and 3 appear
     once one is.
  2. **"2 · Project 1 hour becomes the goal"**: the kept habit's earlier goals as radio rows (if it has any), then the
     editor of R31. When the name starts with the kept habit's name, the editor is filled with the rest of it ("1
     hour"), read as Time when it is a time ("1 hour", "1H", "90 min", "1h30", any letter case), and a 13 sp moss
     line says "From the name “Project 1 hour”. Change it if it's not right."
  3. **"3 · Both are in November"**, one section per month where both were tracked or ticked (R12), with "Which goal
     does Fajr have in November?" and two radio rows: the goal of each habit there, with "From Fajr in the mosque ·
     ticked 9 days". The incoming habit's goal starts chosen.
  Then the sage box of R33 says what will happen, and what it costs when months are shared:
  "**Project**, tracked Sep to Dec: no goal in Sep and Oct, **1 h** in Nov and Dec. All 70 checkmarks stay on their
  days. The name “Project 1 hour” will be free." / "In November, days ticked in either will count as one: **26 days**,
  not 30." Then "Make it one habit" (R34's button), off until sections 1 and 2 are complete.
- R37: **After it**, December habits shows the kept habit in its place (R13) and the snackbar "Project 1 hour is now
  Project, **1 h**. All 70 checkmarks are kept." with Undo (R11, AC12). The merge and the Undo are one save each.
- R46: **Renaming a habit to the name of another one offers to join them** (board 20, Q6; changes 006's rename rule,
  which refused it with "“Project” already exists."). Names compare ignoring letter case and spaces at the ends, as
  today, and the other habit may be archived. In place of the error and the rename hint, under the field:
  a row with the merge icon (20 dp, emerald) and "You already have **Project**. Make Project 1H one of its goals?"
  (14 sp ink, the name bold), and at its end a 48 dp sage button "Make it a goal" (emerald 15 sp semibold); the row
  wraps the button under the text when it doesn't fit, as the Create sheet's "Track" row does (006 R13). Save stays
  off. TalkBack announces the row when it appears. "Make it a goal" closes the sheet and opens the page of R36 with
  the other habit chosen to keep and the goal filled in from the renamed habit's old name, by R36's rule ("Project
  1H" → Time, 1 h). Back on that page returns to December habits with nothing changed. Typing on in the field (any
  name that isn't taken) puts the hint and Save back.

### The widget (board 12)
- R38: **A tile with a goal shows the name on one line and the goal under it**: name 13 sp (medium on gold), goal 11 sp
  at 72 % of the tile's text colour on an open tile, 78 % of `tile_done_text` on gold, both centred and ending "…".
  A tile without a goal keeps its two-line name. Tiles stay 48 dp. TalkBack: "Quran, 4 rubʿ, done today".

### Insights and a habit's page (boards 13 to 17, 19)
- R39: **"This month"**: a card whose habit has a goal this month gets one line under the name: the goal, 13 sp moss,
  ending "…". Cards without a goal keep the one-row head (011 T1). TalkBack: "Quran, 4 rubʿ. 12 of 18 days, 67 percent."
- R40: **"12 months", the head**: under the name, 13 sp moss, the goal now, and since when it has run without a break.
  *(Clarified, design feedback U3.)*
  - **"Since" names the first month of the current run at this goal**, not the first month the goal was ever used. Go
    back from this month: months not tracked are skipped, and the run ends at the first tracked month with a different
    goal or no goal. The run starts at the earliest tracked month reached at this month's goal.
  - **Show "since" only when the run ends at such a month** inside the 12 months: "1 h since Nov" for Read, though
    "1 h" was also used in August and September, because October was "30 pages"; "in the mosque since Aug" for Fajr,
    whose July wasn't tracked and whose June had no goal.
  - **Otherwise just the goal**: when every tracked month in the 12 has this goal ("4 rubʿ"), including a habit whose
    run is broken only by months not tracked (Walk "30 min" in January to June and August to December: "30 min").
  - No line when this month has no goal, or the habit isn't tracked this month.
- R41: **A line per goal (R17).** Goals are numbered by when they first appear in the 12 months (the months with no goal
  count as a goal, named with the habit). Each has a colour and a marker:

  | Goal | Light, on paper | Dark, on paper | Marker |
  |------|-----------------|----------------|--------|
  | 1    | emerald `#1F4A36` (9.9:1) | mint `#8CC5A6` (8.2:1) | circle, 6 dp |
  | 2    | blue `#2B66A8` (5.8:1) | sky `#8FB9EC` (7.9:1) | square, 6 dp |
  | 3    | plum `#8A4796` (6.0:1) | lilac `#D3A6E0` (7.9:1) | diamond, 8 dp |
  | 4    | rust `#B0601C` (4.6:1) | apricot `#E9A066` (7.4:1) | triangle, 8 dp |

  From the 5th goal, colours and markers repeat from goal 1; the legend still names each. None is gold (done only) or
  terracotta (errors only). Lines are 2 dp, solid, between two months at the same goal. **Where the goal changes from
  one month to the next, a 1.5 dp dashed line (2 on, 3 off) in the new goal's colour joins the two points**: the line
  carries on, and the dash says something changed. The sage area under the line stays one area for all goals (70 % in
  light, 50 % in dark when there is more than one goal). A month not tracked is a gap with a dash, as in 011 R15.
  The gold dot sits on this month's goal line and replaces its marker (011 R14).
- R41a: **Where a goal first appears, its name labels it above the plot** *(design feedback U2)*: in the band above the
  100 % line, 11 sp semibold in the goal's colour with its marker (80 % size) before it, starting 6 dp left of that
  month's point (moved left to stay inside the plot at the right edge), with a 1 dp dotted guide (1 on, 2 off, 60 %)
  from under the label down to the first point. No label for goal 1, nor for a goal coming back ("30 pages" in
  October). A label that would come within 6 dp of the one before is left out; the legend still names it. Hidden from
  TalkBack, which reads R17's sentence. It is there so that a dip at a harder goal ("4 rubʿ" in November) reads as a
  new start, not a fall.
- R42: **The legend**, under the month letters, only when the chart has two lines or more: one entry per goal, in
  order: a 14 dp line in its colour with its marker, the goal 12 sp semibold ink (ends "…" past the card's width), and
  its months 12 sp moss: "2 rubʿ Mar–Oct", "30 pages May–Jul, Oct" (a goal used twice is one entry). Entries wrap,
  16 dp apart, 4 dp between rows. It is hidden from TalkBack, which reads R17's sentence.
- R43: **The readout** (011 R17) names the goal in bold after the month: "**Mar · 2 rubʿ** · 18 of 31 days"; a month
  with no goal: "Mar · 18 of 31 days", as in 011.
- R44: **A habit's page names the goal in both views (R18).** On "12 months" (board 16): the same card with the 160 dp
  chart, the legend, and the head of R40. On "This month" (board 19): under the card's "December", this month's goal in
  13 sp moss ("4 rubʿ"), no line without a goal; TalkBack: "December, 4 rubʿ. 12 of 14 days, 86 percent." The top bar
  keeps the name alone.
- R45: **Habits' pills show no goal** (Q4): one pill per habit, its name only (R18). The Habits tab is unchanged from
  011, so it has no board here: 011's boards 6 to 8 stand.

### Design feedback
- U1 (designer, 2026-12-20): on 360 dp a cut goal ("in the m…") is a guess and crowds the header. → R23, R24.
- U2 (designer, 2026-12-20): moving to a harder goal usually lowers the percentage, so the line dips at the moment of
  growth, and the dashed hand-over doesn't say why. → R41a.
- U3 (PM, 2026-12-20): "since" was ambiguous: R40 said the goal's first month, while AC28 shows the start of the
  current run ("1 h since Nov", though "1 h" was also used in August and September). AC28 is right. → R40, AC28a.

## Acceptance criteria
- AC1 (R2): Given a new duration goal of 90 minutes, then it is written "1 h 30 min"; 60 minutes is "1 h"; 15 minutes
  is "15 min". Given a value goal "  2 pages ", then it is written "2 pages".
- AC2 (R2): Given the goal sheet, when the duration is 0 or over 24 h, or the value is empty or 31 characters, then
  the goal can't be saved and the sheet says why; a goal is either a value or a duration, never both.
- AC3 (R3): Given Quran has "2 rubʿ", when a second goal "2 rubʿ" is entered, then it is refused; when Reading has
  "1 h", Project can have "1 h" too.
- AC4 (R3): Given November and December use "2 rub", when it is corrected to "2 rubʿ", then both months show
  "2 rubʿ".
- AC5 (R5, R7): Given Quran tracked in November and December with "2 rubʿ", when December's goal is changed to
  "4 rubʿ", then December shows "4 rubʿ", November still "2 rubʿ", and Quran is one column and one card.
- AC6 (R6): Given December's Quran is "4 rubʿ", when January 1 comes, then January's Quran is "4 rubʿ".
- AC7 (R7): Given Quran used "2 rubʿ" then "4 rubʿ", when Change goal is opened, then "4 rubʿ" is offered first,
  then "2 rubʿ", then "No goal", then a new goal.
- AC8 (R8): Given December 15 with 10 ticks of Quran at "2 rubʿ", when the goal is changed to "4 rubʿ", then the
  sheet says all of December's ticks will count at the new goal, and after it the 10 ticks are kept and December
  shows "4 rubʿ".
- AC9 (R9): Given the Create sheet, when "Reading" is created with the goal "1 h", then Reading is tracked this
  month with "1 h"; when created without a goal, it has none.
- AC10 (R10): Given Quran's "3 rubʿ" used by no month and "2 rubʿ" used by October, then "3 rubʿ" can be removed
  and "2 rubʿ" can't.
- AC11 (R11): Given the worked example of R11, when "Project 1 hour" is made the goal "1 h" of "Project", then
  "Project" is tracked September to December with no goal, no goal, "1 h", "1 h", has 70 checkmarks on the same
  days, and the name "Project 1 hour" can be used for a new habit.
- AC12 (R11): Given that merge, when Undo is tapped, then both habits, their months, goals and checkmarks are as
  before.
- AC13 (R12): Given November tracked "Fajr" (ticked on the 1st and 2nd) and "Fajr in the mosque" (ticked on the 2nd
  and 3rd), when they are merged with "in the mosque" for November, then November's Fajr is "in the mosque",
  ticked on the 1st, 2nd and 3rd.
- AC14 (R13): Given December's order Walk, Project, Read, Project 1 hour, when "Project 1 hour" is merged into
  "Project", then the order is Walk, Project, Read.
- AC15 (R16, R17): Given Quran "2 rubʿ" from March to October and "4 rubʿ" in November and December, when
  "12 months" is shown, then Quran has one card with two lines, labelled "2 rubʿ" (March to October) and
  "4 rubʿ" (November and December) in different colours, the gold dot on "4 rubʿ", its head says "4 rubʿ since Nov",
  and March's readout names "2 rubʿ".
- AC16 (R17): Given Fajr with no goal from January to June, not tracked in July, and "in the mosque" from August to
  December, then its card has two lines, "Fajr" and "in the mosque", and July is a dash on the baseline.
- AC17 (R20): Given a file saved by v1.5, when the app with 012 opens it, then every habit, month and checkmark is
  there, and no habit has a goal.
- AC18 (R14, R15, R17, R18, R19, RTL): Manual check on a phone: the year chart's coloured lines and their labels,
  in light, dark and for colour-blind users; goals on Month's headers with five habits on 360 dp,
  on the widget's tiles, on Insights and a habit's page; TalkBack; an Arabic habit with an Arabic goal
  ("قراءة القرآن · ٢ ربع") in the English layout; 200 % font.
- AC19 (R23, R25): Given December with Quran "4 rubʿ" and Walk without a goal, then December's header is 68 dp, Quran's
  column shows "Quran", "4 rubʿ", "86%", and Walk's shows no goal line; given November with no goals, its header is
  60 dp.
- AC20 (R24, R25): Given five habits on 360 dp and Fajr's goal "in the mosque", then Fajr's column shows "Fajr" and
  its percentage, no goal and no "…", and its TalkBack label still says "in the mosque"; given that only Fajr has a
  goal, the header stays 60 dp.
- AC21 (R27): Given a tracked habit with no goal, its ⋯ menu has "Set goal" first; with "2 rubʿ" it has "Change goal"
  with "2 rubʿ in December" under it, and "Make it a goal of…" after Rename.
- AC22 (R30): Given Quran's "2 rubʿ" used by 4 months, its ⋯ has Remove disabled with "Used in 4 months"; when "Edit"
  changes it to "2 rubʿ ", it is saved trimmed, and every month shows the new writing.
- AC23 (R31, R32): Given the Time editor, when Hours is 1 and Minutes is 30, the line shows "1 h 30 min"; when both are
  0, it shows "Between 1 minute and 24 hours" and Set goal is off; given Words, when "2 rubʿ" is typed for Quran,
  which has it, it shows "Quran already has “2 rubʿ”".
- AC24 (R33): Given December 15 with Quran ticked 12 times, when "4 rubʿ" is chosen, then the sheet shows "All of
  December's ticks will count at 4 rubʿ, the 1st to the 14th too."; given Project with no ticks in December, no such
  line.
- AC25 (R35): Given the Create sheet, when "Read" is typed and Read exists, then "Add a goal" is hidden.
- AC26 (R36): Given "Project 1 hour" merged into "Project", then the editor is filled with Time, 1 h; given
  "Fajr in the mosque" into "Fajr", it is filled with Words, "in the mosque".
- AC27 (R38): Given Quran "4 rubʿ" on the widget, its tile shows "Quran" and "4 rubʿ"; Drink water with no goal
  keeps its name on two lines.
- AC28 (R40, R41, R42): Given Read at "20 pages" Jan–Apr, "30 pages" May–Jul and Oct, "1 h" Aug–Sep and Nov–Dec, then
  its head says "1 h since Nov", its lines are emerald, blue and plum with circle, square and diamond markers, the
  legend reads "20 pages Jan–Apr", "30 pages May–Jul, Oct", "1 h Aug–Sep, Nov–Dec", and July to August and September
  to October are dashed; above the plot, "30 pages" labels May and "1 h" labels August, and October and November have
  no label.
- AC28a (R40): Given Walk "30 min" from January to June, not tracked in July, and "30 min" from August to December,
  then its head says "30 min", with no "since"; given Fajr with no goal from January to June, not tracked in July, and
  "in the mosque" from August to December, its head says "in the mosque since Aug".
- AC29 (R41a): Given Quran "2 rubʿ" Mar–Oct and "4 rubʿ" Nov–Dec, then "4 rubʿ" labels November in blue above the
  plot, with a dotted guide to November's point, and there is no label over March.
- AC30 (R40): Given Drink water with no goal in any of the 12 months, its card is as in 011: no line under the name,
  one emerald line, no legend.
- AC31 (R44, R45): Given Quran "4 rubʿ" in December, when its pill on Habits is tapped on "This month", then the
  card shows "December" and "4 rubʿ" under it; the pill itself reads "Quran" only.
- AC32 (R46): Given "Project" and "Project 1H", when "Project 1H" is renamed to "project", then the sheet shows "You
  already have Project. Make Project 1H one of its goals?", Save is off, and "Make it a goal" opens Make it a goal with
  Project chosen and Time 1 h filled in; when Back is tapped there, both habits are unchanged.
- AC33 (R41, R42, R21, R23, R38, R34): Manual check on a phone, with AC18: the dashed hand-over and the markers at
  phone size, the legend wrapping with a 30-character goal on 360 dp, the goal sheet at 200 % font with the button
  pinned, and Month's 68 dp header with five habits.

## Edge cases
- **Midnight:** nothing changes at midnight; goals are per month.
- **Month and year boundaries:** on the 1st, the new month copies the goals of the month before (R6), also from
  December to January. A month that was never opened still gets them, since it copies the habits (001 R1).
- **An empty month:** no habits, so no goals; Set goal is only on a tracked habit.
- **Many habits:** five habits still fit on 360 dp; the header grows 8 dp only in a month where a goal shows, and a
  goal too wide for its column isn't shown on Month (R14, R24, R25).
- **Arabic and RTL:** a habit name and a goal may be in different scripts ("Quran · 2 ربع", "قراءة · 1 h"); each
  part is written in its own direction and the " · " sits between them in the layout's direction. A value stays
  as typed, its numbers included. Digits follow the app's language once it is translated.
- **Long goals:** a 30-character value isn't shown on Month (R24), ends with "…" on the widget and in the legend,
  and TalkBack reads it whole.
- **Killed mid-save:** setting a goal, correcting it and merging are each one save; a merge is never half done
  (001 R18). Undo after a restart isn't offered, as with other snackbars.
- **Device clock changing:** goals don't depend on the date beyond which month is current.
- **A goal corrected after merging, or a habit renamed:** names and goals are global, so past months show the
  latest writing (R3, 002 R10).
- **Merging a habit into itself, or into an archived habit:** itself isn't offered; an archived habit can be
  kept, and it is tracked again in the months the other was tracked.
- **A month without a goal between months with one:** it shows no goal, and it is a point on the habit's
  "no goal" line, between the goal's points.
- **Many goals in 12 months:** each goal still gets its line and its legend entry. There are four colours and
  markers; from the 5th goal they repeat, and the legend tells the goals apart by name and months (R41, R42).
- **Going back to an earlier goal:** a goal used in March and again in October is one line, with a break between.

- **A 30-character goal** (design): Month leaves it out (R24) and the widget cuts it with "…"; December habits wraps it; the legend cuts
  it at the card's width; the sheet wraps it. TalkBack reads it whole everywhere.
- **Months with and without goals side by side** (design): the header is 68 dp only where a goal shows (R25), so
  moving from November to December can move the grid 8 dp. Accepted: keeping every month's look unchanged for people
  with no goals matters more.
- **Five goals in 12 months** (design): goal 5 takes goal 1's colour and marker (R41); the legend and TalkBack still
  tell them apart by name and months.
- **Renaming to an archived habit's name** (design): offers the join too (R46); the kept habit is tracked again in the
  months the other was tracked (as the PM's edge case on merging into an archived habit says).
- **A merge with nothing to fill from** (design): when the incoming name doesn't start with the kept name, the editor
  starts empty on Words.

## Out of scope
- Two goals of one habit in the same month (Fajr at home on some days, in the mosque on others), and goals as
  levels where a higher one also counts for a lower one. See Q1.
- Recording how much was actually done (minutes read, pages), part marks, and totals such as "40 hours this month".
- Reminders or targets per goal; suggesting the next goal.
- Translating values; the app in Arabic (v1.5's proposed list).

- A hint that finds split habits by their names and suggests joining them (Q5): not now.

## Open questions
- Q1 (TL, with the users): Is one goal per month enough? It covers growing over time (2 rubʿ then 4), which is what
  the feedback describes. It doesn't cover a habit done at different goals on different days of one month (Fajr at
  home or in the mosque); there, a merge counts both as one (R12). Supporting it would mean levels per tick (the day
  says which goal was met), a larger change to Month and Insights. PM's recommendation: one goal per month now,
  levels later if users ask. **Answered (TL, 2026-12-20): one goal per month, as the PM recommends. Levels wait for
  what users say after trying it.**
- Q2 (TL): A goal changed mid-month counts for the whole month (R8). The other way is "from today": the days before
  keep the old goal. It is more exact, but a month would carry two goals, on Month and on the charts. PM's
  recommendation: the whole month, since the app counts in months and people usually change goals at a month's start.
  **Answered (TL, 2026-12-20): the whole month (R8), with the line that says so before saving (R33).**
- Q3 (designer): Where the goal fits on Month's 58 dp headers and the widget's tiles (R14, R15), and the 12 months'
  chart's lines (R17): the colours, in light and dark and for colour-blind users, where the labels sit on a 296 dp
  plot, and how one line carries on into the next when the goal changes. **Answered: a third line in the header when
  the goal fits whole, which grows to 68 dp in months where one shows (R23 to R25); a second line on the tile (R38); four colours with four
  markers, labels in a legend under the plot where the data can't go, and a dashed hand-over in the new goal's colour,
  and the goal's name above the plot where it starts (R41, R41a, R42).**
- Q4 (designer): Should Habits' pills show the current goal, or only the habit's page (R18)? **Answered: only the
  habit's page (R45). Pills are for finding a habit, and goals would make them long and the list taller (011 R22).**
- Q5 (PM, from the designer): **Should the app point people to "Make it a goal of…" when it sees a split habit?**
  - *Why:* the users 012 is for already have split habits ("Project" and "Project 1 hour", "Fajr" and "Fajr in the
    mosque"). The way back (R11) is the 4th item of a ⋯ menu on December habits, and nothing tells them it exists. If
    they don't find it, goals only help from now on, and their year chart keeps two cards for one habit.
  - *Proposal:* a one-time card on the current month's habits screen (December habits), above "Tracked in December":
    - **When:** two habits, neither archived, where one name is the other followed by a space and more words,
      ignoring case and spaces at the ends: "Project" / "Project 1 hour", "Fajr" / "Fajr in the mosque",
      "قراءة القرآن" / "قراءة القرآن ٤ أرباع". Not "Read" / "Reading" (no space), nor two habits that only share a
      first word ("Walk dog" / "Walk cat"). It can match two truly different habits ("Walk" / "Walk the dog"); "Not
      now" handles those.
    - **What it says:** "Project 1 hour looks like a goal of Project", and under it "Make them one habit and keep
      every checkmark." Buttons: "Make it one" and "Not now".
    - **"Make it one"** opens the Make it a goal page (R36) with Project chosen to keep and "1 h" filled in, as R36
      already does from the name. Nothing changes until the user confirms there.
    - **"Not now"** hides the card for that pair for good. Merging, renaming or archiving either habit also ends it.
    - **One card at a time**, for the pair whose longer-named habit was tracked most recently; the next pair's card
      shows after the first is answered.
    - **Not shown** on Month, the widget or Insights, and never as a notification.
  - *What the PM decides:*
    1. Add it as a requirement, or leave the menu item as the only way? (Designer: add it. Without it, R11 mostly
       goes unused.)
    2. Is "Not now" for good, or should the card come back once, say a month later? (Designer: for good. A hint that
       returns feels like nagging.)
    3. Is the name rule right? It finds the common case without false alarms, but misses splits like "Quran" /
       "Reading Quran". (Designer: keep it narrow.)
  - *See Q6:* renaming to an existing name could lead to the same page; if Q6 is accepted, this hint may not be
    needed.
  - **Answered (TL, 2026-12-20, on the designer's advice): not now. With Q6, people who try Rename are led to the
    join, and the ⋯ menu has it too. A hint needs a saved list of dismissed pairs and can feel like nagging; it
    comes back as a proposal if, after the trial, people still don't find the join. Out of scope for 012.**
  - *Cost for the engineer:* remembering which pairs were dismissed needs a small saved list. If it goes in the data
    file, it is part of 012's new file version (R20); a preference file would avoid touching the format.

- Q6 (PM, from the TL and the designer): **Should renaming a habit to a name that exists offer to join them?**
  - *Why:* someone with "Project" and "Project 1H" may try to join them by renaming "Project 1H" to "Project" (the TL's
    idea: renaming is an action they know, and choosing the name is a deliberate step). Today that rename is refused
    with "“Project” already exists." (006, `error_duplicate`), and the person stops there.
  - *Why not rename, then set the goal, as two steps:* a goal belongs to one month (R7), so after a plain join every
    month that was "Project 1H" would have no goal. The person would have to set "1 h" on each of those months one by
    one, unlocking older days for past months. Between the two steps the history no longer says those months were
    "1 hour", and if they stop there it is lost. Months where both were tracked (R12) would get no choice either.
  - *Proposal (board 20):* the rename sheet doesn't refuse the name. Under the field, in place of the rename hint, a
    row with a merge icon: "You already have **Project**. Make Project 1H one of its goals?" and a 48 dp sage button
    "Make it a goal". Save stays off. The button closes the sheet and opens the Make it a goal page (R36) with
    Project chosen to keep and the goal filled in from the old name ("1H" → Time, 1 h). Nothing changes until the user
    confirms there, with its summary and Undo (R37), so the decision stays conscious and the goal lands on the right
    months in one save. The same holds when the names differ only in letter case ("project"), as names already
    compare that way, and when the existing habit is archived. Creating a habit with an existing name keeps 006 R13
    (track the existing one).
  - *What the PM decides:* add it as a requirement, changing 006's rename rule? (Designer: yes. It meets people where
    they already look, and with it Q5's hint may not be needed: decide the two together.)
  - *New strings if accepted:* `rename_join` "You already have %1$s. Make %2$s one of its goals?",
    `make_it_a_goal` "Make it a goal".
  - **Answered (TL, 2026-12-20, on the designer's advice): yes, as R46.**

## Decisions
- **Goals belong to the habit in a month, not to each tick (R5):** one column and one card per habit, so Month, the
  widget and 011's Insights keep their shape; a monthly tracker that replaced a monthly Notion table
  changes goals by the month.
- **A line per goal on the year's chart (R17, TL):** the point of goals is to see a habit grow, so its goals share
  one chart and are compared there, each with its colour and label, instead of one line whose meaning changes.
- **One part per goal: a value or a duration (R2, TL):** kept simple. A value is free text, because "2 pages" and
  "in the mosque" have no common shape; a duration is a time, so it is written the same way everywhere ("1 h", not
  "1 hour", "60 min", "one hour"). A goal like "1 h in the morning" is written as a value.
- **Accepted (TL, 2026-12-20):** with the TL's answers to Q1, Q2, Q5 and Q6 and the designer's answers to Q3 and Q4,
  and the design on the canvas, page "012 · Habit goals" (20 boards). Not yet reviewed by the principal engineer.
- **Merging is the way back for split habits (R11):** users already have "Project" and "Project 1 hour"; without it,
  goals would only help from now on.

- **Labels in a legend, not on the lines (R42, Q3):** on a 296 dp plot, labels at line ends collide with each other and
  with the gold dot's value (010's lesson); under the month letters the data can't reach them, and they have room for
  the months each goal covers.
- **A marker per goal as well as a colour (R41):** goals 2 to 4 are close in lightness, so blue, plum and rust can't
  be told apart by colour alone for everyone; square, diamond and triangle can.
- **A dashed hand-over in the new goal's colour (R41):** the PM asked that a line carry on where the last ended; solid
  would hide the change, a gap would say "not tracked".
- **One sage area for all goals (R41):** the area says "how much of the month", whatever the goal; tinting it per goal
  would add four more colours to tell apart.
- **A goal on Month only when it fits whole (R24, U1):** a cut goal is a guess on 58 dp; leaving it out keeps the
  header calm, and the goal is one tap away in December habits. Short goals, the common case, still show.
- **A label where a goal starts (R41a, U2):** the percentage at a new, harder goal often drops; naming the goal at
  that point tells the story the feature is for. Labels go above the plot, where the data can't reach (010's lesson).
- **Rename leads to the join; it doesn't do it (R46, Q6):** people try Rename first, so that is where the join is
  offered, but the goal has to land on the right months and shared months need a choice, so the page of R36 does it.
- **No split-habit hint for now (Q5):** with R46 and the menu, the join is reachable where people look; a hint can be
  added after the trial if it isn't.
- **Month's header grows only where needed (R25):** 8 dp less grid in months with goals, and no change at all for
  people who never set one (R20).
- **The goal sheet, not a page (R28):** choosing among a few goals is quick and stays on December habits; merging has
  three steps and a summary, so it is a page (R36).
- **Words and Time as the user's names for value and duration (R31):** shorter than "value" and plainer than
  "duration"; the spec keeps the PM's terms.

## Notes for the engineer
- The file format changes: a new version in `HabitJsonCodec`, with a migration and a test that reads a v1.5 file
  (R20, CLAUDE.md).
- Merge and Undo must be one save each (R11, R12, 001 R18).

- The chart's colours (R41) go in `LocalGridColors` as `goalLines` (light and dark lists of four); markers are drawn
  in `InsightsYearChart.kt`. Contrast values in R41 were computed on paper with the WCAG formula.
- The header height (R24) depends on the shown month only; the widget tile with a goal needs a new layout
  (`widget_tile_open_goal.xml`, `widget_tile_done_goal.xml`) or a second TextView that is `gone` without a goal.
- New strings (English; keys are suggestions):

  | Key | Text |
  |-----|------|
  | `set_goal` | Set goal |
  | `change_goal` | Change goal |
  | `goal_in_month` | %1$s in %2$s |
  | `make_it_goal_of` | Make it a goal of… |
  | `goal_sheet_title` | %1$s’s goal in %2$s |
  | `goal_sheet_hint` | What counts as done for %1$s in %2$s. Other months keep theirs. |
  | `earlier_goals` | Earlier goals |
  | `goal_used_here` | %1$s’s goal · used %2$s |
  | `goal_last_used` | Last used in %1$s |
  | `goal_not_used` | Not used in any month |
  | `no_goal` | No goal |
  | `no_goal_hint` | Every tick counts, as before |
  | `new_goal` | New goal |
  | `new_goal_for` | New goal for %1$s |
  | `edit_goal` | Edit goal |
  | `edit_goal_hint` | The new writing shows in every month that uses it, past months included. |
  | `edit` | Edit |
  | `remove` | Remove |
  | `goal_used_in` (plural) | Used in %1$d month / Used in %1$d months |
  | `goal_removed` | %1$s is removed. |
  | `goal_words` | Words |
  | `goal_time` | Time |
  | `goal_field` | Goal |
  | `goal_words_helper` | A few words: how much, how or when |
  | `goal_hours` | Hours |
  | `goal_minutes` | Minutes |
  | `goal_written` | Written %1$s everywhere. From 1 minute to 24 hours. |
  | `goal_error_empty` | Write a few words |
  | `goal_error_duplicate` | %1$s already has “%2$s” |
  | `goal_error_time` | Between 1 minute and 24 hours |
  | `goal_whole_month` | All of %1$s’s ticks will count at %2$s, the 1st to the %3$s too. |
  | `goal_whole_month_none` | All of %1$s’s ticks will count with no goal. |
  | `save` | Save |
  | `add_goal` | Add a goal |
  | `optional` | (optional) |
  | `goal_optional_heading` | Goal · optional |
  | `duration_min` | %1$d min |
  | `duration_h` | %1$d h |
  | `duration_h_min` | %1$d h %2$d min |
  | `merge_title` | Make it a goal |
  | `merge_hint` | “%1$s” joins another habit as one of its goals. Every checkmark is kept. |
  | `merge_keep` | 1 · Keep this habit |
  | `merge_becomes` | 2 · %1$s becomes the goal |
  | `merge_both_in` | 3 · Both are in %1$s |
  | `merge_which_goal` | Which goal does %1$s have in %2$s? |
  | `merge_from_name` | From the name “%1$s”. Change it if it’s not right. |
  | `merge_from_habit` | From %1$s · ticked %2$d days |
  | `merge_tracked_span` | Tracked %1$s to %2$s |
  | `merge_shared_cost` | In %1$s, days ticked in either will count as one: %2$d days, not %3$d. |
  | `merge_confirm` | Make it one habit |
  | `merged_message` | %1$s is now %2$s, %3$s. All %4$d checkmarks are kept. |
  | `goal_since` | %1$s since %2$s |
  | `readout_goal` | %1$s · %2$s · %3$d of %4$d days |
  | `rename_join` | You already have %1$s. Make %2$s one of its goals? |
  | `make_it_a_goal` | Make it a goal |

  The merge summary (R36) is built from parts per case; the engineer may propose its exact strings in the build, and
  the designer checks them in the review.

### From the build (engineer, 2026-12-20)
Where the build chose something the spec leaves open, or differs from it, for the reviews to confirm or send back:
- **Format version 4** (`HabitJsonCodec`): each habit has `goals` (`{"id","words"}` or `{"id","minutes"}`), and a
  `goals` object gives, per month entry of `links`, habit id to goal id. A month's goals are inherited with its links,
  which is R6. Version 3 files open with no goals (AC17).
- **Durations are written in code** (`Goals.writeMinutes`: "1 h 30 min"), not in `strings.xml`, so the widget,
  Month, Insights and TalkBack write them alike; they move to resources when the app is translated.
- **Two goals written the same way** compare ignoring letter case, as names do, and a words goal "1 h" counts as the
  same writing as the time 1 h (R3).
- **A goal stays with the habit when unlinked**: unlinking drops the month's goal and Undo brings it back; tracking a
  habit again (the "+" or Create's Track) gives it the goal of the last month that tracked it (R9).
- **The join's shared months** (R12, section 3) are the months that track both. A month where one is tracked and both
  were only ticked gets no choice; its days still count as one, and the summary's checkmark total says so.
- **The join's Undo** is refused if the habits or months changed after the join (another change came first); ticks
  of other habits made since are kept.
- **"Make it a goal of…" is on not-tracked rows too**, after Rename, so an archived split habit can be joined.
- **The join page's section 2**: when the kept habit has earlier goals, the editor is a "New goal" radio row after
  them; the name's goal picks an earlier goal written the same way instead of the editor.
- **The summary's strings** (R36), from parts: `merge_summary_head` "%1$s, tracked %2$s:", `merge_summary_part`
  "%1$s in %2$s" per goal ("no goal in Sep and Oct", "1 h in Nov and Dec"), `merge_summary_kept` "All %1$d checkmarks
  stay on their days.", `merge_summary_free`, and one `merge_shared_cost` line per month with days ticked in both.
  Months are written "Sep", "Sep and Oct" or "Sep to Dec".
- **Labels above the chart (R41a)** sit in a 16 dp band of their own over the "100 %" band, only on a chart with a
  label, so they never meet "100 %" or the current month's value. The designer may want them in the "100 %" band.
- **Month's header** keeps 009's TalkBack shape with the goal in the name: "Quran, 4 rubʿ, habit. Opens December
  habits", then the percentage as its state, rather than R25's one sentence.
- **The readout** (R43, changed by the TL on 2026-12-20 after the designer's update): no days. It reads "**Mar ·
  2 rubʿ**", "**Mar**", "**Dec so far · 4 rubʿ**" or "**Dec so far**", all bold, with the percentage under it.
  011's "· 19 of 31 days" is gone from the readout; TalkBack's month-by-month sentences keep the days.
- **Not seen on a phone**: everything on screen (AC18, AC33), the goal sheet's Back closing the editor first, and the
  sheet at 200 % font with its button pinned.

## Review
