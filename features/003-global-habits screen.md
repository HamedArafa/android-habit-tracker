# 003 — Habits management screen

Status: in progress (branch `feat/003-habits-management`; built, not merged; see Review)
Release: v1.1
Changes: 002 R1 (library and month selection become two screens), 002 R3 (Delete becomes Archive: only
for habits not in the current month, and it can be restored), 002 R5 (a past month also shows habits
removed during it that have checkmarks), 002 R6 (archived names count as taken; no
"Track instead" in the New habit sheet), 002 R12 (a new habit is not linked automatically), 002 R13
(the setup view is replaced by the Habits screen), 002 R15 and R16 (switches in one list become two
sections), 002 R17 (archiving has Undo, no dialog)

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "003 · Habits management"

## Problem
The starter screen shows only one time, it's not reusable, and after that managing habits is done
only through the current month view. We need a reusable habit management screen that acts as a
global storage for any given month and can be accessed independently. This also gives us the
ability, later, to analyse one habit over any number of months.

## Requirements
R1–R6 are the original requirements. R7–R13 were added in the design review, to fill gaps the
original ones leave open. R14–R19 define archiving
and history.

| Screen             | Its one job                                    | Reached from                         |
|--------------------|------------------------------------------------|--------------------------------------|
| **Habits**         | Manage the library: create, rename, archive    | The Habits tab, on every screen      |
| **Month**          | Tick today, see the month                      | The Month tab                        |
| **<Month> habits** | Choose which library habits this month tracks  | Month's top bar (current month only) |

### Habits screen (management)
- R1: The starter screen becomes the permanent habit management screen, named **Habits**. The
  one-time setup view (002 R13) is removed.
- R5: It lists every habit in the library, in creation order. Rows never move. It belongs to no
  month, so it has no switches. Each subtitle says when the habit was last used: "Tracked in
  <current month>", "N checkmarks kept in <current month>" (removed from it, with checkmarks), "Last
  tracked in <month>" (with the year if it isn't this year), or "Never tracked". A month counts as tracked if it shows the habit's column (R19).
- R3: Habits are created only here, with the New habit button. The New habit sheet has only a name
  field. The name rules are those of 002 R6, and **a name can exist only once, archived habits
  included**. While the typed name matches an existing habit (trimmed, ignoring case), Create is
  disabled and the sheet says why: for a library habit, "<name> is already in your library"; for an
  archived one, the restore section (R17). If both match, the library habit counts.
- R6: Adding, renaming and archiving are done only here. Rename and Archive are in each row's ⋯
  menu. Renaming works as 002 R10, and a name used by an archived habit is refused too. A habit can always keep its own name or
  change its case, even if older data has another habit with that name. "Archive"
  replaces "Delete" everywhere in the app.

### Getting there
- R2: A bottom bar with two tabs, **Month** and **Habits**, is on every screen, so Habits is one
  tap away from anywhere, past months included. Switching tabs keeps the month you were viewing; opening <Month> habits
  goes to the current month, so Back shows the month that was just set up.
  System Back goes from Habits to Month, and from <Month> habits to Month.
- R7: The app opens on Habits while the library is empty, and on Month otherwise.

### <Month> habits screen (linking)
- R4: After a habit is created it appears here, in the **Library** section. It isn't linked to the
  month until the user adds it.
- R8: The screen has two sections: **In <month>**, the linked habits in column order, and
  **Library**, every other library habit in creation order. "+" links a habit and it becomes the
  last one in the first section. "−" unlinks it and it goes back to its place in Library. Both
  sections come from the saved data only, so rotation or a restart never changes the order. For a moment after a tap (about a third of a
  second) "+" and "−" ignore another one, because the rows have just moved.
- R9: Unlinking keeps the checkmarks (002 R5) and shows Undo, which puts the habit back in its
  column. Undo is for the last change only: adding a habit dismisses it. In "In <month>" the subtitle is "N of D days"; in Library it is "N checkmarks kept",
  "Last tracked in <month>" or "Never tracked" (as 002 R15).
