# 005 — UI enhancements 2

Status: in progress (branch `feat/004-ui-enhancements`)
Release: v1.2
Changes: 003 R4 (a new habit is tracked in the current month by default), 003 R11 (no snackbar after
creating), 003 R12 (the card becomes a button), 003 R17 (restoring in the Create habit sheet can also
track the habit), 004 R8 (the sheet's message, Close becomes ✕, no snackbar after it closes), 004 R9 (a
habit that was never ticked can be deleted while it is tracked in the current month), and the texts of 003
and 004 listed under R5

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "005 · UI enhancements 2"

## Problem
- **Getting started isn't instinctive.** People must first create a habit and then, on another screen, add
  it to the month. Keeping the two apart makes sense in the app's code, but a new user just wants to track
  a habit, and shouldn't have to learn the difference before using the app.
- **The wording makes it harder.** The app says "add", "choose", "library" and "track" for closely related
  things.
- **The New habit sheet is too big.** With the keyboard open it covers most of the screen.
- **The month doesn't say how it is going.** People have to count checkmarks to know.

## Requirements
R1–R6 are the PM's requirements. R7–R12 fill gaps that they leave open; the PM decided on R11 and R12.

**Tracked and ticked are two different things:**
- A habit is **tracked** in a month when it is linked to that month: the month shows its column. It is
  tracked whether or not it has any checkmarks.
- A habit is **ticked** on a day when it has a checkmark on that day.

### Creating a habit tracks it
- R2: The Create habit sheet has a checkbox, **"Track in <month>"**, where <month> is always the current
  month. It is ticked each time the sheet opens. When ticked, Create also tracks the new habit in that
  month, as its last column. When not ticked, the habit is only created.
- R7: **The checkbox while the sheet stays open** (004 R2):
  - It keeps the user's choice for the next habit, because it stays in view. It never changes by itself.
  - It also counts for Restore, when the typed name is that of an archived habit (003 R17).
  - The line under the field says what happened: "<name> is tracked in <month>", or "<name> is created" if
    the checkbox wasn't ticked ("<name> is restored" for Restore).
  - Closing the sheet shows no snackbar any more. The habit is already tracked, or the user chose not to.
- R11: **A new user lands on Month.** If there were no habits (archived ones aside) when the sheet opened,
  and the current month tracks at least one when it closes, the app opens Month on the current month, ready
  to tick. It waits until the sheet is closed, so several habits can be created first. Every other time,
  closing the sheet stays on Habits.

### When nothing is tracked
- R1: The card "<Month> is still empty" on Habits becomes a single button, **"Track habits for <month>"**,
  above the list, where the hint is otherwise. It opens <Month> habits.
- R3: The button shows in **one case**: there is at least one habit, and none is tracked in the current
  month. Checkmarks don't matter: a tracked habit that was never ticked also hides the button. With R2 that
  only happens when the user wants it: they unticked the checkbox, or stopped tracking every habit. Once one habit is tracked, the button is gone.

  Month's own empty state (003 R13) shows in the same case, with the same button.

### Deleting a habit that was never ticked
- R12: A habit without a checkmark in any month can **always be deleted**, also while it is tracked in the
  current month or in past ones. It is never archived. Deleting removes its empty column from every month,
  the current one included, and Undo puts it back in all of them. This replaces the table of 004 R9:

  | Habit | Not tracked in the current month | Tracked in the current month |
  |-------|----------------------------------|------------------------------|
  | Never ticked, in any month | **Delete** | **Delete** |
  | Ticked at least once, in any month | **Archive** | **Archive**, disabled: "Stop tracking it in <month> first" |

### A smaller sheet
- R4: The sheet is renamed **Create habit** and takes less height. It sits directly on the keyboard,
  with no gap between them:

  | Row | Content |
  |-----|---------|
  | 1 | The title "Create habit", and ✕ to close at the end |
  | 2 | The name field |
  | 3 | One line for the error, or else for the message of R7, with the character count at the end |
  | 4 | The checkbox "Track in <month>", and the Create button at the end |

  At the normal font size, without the restore section, the sheet is at most 240 dp high above the
  keyboard (about 320 dp today). Every button and the checkbox's whole row is at least 48 dp high. The
  restore section still appears between rows 3 and 4 when needed.

  Nothing is cut off. If the checkbox and Create don't fit side by side, because of a large font or a long
  month name, the checkbox goes above a full-width Create. A message with a long name takes a second line,
  so it always says whether the habit is tracked. If there is still too little room, the sheet scrolls.
