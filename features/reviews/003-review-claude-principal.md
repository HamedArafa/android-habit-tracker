# Review: 003 — Habits management screen (spec, designs and code)

Reviewer: Claude (principal engineer)
Date: 2026-12-15
Feature: [003 — Habits management screen](../003-habits-management.md)
Reviewed version: commit `8033c58` plus the uncommitted changes on top of it (spec file blob `d909a0f`)
Designs: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "003 · Habits management", all eight screens
Earlier review: [003-review-claude.md](003-review-claude.md) (senior engineer, N1–N7, before the build)

**Verdict:** approve once P1 is fixed and P2 is settled. The spec is clear, the rules are correct, and
the app matches the designs closely. Both problems are in the UI, which has no automated tests.

When you work on a finding, update its Status here: `Open`, `Fixed (commit)`, `Accepted (why)` or
`Deferred (to where)`. Line numbers are those of the reviewed version.

| #   | Finding                                                            | About     | Priority                    | Status |
|-----|--------------------------------------------------------------------|-----------|-----------------------------|--------|
| P1  | The button to choose a month's habits can disappear                | Code      | Before release              | Fixed (05aefec) |
| P2  | Rows jump on the first "+" in an empty month                       | Code/spec | Before release              | Deferred (v1.2) |
| P3  | Habits gets slower as history grows                                | Code      | Before the analysis feature | Deferred (v1.2) |
| P4  | Habits snackbars ignore "time to take action"                      | Code      | Small                       | Deferred (v1.2) |
| P5  | Month names stay in the old language until a restart               | Code      | Small, older than 003       | Deferred (v1.2) |
| P6  | No UI tests; three behaviours have no acceptance criterion         | Tests/spec| With P1 and P2              | Deferred (v1.2) |
| P7  | Month's empty screen is untested when every habit is archived      | Tests     | Small                       | Deferred (v1.2) |
| P8  | File name, app version and release checks                          | Process   | Before merge / release      | Fixed (v1.1 release commit) |
| P9  | Three states aren't drawn, and the snackbar position differs       | Designs   | Small                       | Deferred (v1.2) |

## P1: The button to choose a month's habits can disappear
**What happens:** on a 360dp-wide phone at the largest font (200%), "December 2026" takes all the space
in Month's header and the "Choose habits for December" button isn't drawn. At 180% it is already
squeezed against the edge.

**Why it matters:** once the month has habits, that button is the only way to open <Month> habits.
Without it nobody can remove a habit, so they can't archive one either (R14). It also breaks the edge
case "the system font at its largest size: nothing is cut off".

**Where:** [MonthScreen.kt:177](../../app/src/main/java/com/example/habittracker/ui/MonthScreen.kt). The
title has no weight, so the row measures it before the two buttons after it. The layout is older than
003, but before 003 the button wasn't the only way in.

**Proposal:** give the buttons their space first and the title what is left.

**Reproduce:** on a 1080 px wide emulator, `adb shell wm density 480` and
`adb shell settings put system font_scale 2.0`, then open Month with one habit in it.

## P2: Rows jump on the first "+" in an empty month
**What happens:** with no habits in December, tapping "+" on the first Library row moves the rows below
it up by almost a full row, so the next habit is now under the finger. Two taps in the same place, 0.9 s
apart, added two habits. When the month already had a habit, the same two taps added only one.

**Why it matters:** the spec says the rows below must stay where they are, and this is the first thing a
new user does. The tap guard (R8) only covers the first 350 ms. Nothing is lost: "−" takes the habit out
again.

**Where:** [MonthHabitsScreen.kt:204](../../app/src/main/java/com/example/habittracker/ui/MonthHabitsScreen.kt).
The new row replaces the "Nothing here yet" box, so the list becomes one row shorter. Keeping the scroll
position (line 175) can't make up for that.

**Proposal:** the TL and the designer choose one:
- **Accept it** and write the exception in the spec. I lean towards this, because the mistake is easy to
  see and to undo.
- **Fix it** by keeping the space of one row in the first section after the first add.

## P3: Habits gets slower as history grows
**What happens:** every change recalculates each row's subtitle on the main thread. For a habit that
isn't in the current month, that goes back month by month and reads every checkmark of every habit each
time.

| History | Slowest frame when archiving |
|---------|------------------------------|
| None    | about 50–70 ms               |
| 1 year  | 65–85 ms                     |
| 3 years | 130–150 ms                   |
| 5 years | 250 ms                       |

Measured with a debug build on an emulator, with 8 daily habits and 6 not tracked since the first month.
A release build will be faster and a slow phone slower; what matters is that it keeps growing.