- R10: Nothing can be created, renamed or archived here. "Create a new habit in Habits" opens the
  Habits tab.

### Closing the gap between creating and tracking
- R11: After creating a habit, a snackbar says it is in the library and offers "Add to <month>",
  which links it to the current month. If it is ignored, the habit stays in the library only.
- R12: While the library has habits and the current month has none, Habits shows a card, "<Month>
  is still empty", with a button that opens <Month> habits. The card replaces the R11 snackbar.
- R13: A current month with no linked habits shows an empty state with one button: "Create your
  first habit" (opens Habits) if the library is empty, otherwise "Choose habits for <month>"
  (opens <Month> habits).

### Archiving
**Archiving takes a habit you no longer use out of focus. It never changes history.**

A habit is *in use* when it is in the "In <month>" section of the current month. Only that decides
whether it can be archived; past months and checkmarks don't matter.

| # | Scenario | Archive? | Result |
|---|----------|----------|--------|
| S1 | In the current month, with or without checkmarks | **No** | Archive is disabled and says why (R14) |
| S2 | In the current month and in past months | **No** | As S1. Past use doesn't change it |
| S3 | Not in the current month, tracked in one or more past months | **Yes** | Those months still show its column and checkmarks |
| S4 | Never tracked | **Yes** | There is no history to keep |
| S5 | Removed from the current month with "−" | **Yes** | Its checkmarks are kept, this month's included. This month hides its column while it is current, and shows it once it has ended, if it has checkmarks (R19) |
| S6 | Tracked last month and carried over to the new month | **No** | It is in use (S1) until it is removed from the new month. Last month keeps its column |
| S7 | Already archived | n/a | It can only be restored, with all its history |

- R14: **When a habit can be archived.** Only a habit that isn't in the current month can be
  archived. For a habit in use, Archive in the ⋯ menu is disabled, with "Remove it from <month>
  first" under it. The app's rules enforce this, not only the UI. Archiving isn't confirmed: a
  snackbar offers Undo.
- R15: **Archived section.** An archived habit leaves the library, so it can't be added to a month,
  ticked or renamed. Habits ends with an "Archived (N)" section, hidden when N is 0 and collapsed
  every time the screen is opened. Each row has Restore.
- R16: **History stays.** Archiving changes nothing in any month: every past month that tracked the
  habit shows the same column and checkmarks as before, and no checkmark is removed.
- R17: **Restoring always brings the history back.** It is the same habit, in its creation-order
  place in the library, with all its checkmarks. It isn't added to the current month; the snackbar
  offers "Add to <month>" (as R11). Typing an archived habit's name in the New habit sheet shows
  "You archived a habit called <name>. Restore it with its history." with a Restore button, while
  Create is disabled (R3). There is no way to start again with the same name and an empty history.
- R18: **Storage and app code treat archived as a state, not a removal.** Archiving and restoring
  change only that state: never a checkmark, a month's habits or the habit's id. The full history of
  any habit, archived or not, can be read by its id over any range of months, so it can be brought
  back or analysed at any time. The code says "archive" and "restore", not "delete".
- R19: **A past month never hides history.** A past month shows the habits it had when it ended,
  then, after them in creation order, any other habit with at least one checkmark in it, archived or
  not. These are habits removed with "−" during that month. They look like the other columns. While
  a month is current, a removed habit stays hidden, so "−" still does what it says.

## Acceptance criteria
Tests are in `app/src/test/java/com/example/habittracker/`: `domain/HabitRulesTest`,
`ui/HabitsViewModelTest`, `ui/MonthHabitsViewModelTest` and `ui/MonthViewModelTest`. Each test's name
starts with the criteria it covers, for example `003 AC9 - …`. AC13, AC14, AC15 and AC21 are manual checks.

- AC1 (R1, R7): Given an empty library, when the app starts, then Habits opens. Given one habit in
  the library, when the app starts, then Month opens.