- R8: The Rename sheet and the "Restore with a new name" sheet get the same compact layout, without the
  checkbox. The button on Habits is called "Create habit" too. Their last row holds the hint and the
  button, and splits into two lines like the checkbox and Create when the hint would get too narrow.
- The name field is always called "Name" for screen readers, also when it has text (found in the designer's
  review). Nothing shows on screen for it.

### One wording
- R5: **"Track" is the only word** for having a habit in a month. A habit is *created* once, and then
  *tracked* in a month or not. "Choose", "add" and "library" are no longer used in texts.

  | Where | Now | New |
  |-------|-----|-----|
  | Month: top bar icon (screen reader) and empty state | Choose habits for December | Track habits for December |
  | Month: empty state | No habits in December yet. | No habits tracked in December yet. |
  | Habits: button, and the sheet's title | New habit | Create habit |
  | Habits: first launch | Create them once here, then use them in any month. | Create a habit, then tick it on every day you do it. |
  | Habits: hint | Create a habit once, use it in any month. | Create a habit once, track it in any month. |
  | Habits: button of R1 | <Month> is still empty (card) | Track habits for December |
  | Habits: snackbar after Restore in Archived | Read is back in your library. Add to December | Read is restored. Track in December |
  | Habits: ⋯ menu, disabled Archive | Remove it from December first | Stop tracking it in December first |
  | Sheet: name taken | "Read" is already in your library. | "Read" already exists. |
  | December habits: hint | Removing a habit keeps its checkmarks. | If you stop tracking a habit, its checkmarks are kept. |
  | December habits: sections | In December / Library | Tracked in December / Not tracked |
  | December habits: first section empty | Nothing here yet. Add habits from your library below. | Nothing here yet. Tap + to track a habit. |
  | December habits: second section empty | Every habit is in December. / Your library is empty. | Every habit is tracked in December. / You have no habits yet. |
  | December habits: "+" and "−" (screen reader) | Add Read to December / Remove Read from December | Track Read in December / Stop tracking Read in December |
  | December habits: snackbar after "−" | Read is out of December. Its 10 checkmarks are kept. | Read is no longer tracked in December. Its 10 checkmarks are kept. |
  | December habits: link at the end | Create a new habit in Habits | Create a habit in Habits |
  | A past month's habits: hint | …To remove a habit that has checkmarks, untick them first. | …To stop tracking a habit that has checkmarks, untick them first. |

  These stay: the screen title "December habits", "Tracked in December", "Last tracked in October", "Never
  tracked", "No habits were tracked in this month.", and everything about archiving and deleting.

### Completion per habit
- R6: In the month grid, each habit's column header shows its **completion percentage** under the name,
  smaller and in a muted colour:

  > percentage = days ticked ÷ finished days of the month, rounded to a whole number

  - **Today is left out** of both numbers, because it isn't finished. Ticking or unticking today never
    changes the percentage; the tick counts from tomorrow. Today's progress is on the Today card.
  - **Past months** count all their days.
  - Example: on 15 December there are 14 finished days. A habit ticked on 2 of them shows 14%, and one
    ticked on 5 shows 36%.
- R9: **How it looks and behaves.**
  - The percentages are on one line across all columns, also when some names take two lines.
  - They stay in view while the days scroll, as the names do.
  - They change at once when a finished day is ticked or unticked.
  - On the 1st of the month nothing is finished yet, so every habit shows "–".
  - They have no red or green, and no arrows: the number informs, it doesn't judge.
- R10: **Every habit is counted from the 1st**, also one that was created or tracked later in the month, as
  the "N of D days" subtitle does (002 R15). The app doesn't store when a habit was added to a month.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `005 ACn - …`. "Today" is 15 December
2026 unless it says otherwise.

- AC1 (R2): Given December tracks Water, when "Read" is created with the checkbox ticked, then December's
  columns are Water, Read, and this is the same after saving and loading. November is unchanged.
- AC2 (R2): When "Read" is created with the checkbox not ticked, then Read exists, and December's columns
  are unchanged.
