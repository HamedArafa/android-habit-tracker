# 001 — Monthly habit tracker

Status: done (b692481)
Release: v1.0
Changes: —

## Problem
Tracking daily habits in Notion means duplicating the month's table every month, renaming the
dates, unchecking every box and adding or removing habit columns by hand. The app should do that
setup automatically and make ticking today's habits a single tap.

## Requirements

### Habits per month
- R1: Each month has its own list of habits. A month without its own list uses the list of the
  most recent earlier month, with every checkbox empty.
- R2: A month whose habits were all removed stays empty; it does not fall back to an earlier month.
- R3: Months before the first month with habits have no habits.

### Checking habits
- R4: Only today's checkboxes can be checked or unchecked. Past and future days are read-only.
  This is enforced by the app's rules, not only by the UI.
- R5: A habit can only be checked in a month whose list contains it.

### Managing habits
- R6: Habits can be added, renamed and removed for the current month only. Past months are history.
- R7: Names are trimmed, must be 1–40 characters, and must be unique within the month,
  ignoring case. A rejected name shows the reason and keeps the dialog open.
- R8: Renaming keeps the habit's checkmarks and does not change how past months look.
- R9: Removing a habit (after confirmation) deletes its checkmarks for the current month only.
  Earlier months are unchanged. Re-adding the same name creates a new, empty habit.

### Month view
- R10: The screen shows every day of the selected month, with the date in the first column and
  one checkbox column per habit. Today's row is highlighted; future dates are dimmed.
- R11: The current month opens scrolled to today. Past months open at the top.
- R12: You can go back to any earlier month, but never forward past the current month.
- R13: If the app stays open across midnight, today's row moves to the new day by itself.
  Across a month boundary, the view moves to the new month, unless you were looking at a past month.
- R14: If the device clock moves backwards, the view never shows a month that hasn't started.
- R15: With more habits than fit on screen, the header and all rows scroll sideways together;
  the date column stays fixed.
- R16: Arabic and other right-to-left text and layouts are supported.

### Saving data
- R17: All data is saved on the device and survives app restarts.
- R18: A crash or power loss during a save never leaves a half-written file.
- R19: A saved file that can't be read (damaged, or from a newer app version) is set aside, not
  deleted or overwritten, and the app starts empty.
- R20: No change is accepted until saved data has loaded, so an early tap can't overwrite history.
  If loading fails, the app shows an error with Retry and never writes.
- R21: If a save fails, a banner says so. The next change saves everything again.
- R22: Every accepted change is saved, including one made the instant loading finishes.

## Acceptance criteria
Tests live in `app/src/test/java/com/example/habittracker/`.

- AC1 (R1): Given November has habits and December has none, when December is shown, then it has
  November's habits and no checkmarks. — `HabitRulesTest`: *month without a plan inherits…*,
  *new month starts with unchecked boxes*; `HabitViewModelTest`: *month rollover follows the new month…*
- AC2 (R1): Inheritance uses the nearest earlier month and works across a year boundary.
  — `HabitRulesTest`: *inheritance picks the nearest…*, *inherits across a year boundary*
- AC3 (R2): Given the last habit is removed this month, then this month has no habits.
  — `HabitRulesTest`: *removing the last habit leaves an explicitly empty month…*
- AC4 (R4): Given today is the 7th, when the 6th, the 8th or a day last month is toggled, then
  nothing changes. — `HabitRulesTest`: *past and future days are rejected*;
  `HabitViewModelTest`: *toggling a past or future day is ignored*
- AC5 (R4, R13): Given the app is open at 23:00, when midnight passes, then only the new day is
  editable and a late tap on yesterday is rejected. — `HabitViewModelTest`: *midnight rollover…*
- AC6 (R7): Blank, over-40-character and duplicate (any case, after trimming) names are rejected
  with the matching reason. — `HabitRulesTest`: *blank names…*, *too long names…*, *duplicate names…*
- AC7 (R8): Renaming keeps checkmarks and leaves past months' names unchanged.
  — `HabitRulesTest`: *rename keeps the id…*, *renaming does not rewrite a past month*
- AC8 (R9): Removing deletes this month's checkmarks only. — `HabitRulesTest`: *removing deletes
  this months ticks but keeps earlier months*
- AC9 (R10): A month shows all its days (31 for December, 29 for February 2028), with exactly one
  editable day in the current month. — `HabitViewModelTest`: *shows every day…*, *leap february…*
- AC10 (R12, R13, R14): Navigation stops at the current month; a past month stays selected across a
  month rollover; a backwards clock clamps the view. — `HabitViewModelTest`: *navigation…*,
  *viewing a past month stays put…*, *if the clock moves backwards…*
- AC11 (R17, R18): Data saved by one store instance is loaded by the next; saving leaves no temp
  file. — `FileHabitStoreTest`
- AC12 (R19): A damaged file or a newer-version file is moved to `habits.json.corrupt-*` with its
  content intact. — `FileHabitStoreTest`; `HabitJsonCodecTest`: *malformed input…*, *newer versions…*
- AC13 (R20): Changes before loading finishes are rejected and nothing is written; a load failure
  disables writes until Retry succeeds. — `HabitRepositoryTest`
- AC14 (R21): A failed save sets the banner flag; the next successful save clears it.
  — `HabitRepositoryTest`: *save failure is flagged…*
- AC15 (R22): A change made the instant loading finishes is saved.
  — `HabitRepositoryTest`: *a mutation made the instant loading finishes is still persisted*
- AC16 (R10, R11, R15, R16): Manual check on a device: today highlighted and scrolled into view,
  sideways scrolling with many habits, Arabic habit names in an Arabic-locale phone.
  **Not yet verified on a device.**

## Edge cases
- Midnight and month/year rollover while the app is open (R13).
- Device clock or timezone changed by the user (R13, R14): the clock is re-read every 30 seconds.
- A month where every habit was removed (R2).
- A habit renamed in one month and still showing its old name in earlier months (R8).
- App killed during a save (R18); file damaged or written by a newer version (R19).
- A tap during app start-up, before data has loaded (R20).

## Out of scope
- Reordering habits (columns follow the order habits were added).
- Changing past days, including yesterday.
- Setting up next month's habits before it starts.
- Export, import or cloud sync (only Android's automatic app backup).
- Statistics, streaks and reminders.

## Decisions
- **One JSON file, not a database (Room).** The data is small and is read and written whole;
  a file is simpler, needs no extra build plugins and is easy to inspect.
  Format: `filesDir/habits.json`, `"version": 1`.
- **Each month stores its own copy of its habit list.** Renaming in December can't change
  November, and history always shows what was actually tracked.
- **A habit keeps the same id across months**, so a habit continued into a new month is the same
  habit; checkmarks are stored per date, so months never mix.
- **Business rules are plain Kotlin functions** (`domain/HabitRules.kt`) with the date passed in,
  so every rule is tested without Android, a clock or files.
- **Saving runs in an application-wide scope**, not the screen's, so leaving the screen never
  cancels a save.