**Where:** [Models.kt:78–90](../../app/src/main/java/com/example/habittracker/domain/Models.kt)
(`checkmarks`, `lastTrackedBefore`), called from `statusOf` for both habit screens, and again for the
archived order in [HabitsViewModel.kt:98](../../app/src/main/java/com/example/habittracker/ui/HabitsViewModel.kt).

**Proposal:** count the checkmarks per habit and month once for each `TrackerData`, and read from that.
The data format doesn't change. The analysis feature will need the same index.

## P4: Habits snackbars ignore "time to take action"
**What happens:** Android lets people who need it keep messages with buttons on screen for longer. On
Habits, Undo and "Add to <month>" always tell Material that they have no button, so that setting isn't
applied to them. <Month> habits does it correctly. Found by reading our code and the Material source;
not tried on a device.

**Where:** [HabitsScreen.kt:91](../../app/src/main/java/com/example/habittracker/ui/HabitsScreen.kt),
`actionLabel = null`. The label is worked out when drawn, so that the month is right after a rollover.

**Proposal:** return a non-null `actionLabel` whenever `action` is set, and keep drawing the live text.

## P5: Month names stay in the old language until a restart
**What happens:** after changing the language from Arabic to English with the app open, Habits still said
"Tracked in ديسمبر" until the app was restarted. Also, in Arabic the dates use 15 while the counts
use ٣.

**Where:** the formatters in [Common.kt:37](../../app/src/main/java/com/example/habittracker/ui/Common.kt)
and [MonthScreen.kt:79](../../app/src/main/java/com/example/habittracker/ui/MonthScreen.kt) are created
once and keep the language of that moment.

**Proposal:** create them from the current locale. Choose one digit style when the app is translated.

## P6: No UI tests; three behaviours have no acceptance criterion
All 118 tests run on the JVM and stop at the ViewModels. Nothing automated covers the tabs, Back, the
tap guard, the snackbars or the layout, which is where P1 and P2 are.

**Proposal:** add these criteria to the spec, with a few Compose UI tests that also cover P1:
- AC27 (R8): a second tap on "+" or "−" within about a third of a second does nothing.
- AC28 (R9): adding a habit while Undo is showing dismisses Undo.
- AC29 (edge case, many habits): after "+", the rows below the tapped one are where they were. Word it
  to match the decision on P2.

## P7: Month's empty screen is untested when every habit is archived
I made [MonthViewModel.kt:129](../../app/src/main/java/com/example/habittracker/ui/MonthViewModel.kt) count
archived habits as library habits, and all tests still passed. The code is right today: Month offers
"Create your first habit". `003 AC8` needs one more case, with only archived habits.

## P8: File name, app version and release checks
- **File name:** `003-global-habits screen.md` has a space and doesn't follow `NNN-short-name.md` (N7 in
  the earlier review). Rename it to `003-habits-management.md` before merging and update the links in
  `v1.1.md` and both reviews.
- **App version:** `app/build.gradle.kts` still has `versionCode = 1` and `versionName = "0.1"`. App
  stores reject an update that doesn't raise the version code. Add it to "Before release" in `v1.1.md`.
- **Can be closed in `v1.1.md`:** the date column at the largest font and in Arabic. It was fine in both.
- **Commit:** the reviewed version includes changes that aren't committed yet. Commit the code, the two
  new icons and the spec together.

## P9: Three states aren't drawn, and the snackbar position differs
- **Not on the canvas:** Month with no habits (R13), a past month showing a removed habit (R19), and
  "Restore with a new name" (R17). The engineer filled these in, so the designer should look at them.
- **Snackbar:** on Habits the app shows it above the New habit button; the canvas shows it below. I
  would update the canvas, because this is Android's standard behaviour.

## What was checked
All experiments ran on a copy of the project and a temporary emulator (Android 17). The project itself
wasn't changed.

- **Tests and build:** 118 of 118 tests pass and the debug APK builds. Each of the 22 automated criteria
  has at least one test named after it.
- **Test quality:** I broke 17 rules one at a time, and the tests caught 16. The one they missed is P7.
- **Works on the emulator:**
  - creating and adding; removing and archiving, each with Undo
  - an archived name in the New habit sheet: Create is disabled and Restore is offered
  - restoring onto a taken name opens the "Restore with a new name" sheet
  - past months, which show a removed habit's column again (R19)
  - Back from December habits goes to December, and the Month tab keeps the past month being viewed
  - "Archived (N)" is collapsed again after leaving it open (not tried before)
  - a v1 upgrade, which keeps `habits.v1.json`
  - a half-typed name survives rotation and Android closing the app in the background
  - Arabic, the dark theme and the largest font, apart from P1 and P5

**Not checked:** TalkBack, a real phone, and, on a device, a month change and finishing a restore with
the Restore button (unit tests cover the rules for both).