- AC2 (R5): Given Water (linked in December), Meditate (last linked in October) and Stretch (never
  linked), then Habits lists them in creation order as "Tracked in December", "Last tracked in
  October" and "Never tracked".
- AC3 (R3, R4): Given Water is linked in December, when "Yoga" is created, then the library holds
  Yoga, December's columns are unchanged, and Yoga is in the Library section of December habits.
- AC4 (R11): Given Yoga was just created, when "Add to December" is tapped, then Yoga is December's
  last column.
- AC5 (R8): Given Water and Read are linked and Walk isn't, when "+" is tapped on Walk, then the
  first section is Water, Read, Walk and the Library section no longer has Walk.
- AC6 (R8, R9): Given Water, Read and Walk are linked and Read has 10 checkmarks, when "−" is
  tapped on Read, then Read is in Library as "10 checkmarks kept". When Undo is tapped, the order is
  Water, Read, Walk again, with the same 10 checkmarks.
- AC7 (R8): The sections and their order are the same after the data is saved and loaded again.
- AC8 (R12, R13): Given two library habits and none linked in December, then Habits shows the card
  and Month shows "Choose habits for December". When one is linked, both are gone.
- AC9 (R14; S1, S2): Given Walk is in December, with or without checkmarks and whether or not
  November had it, when archiving it is attempted, then the rules reject it and nothing changes.
- AC10 (R14, R16; S3): Given Walk was tracked in September and November and isn't in December, when
  it is archived, then it leaves the library, and September and November show the same columns and
  checkmarks as before. When Undo is tapped, it is back in its old place in the library.
- AC11 (R14; S4): Given Stretch was never tracked, when it is archived and restored, then it is back
  in the library in its old place.
- AC12 (R14, R17; S5): Given Read has 10 December checkmarks and is removed from December, when it
  is archived, restored and added to December again, then the same 10 checkmarks show.
- AC16 (R14, R16; S6): Given Walk was in December and January has started with it carried over, then
  it can't be archived. When it is removed from January and archived, then December still shows it
  with its checkmarks, and February doesn't have it.
- AC17 (R15, R17): Given Walk is archived, then it can't be linked, ticked or renamed. When it is
  restored in a later month, then it has the same id and checkmarks, every past month looks the same
  as before, and the current month doesn't have it until it is added.
- AC18 (R3, R17): Given an archived "Yoga", when "yoga " is typed in the New habit sheet, then
  Create is disabled and Restore is offered; Restore brings back the same habit with its history,
  and no new habit is made. Creating it is also rejected by the rules.
- AC19 (R3, R6): Given a library "Read" and an archived "Yoga", then creating "read" is rejected
  (and Create is disabled), and so is renaming Read to "yoga".
- AC20 (R18): Given a habit with checkmarks in several months, when it is archived, saved, loaded,
  restored, saved and loaded, then its checkmarks and every month's habits are the same at every
  step, and its history can be read by its id while it is archived.
- AC21 (R14, R15): Manual check: the disabled Archive item and its reason, also with TalkBack;
  "Archived (N)" is collapsed each time Habits is opened, and hidden when nothing is archived.
- AC22 (R19; S5): Given Read was removed from December with 10 checkmarks and Stretch with none, then
  December shows neither while it is current. When January starts, then December shows Read with its
  10 checkmarks after its other columns, and doesn't show Stretch, and January has neither. This is
  the same when Read is archived before or after December ends, and when it is restored.
- AC23 (R19): Given every habit was removed from December and Read had checkmarks in it, when January
  starts, then December shows Read, not "No habits were tracked in this month".
- AC24 (R5, R19): Given Read was removed from December with checkmarks, when January starts, then
  its subtitle is "Last tracked in December".
- AC25 (R17): Given older data with a library "Read" and an archived "Read", when the archived one is
  restored, then it is refused until a free name is given, and then it is restored with that name. If
  several archived habits are called "Run", the New habit sheet offers the one tracked most recently.
