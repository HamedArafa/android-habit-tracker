# 002 — Split views: Month and Habits

Status: in progress (branch `feat/002-split-views`; see Review)
Release: v1.1
Changes: 001 R6 (habits are now managed in a library), 001 R7 (names unique across the library),
001 R8 (renaming now changes past months too), 001 R9 (unlinking keeps checkmarks; deleting replaces removing)

Design: [002 Split views design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj)

## Problem
The app has a single screen, and its habits only exist inside a month. A fresh install opens to an
empty grid and a dialog, so it isn't clear how to start. Bringing back a habit you tracked before
means typing it again, and it comes back as a new, empty habit. People need one place that holds
all their habits, where they choose which ones they track this month.

## Requirements

### Habit library
- R1: Habits are global. They live in a library that has its own screen, **Habits**, reached from
  the Month screen's top bar.
- R2: Creating a habit adds it to the library so it can be reused in any month.
- R3: Habits can be created and deleted in the library. **Deleting archives the habit; no data is
  ever removed.** An archived habit leaves the library and, if it is linked, the current month. All
  its checkmarks are kept, this month's included, and past months still show it with them. It can't
  be linked or ticked again, and its name doesn't block a new habit (a new habit with that name
  starts empty). The app can't show or restore archived habits, so deleting asks for confirmation;
  the dialog says it leaves the library (and <month>, if linked), that its checkmarks are kept and
  that past months still show it, and suggests switching it off instead.