- AC3 (R2): Given a new user, when "Water" is created without touching the checkbox, then Month shows
  Water's column and it can be ticked today.
- AC4 (R7): Manual check. Given the checkbox is unticked and "Read" is created, then the checkbox is still
  unticked for the next habit. When the sheet is closed and opened again, then it is ticked.
- AC5 (R7): Given an archived Yoga with 3 December checkmarks, when it is restored in the sheet with the
  checkbox ticked, then it is December's last column, with the same 3 checkmarks. With the checkbox not
  ticked, it is restored and December is unchanged.
- AC6 (R7): After habits were created or restored in the sheet, closing it shows no snackbar.
- AC7 (R1, R3): Given two habits and none tracked in December, then Habits shows the button "Track habits
  for December". When one is tracked, then the button is gone. Given no habits at all, or only archived
  ones, then there is no button.
- AC8 (R3): Given December tracks only Water, when tracking it is stopped, then the button shows on Habits
  and on Month. Given Water is tracked and Read isn't, then there is no button.
- AC9 (R4, R8): Manual check on a device: the sheet's height, no gap above the keyboard, and all rows
  reachable, at the normal and at the largest font size, on a 360 dp wide screen.
- AC10 (R5): Manual check of every text in the table. A search of the app's texts finds no "library", and
  no "choose" or "add" for tracking a habit.
- AC11 (R6): Given A is ticked on 2 and B on 5 of the days 1–14 December, then they show 14% and 36%. When
  today is ticked for A, then A still shows 14%.
- AC12 (R6): Given A is ticked on 27 days of November, then November shows 90%. Ticked on every day, it
  shows 100%, and on none, 0%.
- AC13 (R9): Given today is 1 December, then every habit in December shows "–", also when today is ticked.
  On 2 December, a habit ticked on the 1st shows 100%.
- AC14 (R9): Given November is being edited, when a checkmark is added or removed, then that habit's
  percentage changes at once, and the others don't.
- AC15 (R10): Given Read was created on 14 December and ticked that day, then on the 15th it shows 7%.
- AC17 (R11): Given there are no habits, when "Water" and "Read" are created with the checkbox ticked, then
  the sheet stays open in between, and closing it opens Month on December. Given both were created with the
  checkbox not ticked, or given there was already a habit, then closing it stays on Habits.
- AC18 (R12): Given Walk is tracked in November and December and was never ticked, when it is deleted, then
  neither month shows it, and their other habits and checkmarks are unchanged. When Undo is tapped, then it
  is back in the same column in both. This is the same after saving and loading.
- AC19 (R12): Given Walk is tracked in December and is ticked once, in any month, then deleting it is
  rejected by the rules, and Archive is shown disabled. When that one checkmark is unticked, then it can be
  deleted.
- AC16 (R1–R12): Manual check on a device: Arabic (mirrored, and the percent sign as the language writes
  it), the dark theme, the largest font size, and TalkBack. A column header reads "Read, 36% of days", and
  "Read, no finished days yet" on the 1st. The message of R7 is read out without moving the focus.

These earlier criteria no longer hold as written, and their tests change: 003 AC3 (creating changes no
month), 003 AC4 ("Add to December" after creating), 003 AC8 (the card), 003 AC9 and 004 AC7 (a tracked habit
that was never ticked can now be deleted) and 004 AC4 (the snackbar after the sheet closes).

## Edge cases
- **The month changes while the sheet is open:** the checkbox shows the new month, and Create tracks the
  habit in the month that is current when it is tapped.
- **A past month is being edited, and the user goes to Habits to create a habit for it** (004 R10): the
  checkbox still says the current month. Unticking it keeps the habit out of that month; it can then be
  tracked in the past month as before.
- **Create is tapped twice quickly:** one habit, tracked once.
- **App killed right after Create:** the habit and its tracking are saved together, so never one without
  the other.
- **Rotation with the sheet open:** the typed text and the checkbox are kept.
- **A long month name or a large font:** row 4 of the sheet becomes two lines, the checkbox above a
  full-width Create button. No text is cut off.
- **The error and the message of R7 share a line:** the message goes away when typing starts (004 R8), so
  they are never needed together.
- **A mistyped habit that was just created:** it can be deleted at once, although it is tracked (R12).
- **The only tracked habit is deleted:** the button of R1 shows if other habits exist. If none do, Habits
  shows the first launch view.