- AC26 (R5): Given Read was removed from December with 10 checkmarks, then Habits shows "10 checkmarks
  kept in December", not "Never tracked".
- AC13 (R2): Manual check. Given November is being viewed, when Habits is opened and then the Month tab, then
  November is still shown.
- AC14 (R3, R6, R10): Manual check: there is no create, rename or archive action on Month or
  <Month> habits, and "Delete" appears nowhere.
- AC15 (R2, R8): Manual check on a device: the bottom bar and both sections in an Arabic-locale
  phone (mirrored), the dark theme, large font size, and TalkBack ("Add Read to December", "Remove
  Read from December").

The setup view's criteria (002 AC17, AC18) and the parts of 002 AC1, AC2, AC4 and AC13 about
"Track in <month>", "Track instead" and the single list no longer apply; their tests are replaced.
002 AC12 (deleting a linked habit) no longer applies, because a habit in use can't be archived (AC9).
The end of 002 AC15 (creating a new, empty "Read" after deleting it) no longer applies either (AC18).

## Edge cases
- Month rollover while <Month> habits is open: the title and sections move to the new month, with
  the inherited links. Undo for the old month is refused and its snackbar goes away (as 002).
- Month rollover after creating a habit: "Add to <month>" applies to the month that is current when
  it is tapped, so the snackbar's month name is read live.
- Month rollover while a ⋯ menu is open, or a habit added from elsewhere meanwhile: whether it can
  be archived is decided when Archive is tapped, for the month that is current then.
- Undo of an archive after a month rollover: the habit goes back to the library, as usual.
- Undo of "−" after the habit was archived: the undo is refused, because an archived habit can't be
  added to a month. Archiving dismisses that snackbar.
- The device clock moved back across a month boundary (002 review F6): a habit can be archived while
  a later month still has it. When the clock is right again, that month shows its column read-only.
  Restoring the habit makes it a normal column again.
- A checkmark ticked by mistake, on a habit that is then removed from the month: past months can't be
  edited, so once the month has ended it shows that habit for good (R19). Accepted: to avoid it, untick
  before removing.
- The last linked habit is removed: the section says "Nothing here yet", and R12 and R13 apply.
- Every library habit is archived: Habits shows the empty state plus "Archived (N)", and the app
  opens on Habits (R7).
- All habits are linked: the Library section says "Every habit is in <month>."
- Many habits: tapping "+" moves a row up out of the Library section. The rows below it must stay
  where they are on screen, so adding several in a row doesn't cause wrong taps.
- A past month: <Month> habits can't be opened from it; its top bar icon is hidden.
- Long (40-character) and Arabic names in both lists, and in snackbars next to their action.
- The system font at its largest size: rows and the bottom bar grow, and nothing is cut off.
- Data is still loading or failed to load: Habits and <Month> habits show the loading state, or the
  error with Retry (this also fixes 002 review F5). The start screen (R7) is decided after loading.
- App killed right after creating a habit: it is in the library, and only the snackbar is lost.
- Upgrading from 002: habits deleted there are already stored as archived, so they appear under
  "Archived" and can be restored. A habit deleted in 002 while it was in that month was removed from
  it, as in S5, so that month shows it again once it is past (R19).
- Upgrading from v1: a habit that is no longer in the latest month goes to the library. It is archived
  only if a habit tracked more recently has the same name. No change to the upgrade is needed.
- Same names in upgraded data: 002 and v1 allowed an archived habit to share a name with a library
  habit. Both are kept. Restoring the archived one opens the rename sheet first, and nothing changes
  until a free name is saved. If several archived habits share a name, the New habit sheet restores
  the one tracked most recently. New duplicates can't be made.

## Out of scope
- Analysing one habit over several months. This feature prepares for it: a row on Habits isn't
  tappable yet, and tapping it is reserved for that habit's own page, archived habits included (R18).
- Permanently deleting a habit and its checkmarks.
- Reordering, searching, grouping, icons, colours, schedules and reminders.
- Linking in past months, or setting up next month before it starts.

## Open questions
None blocking. Closed:

- Q1: Is Restore part of this feature? **Yes**, and always with its history. Starting again with the
  same name and a clean history isn't possible (R17).
- Q2 (R11): Is "Add to <month>" allowed on Habits? **Kept as designed**; no objection was raised.
- Q3 (R8): Are two sections with +/− fine? **Kept as designed**; no objection was raised.
- Q4 (R1): Is **Habits** the right name? **Yes.**
- Q5: Which release? **v1.1**, together with 002, so people don't learn the single Habits screen
  and then have it change in the next version.
- Q6 (S5): Should a past month show habits that were removed during it but have checkmarks in it?
  **Yes** (R19), so the month view never hides history.

## Decisions
- **Managing and choosing are separate screens.** This reverses 002's "library and month selection
  share one screen". One list served both well for a single month, but a library used across months,
  and later for analysis, shouldn't depend on the current one.
- **Bottom tabs instead of a top-bar icon.** This reverses 002's decision: Habits was occasional
  then, but R2 asks for it from every screen. A later analysis screen could be a third tab.
- **Two sections again, with +/− instead of switches.** In 002 the sections needed a snapshot to
  stop rows moving while toggling, and it broke on rotation (review F3, F4). Here moving is what
  the buttons are for, so no snapshot is needed and the order always comes from the data.
- **Creating doesn't link** (R4). The cost is an extra step, most of all on first launch; R11, R12
  and R13 exist to make that step obvious.
- **Archived means out of focus, not gone** (R14–R18). This completes 002's "Delete archives", which
  kept the data but had no way back.
- **A habit in use can't be archived** (R14). Archiving therefore never changes the current month,
  and the user decides separately to stop tracking and to put the habit away.
- **Archive is shown disabled with its reason, not hidden**, so it is clear that it exists and what
  to do first.
- **One name, one habit, archived or not** (R3, R17). This replaces 002 R6, where an archived name
  could be reused. Otherwise one habit's history could be split over two habits.
- **Removed habits come back in past months by their checkmarks** (R19), worked out when the month is
  shown, with nothing extra stored. The original column position isn't known, so they come last.
- **No change to the data format.** `"archived": true` on the habit is all that is needed. An earlier
  draft recorded which habits were archived during each month (`"archivedLinks"`); that isn't needed
  now that a habit must leave the current month first.

## Review
Checked on a separate emulator (Android 17, 1080 × 2400), 2026-12-15:

- First launch, creating, adding, removing with Undo, archiving with Undo, restoring (also from the New
  habit sheet and with a new name), past months with an archived habit, and AC13 and AC14.
- AC15 and AC21 in Arabic (mirrored), the dark theme and 1.8× text. The labels TalkBack reads are there,
  but it has **not** been tried with TalkBack itself. Also not tried: that "Archived (N)" is collapsed
  again after leaving an open one and coming back.
- Upgrading a v1 data file, which keeps `habits.v1.json`.

Changed after that check, to match the design canvas. The principal engineer's review then tried this
version on an emulator, the date column in Arabic and at the largest font included:

- Adding a habit on <Month> habits dismisses the Undo snackbar of an earlier removal (R9). Before, it
  could still say "Read is out of December" after Read was added back, and its Undo did nothing.
- The tab icons, the line above the tabs and the bold label of the selected tab; the outline of the
  cards on Habits; the dashed outline of an empty section; the snackbar's shape.
- Month grid: dates line up under "Day", and the date column grows with the text. It was a fixed 76 dp
  from before 003, and cut off the day number at large font sizes.

Reviews: [before the build](reviews/003-review-claude.md) (N1–N7) and
[of the build](reviews/003-review-claude-principal.md) (P1–P9). P1 is fixed: at the largest font, Month's
title no longer pushes the "Choose habits for <month>" button off the screen. That fix came after the
emulator check. P2–P9 are open; P2 needs a decision from the TL and the designer before release.