- R6: Names are trimmed, must be 1–40 characters, and must be unique across the library, ignoring
  case (archived habits don't count). A rejected name shows the reason inline and keeps the sheet
  open. In the New habit sheet, if the name matches a library habit that is **not** linked this
  month, the sheet offers "Track <name> in <month> instead"; if it **is** linked, the sheet says
  it is already tracked. The rename sheet only shows the reason.
- R10: Names are global: renaming a habit changes its name in every month, past months included.
  The rename sheet says so before saving.

### Linking habits to the current month
- R4: Any number of library habits can be linked to the current month. Only library habits can be
  linked.
- R5: Any number of habits can be unlinked from the current month. If an unlinked habit is linked
  again in the same month, its checkmarks come back.
- R7: When a habit is linked to the current month, the days before today show as unchecked
  (read-only as always, 001 R4).
- R9: A new month automatically carries over the habits linked to the previous month, with empty
  checkboxes (as 001 R1).
- R11: Linking and unlinking apply to the current month only. Past months are read-only (001 R6).
- R12: A new habit is linked to the current month by default. The New habit sheet has a
  "Track in <month>" switch that is on by default.

### Experience (R8: smart, easy to use, user-friendly, elegant)
- R8: The design canvas linked above is the visual reference. R13–R18 are the requirements taken
  from it and are what gets tested; anything else on the canvas is guidance, not a requirement
  (see Decisions, "Not built from the canvas notes").
- R13: **Setup view (first launch).** Whenever the current month has no linked habits (a fresh
  install, or a month where every habit was unlinked), the Month screen shows a setup view instead
  of the grid, with "Create your own". **The app ships no pre-installed or suggested habits**: a
  fresh install starts with an empty library and an empty list. Each habit added from the setup
  view (created, or tracked through "Track <name> instead") appears in its list as a chip, in the
  order added; tapping a chip switches it off or on for this month (soft, as R5), and a chip
  switched off stays in the list. No separate tutorial. The view stays until "Start tracking",
  which needs at least one linked habit.
- R14: **Today card.** On the current month, a card above the grid shows today's linked habits as
  large tap targets with an "N of M done" count. The grid below shows the whole month.
- R15: **One list, one switch.** The Habits screen lists every library habit once, in a single
  list under an "N habits in <month>" header. Each habit has an "In <month>" switch: on links it,
  off unlinks it. Each row's subtitle says its state, checked in this order:
  - linked: "N of D days", N = its checkmarks this month up to today, D = today's day of the month
    (not the days since it was linked, see Decisions);
  - not linked, with checkmarks this month: "Off · N checkmarks kept";
  - linked in an earlier month: "Last tracked in <month>" (with the year if it isn't this year);
  - otherwise: "Never tracked".
- R16: **Rows never move; the list is in creation order.** Nothing is sorted. Toggling changes
  only that row's switch and subtitle and the header count. A habit created on the Habits screen
  is added at the end, with its switch matching "Track in <month>"; "Track <name> instead" turns
  that habit's switch on where it already is. No row moves on toggle, rotation, the app being
  restored, or reopening the screen.
- R17: **Safe actions are undoable, not confirmed.** Unlinking shows a snackbar with Undo instead
  of a dialog. Only Delete asks for confirmation, and it lives in a row's ⋯ menu, never as an
  inline icon.
- R18: Arabic and other right-to-left text and layouts are supported on both screens (as 001 R16).

### Upgrading
- R19: Upgrading keeps the original v1 file as `habits.v1.json`, next to `habits.json`, byte for
  byte, before anything is saved in the new format, so the upgrade can be undone. The copy is made
  once and never overwritten. If it can't be made, the app doesn't upgrade or save: it shows the
  load error with Retry (as 001 R20) and the v1 file stays untouched.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`; test names are given when written.

- AC1 (R2, R4): Given an empty library, when "Read" is created with "Track in December" on, then
  the library holds "Read" and December shows a Read column. — `HabitRulesTest`: *002 AC1…*; `MonthViewModelTest`, `HabitsViewModelTest`: *002 AC1 AC2…*
- AC2 (R12): Given the switch is turned off in the New habit sheet, when "Read" is saved, then it
  is in the library and not linked to December. — `HabitRulesTest`: *002 AC2…*; `MonthViewModelTest`, `HabitsViewModelTest`: *002 AC1 AC2…*
- AC3 (R6): Blank, over-40-character and duplicate names (any case, after trimming, across the
  whole library) are rejected with the matching reason. — `HabitRulesTest`: *002 AC3…* (three tests)
- AC4 (R6): Given "Meditate" is in the library and not linked, when the user types "meditate " and
  takes the offered action, then the existing Meditate is linked and no new habit is created. — `HabitRulesTest`: *002 AC4…*; `MonthViewModelTest`: *002 AC4…*
- AC5 (R5): Given Read has 10 checkmarks in December, when it is unlinked and linked again in
  December, then the same 10 checkmarks show. — `HabitRulesTest`: *002 AC5…*; `HabitsViewModelTest`: *002 AC5 AC6…*
- AC6 (R5, R17): Given Read is unlinked, when Undo is tapped, then Read is linked again with its
  checkmarks. — `HabitsViewModelTest`: *002 AC5 AC6…* (also checks Undo puts the column back in place)
- AC7 (R7): Given today is the 13th, when Walk is linked, then the 1st–12th show unchecked and
  read-only, and only the 13th can be ticked. — `HabitRulesTest`: *002 AC7…*
- AC8 (R9): Given December has Water and Read linked, when January starts, then January has Water
  and Read with no checkmarks, and December is unchanged. — `HabitRulesTest`: *002 AC8…*; `MonthViewModelTest`: *month rollover follows the new month…*
- AC9 (R9): Given every habit was unlinked in December, when January starts, then January has no
  habits (as 001 R2). — `HabitRulesTest`: *002 AC9…*
- AC10 (R10): Given Read was tracked in November, when it is renamed "Read 20 pages" in December,
  then November also shows "Read 20 pages" and its checkmarks are kept. — `HabitRulesTest`: *002 AC10…*; `HabitsViewModelTest`: *002 AC10…*
- AC11 (R11): Linking or unlinking a habit in a past month is rejected by the rules, not only
  hidden in the UI. — `HabitRulesTest`: *002 AC11…*; `HabitsViewModelTest`: *undo after a month rollover…*
- AC12 (R3): Given Quran is linked in December and was tracked in November, when it is deleted,
  then it is archived: it leaves the library and December (and doesn't come back in January), no
  checkmark is removed in any month, it can't be linked or ticked, November still shows it, and the
  data round-trips through the file format. — `HabitRulesTest`: *002 AC12…*; `HabitsViewModelTest`:
  *002 AC12…*
- AC15 (R3): Given Read is switched off in December with 10 checkmarks kept, when it is deleted,
  then the same holds and its 10 December checkmarks are still stored. Creating a new "Read"
  afterwards makes a new, empty habit. — `HabitRulesTest`: *002 AC15…*, *an archived name doesn't
  block a new habit…*. The dialog text is a manual check.
- AC13 (R15, R16): Given the library Water, Read, Walk, Meditate, Stretch (created in that order),
  when switches are toggled on and off and the screen is reopened, the rows stay in that order. A
  habit created on the screen is last, switched on if "Track in <month>" was on, off otherwise.
  "Track Meditate in December instead" switches Meditate on in its own row, and no new habit is
  created. — `HabitsViewModelTest`: *002 AC13 R16…*, *002 AC13 - a habit created…*, *002 AC13 -
  track instead…*. Rotation and restore keep the order because it comes from the data only.
- AC16 (R19): Given a v1 `habits.json`, when the app loads it, then `habits.v1.json` holds the
  same bytes; after the first save `habits.json` is v2 and the backup is still the v1 bytes. Later
  loads and saves don't change the backup, a v2 file makes no backup, an existing backup is never
  overwritten, and a failed copy fails the load with the v1 file unchanged. — `FileHabitStoreTest`:
  *002 AC16…* (two tests) and the four tests after them.
- AC17 (R13): Given a fresh install, when the app opens, then the library is empty and the setup
  view lists no habits. — `MonthViewModelTest`: *002 AC17…*
- AC18 (R13): Given the setup view, when "Read" is created with "Track in December" on and "Walk"
  with it off, then the list shows Read (on) then Walk (off); tapping Read switches it off and it
  stays listed, tapping it again switches the same habit back on. A habit tracked through "Track
  Meditate instead" is listed too, but other library habits aren't. — `MonthViewModelTest`:
  *002 AC18…* (two tests)
- AC14 (R13, R14, R15, R18): Manual check on a device: first launch with no habits, the Today
  card, the Habits screen in an Arabic-locale phone. Checked on an emulator (English, light theme,
  v1 data migrated): the Today card, the grid, the Habits screen, unlink + Undo, the New habit
  sheet's inline duplicate message. **Not yet verified: first launch with an empty library, the
  Arabic locale, the dark theme.**

## Edge cases
- Setup view, a habit added then switched off: it stays in the list while the app runs. If the
  system kills the app, it is no longer listed after restart (it is still in the library, and
  "Choose from your habits" reaches it).
- Midnight while the Habits screen is open: row subtitles ("12 of 13 days") and the Today card
  move to the new day.
- Month rollover while the Habits screen is open: the header and switches move to the new month
  ("In January"), and the inherited links show switched on.
- Month rollover while the New habit sheet is open: "Track in <month>" applies to the new month.
- Unlink, then the month ends, then link the same habit in the new month: the new month starts
  empty. Checkmarks are per date, so December's stay in December.
- Undo tapped after a month rollover: it re-links the habit in the month it was unlinked from
  only if that month is still the current month; otherwise the snackbar is dismissed.
- Renaming to a name that differs only in case from its own name (e.g. "read" → "Read") is allowed.
- A long library (dozens of habits): the Habits screen scrolls, and the New habit button never
  covers the last row's switch.
- Long names (40 characters) and Arabic names in the Today card, the grid header and list rows.
- Migration: v1 data stores a habit list per month. Each distinct habit id becomes one library
  habit, named after its most recent month. Each month's list becomes that month's links.
  Because names are global (R10), **past months show a habit's latest name after the upgrade**
  (a habit renamed in v1.0 loses its old name in earlier months).
- Migration is reversible by hand: the first save replaces `habits.json` with v2, but the v1 file
  stays as `habits.v1.json` (R19). A v1.0 app would still set a v2 file aside as "newer" and start
  empty; going back means renaming `habits.v1.json` to `habits.json` (changes made since are lost).
- App killed while making the backup: only a temp file can be left, the v1 file is untouched, and
  the next launch makes the backup again.
- Deleting a habit that is switched off but has checkmarks this month: they are kept (R3, AC15).
- Creating or renaming a habit to the name of an archived habit is allowed (R6). A past month that
  tracked both then shows two columns with the same name.
- The app restored straight onto the Habits screen while data is still loading: the list shows
  once loaded, in creation order (R16).
- App killed mid-save, damaged file, newer-version file: as 001 R18–R19.
- Device clock moved backwards: the Habits screen never edits a month that hasn't started (001 R14).

## Out of scope
- Reordering habits, in the library or in a month.
- Linking or unlinking in past months, and setting up next month before it starts.
- Viewing or restoring archived habits.
- Per-habit icons, colours, schedules (e.g. "weekdays only") or targets.
- Statistics, streaks and reminders beyond the "N of M done" count and row subtitles.
- Export, import or cloud sync.

## Open questions
The two questions from before building were answered (see Decisions). Raised by the review:

- Q1 (R16): Where does a habit created during a visit appear, or one tracked through "Track
  <name> instead"? **Closed:** there are no sections any more; a new habit is last, and "Track
  instead" switches the existing row on in place (R16).
- Q2 (migration): Keep a one-time copy of the v1 file before the first v2 save? **Closed: yes**,
  as R19.

## Review (TL, 2026-12-13)
Requirements traced against the code on `feat/002-split-views` (uncommitted working tree). 90 unit
tests pass on three clean runs; the debug APK builds.

| #  | Finding                                                                                     | Severity | Status |
|----|---------------------------------------------------------------------------------------------|----------|--------|
| F1 | Delete on a switched-off habit deletes its kept checkmarks this month, but the dialog only says "It's removed from your library." Breaks R3 ("says what will be lost"); untested (AC15). | Must fix | Fixed: delete archives, nothing is removed (R3, AC12, AC15) |
| F2 | Migration is one-way with no copy of the v1 file (Q2).                                       | Should fix before release | Fixed: `habits.v1.json` backup (R19, AC16) |
| F3 | A habit created during a visit is listed under "Library" while switched on (Q1). The test checks the switch, not the section. | Should fix | Fixed: one list in creation order (R15, R16, AC13) |
| F4 | The section snapshot is retaken on rotation, so rows re-sort, and it is empty when the app is restored onto the Habits screen while loading, so rows jump for that visit (R16 as now worded). | Minor | Fixed: no snapshot; order comes from the data (R16) |
| F5 | The Habits screen's load-error state has no Retry button (the Month screen has one).          | Minor | Deferred (TL) |
| F6 | If the device clock moved back across a month boundary, a deleted (now archived) habit stays in the later month's links. After the clock is fixed, that month shows its column, which the Habits screen can't switch off (and which can't be ticked, since archived habits can't be). | Minor (rare) | Deferred (TL) |

## Decisions
- **New months inherit the previous month's links** (R9). This keeps the original goal of no
  manual setup each month.
- **Names are global** (R10). One habit, one name, everywhere. This replaces 001's "each month
  stores its own copy of its habit list" for names; a month still stores which habits are linked.
- **Library and month selection share one screen.** A switch per habit, not a separate picker,
  so linking several habits is several taps on one screen.
- **The Habits screen is one list in creation order** (review F3, F4). The canvas's two sections
  ("Tracking this month", "Library") were dropped: keeping rows still while toggling needed a
  per-visit snapshot, which broke on rotation and restore and misplaced new habits. Creation order
  never changes, so rows never move. A month's column order is separate and unchanged.
- **Unlinking is soft.** Checkmarks are stored per date and habit id and are never deleted on
  unlink, so re-linking brings them back (R5). Deleting doesn't remove them either ("Delete archives").
- **Create links by default** (R12). People usually create a habit to start it now.
- **Month stays the home screen.** It is used daily; Habits is visited occasionally, so it gets a
  top-bar icon rather than a bottom navigation bar.
- **Data format moves to `"version": 2`**: a habit library plus per-month lists of linked habit
  ids. v1 files are migrated on load (see Edge cases).
- **Delete archives.** A deleted habit stays in the data with `"archived": true`: it leaves the
  library and the current month, and all its checkmarks stay, this month's included. Past months
  still show its name and checkmarks. Its name can be used again by a new, empty habit. Archived
  habits can't be viewed or restored yet, which is why Delete is still confirmed. (Replaces the
  earlier "option A", which also removed this month's checkmarks; review F1.)
- **No pre-installed habits** (changed after the review). The canvas's seven starter chips
  (Drink water, Read, …) were removed: the app starts from a clean slate, and the setup view lists
  only the habits the user adds there. This replaces the earlier decision to ship the canvas's
  starters in English.
- **First launch stays up until "Start tracking"**, so the user can add several habits. When the
  library already holds habits not linked this month, it also offers "Choose from your habits".
- **Undo restores the column position.** Unlinking remembers the habit's column; Undo puts it back
  there. Switching a habit on in any other way makes it the last column.
- **Row subtitle for a tracked habit is "N of D days"**, D being the days so far this month. The
  canvas's "Added Dec 10 · 2 days" would need the date each link was made, which isn't stored.
- **Migration of same-name habits.** v1 gave a re-added name a new id, so two ids can share a name.
  The one tracked most recently stays in the library; the others become archived habits (history only).
- **Not built from the canvas notes:** long-press on a grid column header to unlink (not a
  requirement; unlinking is on the Habits screen), and the Inter font (the system font is used).
- **Theme** uses the canvas palette instead of the phone's wallpaper colours, with a matching dark
  palette (the canvas is light only).