- **A habit is ticked while its ⋯ menu is open**, or today is ticked after the menu said Delete: whether it
  can be deleted is decided when Delete is tapped.
- **All habits were deleted, and a new one is created:** R11 applies again, as for a new user.
- **The sheet is closed with ✕, by swiping down or with Back:** R11 applies in each case.
- **Restoring from Archived:** there is no checkbox there, so the snackbar keeps its "Track in <month>",
  also while no habit is tracked.
- **A new month starts:** it tracks the habits of the month before it (002 R9), so the button of R1 doesn't
  show unless that month tracked none.
- **Users who update with an empty current month:** they see the button. Nothing is tracked for them.
- **Many habits:** the percentages scroll sideways with their columns.
- **Archived habits in a past month's columns** (003 R19) show a percentage like the others.
- **The device clock moved back:** days after "today" aren't finished, so their checkmarks don't count.

## Out of scope
- A total for the whole month, streaks, goals, charts and comparing months.
- Percentages on the Habits and <Month> habits screens. "N of D days" stays as it is there.
- Habits that aren't meant for every day, such as three times a week.
- Tracking a new habit in a past month from the sheet.
- The issues carried over to [v1.2](v1.2.md).

## Open questions
None.

Closed:

- Q1 (R6): Should today count in the percentage once it is ticked? **No.** Today isn't included, and ticking
  it doesn't change the percentage. The first example (13% and 33% on the 15th) counted 15 days; with today
  left out it is 14% and 36%.
- Q2 (R12): Can a habit that was never ticked be deleted while it is tracked? **Yes**, in the current month
  and in past ones. It is deleted, not archived.
- Q3 (R3): What does the button depend on? **On tracking, not on ticking.** It shows when no habit is linked
  to the current month.
- Q4 (R11): Where does a new user go after their first habits? **To Month.**
- Q5: Which release? **v1.2.**

## Decisions
- **Creating tracks by default** (R2). This reverses 003's "creating doesn't link". Creating a habit to
  start it now is the usual case; the checkbox keeps the other case one tap away.
- **No checkmarks, nothing to lose** (R12). 004 protected a habit in the current month from being deleted.
  Now that creating also tracks, that would make fixing a typo take two steps on two screens.
- **The two screens stay.** Habits manages all habits and <Month> habits says which are tracked. What
  changes is that a new user no longer needs the second one to get started.
- **A button instead of a card** (R1): the button's text already says what the card explained.
- **The percentage is in the column header** (R6), next to the checkmarks it sums up. It needs no new card,
  and adds only one short line to the height, after 004 made room for more days.
- **No change to the data format** is expected. The percentages are worked out from the checkmarks when the
  month is shown.

## Review
Build of 15 December 2026, on `feat/004-ui-enhancements`. R1 to R12 are built, from this spec and the
canvas's 005 page.

- **Unit tested:** AC1, AC2, AC3, AC5, AC7, AC8, AC11 to AC15 and AC17 to AC19, plus the month changing
  before Create is tapped, a clock moved back and an archived habit's column. All 160 tests pass. The tests
  cover the rules and the view models, not the screens: that the disabled Archive, the button and the
  percentages are drawn, and that closing the sheet calls the rule of R11, is not tested.
- **AC6:** no code shows a snackbar after the sheet closes any more. There is no test for it.
- **AC10:** a search of `strings.xml` finds no "library", and no "choose" or "add" for tracking. The texts
  were not read on a device.
- **Earlier tests changed** as listed under the acceptance criteria. 004 R8's snackbar code is removed.
- **Android lint:** no errors. Its 14 warnings are about newer versions of the SDK and libraries, plurals
  and the app icon. None is new in this feature's code.
- **Not checked yet:** AC4, AC9 and AC16. They need a device, and so does how every changed screen looks and
  whether the sheet survives a rotation. By its measurements the Create sheet is about 208 dp high, and the
  second inset that could leave a gap above the keyboard is gone, but neither was seen running.
- **Designer's review, fixed on 15 December:** the name field had no label for screen readers once it had
  text, and the Rename hint was squeezed beside the button at a very large font. Neither fix has a test or
  was seen on a device: check them with AC9 and AC16, for Rename and "Restore with a new name" too.
