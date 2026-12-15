# 004 — UI enhancements

Status: in progress (branch `feat/004-ui-enhancements`)
Release: v1.2
Changes: 001 R4 and 002 R7 (more days than today can be ticked), 002 R11 (a past month can be changed
while it is being edited), 003 R2 (<Month> habits also opens for a past month), 003 R3 and R11 (the New
habit sheet stays open), 002 R14 (the Today card is smaller), 003 R14–R16 (a habit that was never ticked is deleted, not archived; an
archived habit's column can be ticked while its month is edited)

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "004 · UI enhancements"

## Problem
- **Creating habits is slow.** After tapping New habit, people must tap the text box before they can
  type, and the sheet closes after each habit. Most people create several habits in a row.
- **History can't be corrected.** Only today can be ticked, so a day someone forgot to fill in is wrong
  for good. The same goes for a past month that has the wrong habits.
- **Archived fills up with mistakes.** A habit that was never ticked has no history to keep, but it
  can only be archived.

## Requirements
R1–R7 are the PM's requirements. R8–R13 fill gaps that they leave open. R14 and the button names in R5
were added after the first build.

### Creating habits
- R1: When New habit is tapped, the sheet opens ready to type: the name field has the focus and the
  keyboard is open. The Rename sheet opens the same way, with the cursor after the current name.
- R2: After Create or Restore, the sheet **stays open**, the field is emptied and keeps the focus, and
  the keyboard stays open. This is also true for the keyboard's Done key.
- R8: **Feedback while the sheet is open.** The snackbar of 003 R11 would be hidden behind the sheet, so:
  - After each habit, a line under the field says "<name> is in your library" ("is back in your
    library" after Restore). It goes away when typing starts.
  - "Cancel" becomes "Close", because closing doesn't undo the habits already added.
  - Create is disabled while the field is empty, so a double tap on Create doesn't show an error.
  - After the sheet closes, the snackbar of 003 R11 shows for the last habit added. While the current
    month is empty, the card of 003 R12 replaces it, as before.

### Deleting a habit that was never ticked
- R3: A habit that was never used is **deleted**, not archived. It leaves the app completely, it isn't
  in the Archived section, and its name is free again.
- R9: **"Used" means ticked.** A habit with at least one checkmark, in any month, is used: it can only be
  archived, never deleted. A habit without any checkmark is unused, even if past months had it.

  | Habit | Not in the current month | In the current month |
  |-------|--------------------------|----------------------|
  | No checkmark in any month | **Delete** | **Delete**, disabled: "Remove it from <month> first" |
  | A checkmark in any month | **Archive**, as 003 R14 | **Archive**, disabled: "Remove it from <month> first" |

  Deleting an unused habit also removes its empty column from the past months that had it. Nothing else
  in those months changes.

  Deleting isn't confirmed: a snackbar offers Undo, which puts the habit back in its place in
  the library and in those months. The app's
  rules enforce the table, not only the UI: a used habit can't be deleted, and an unused one can't be
  archived.

### Correcting the last days
- R4: Today, yesterday and the day before can **always** be ticked and unticked in the month grid,
  without turning anything on. On the 1st and 2nd of a month this includes the last days of the previous
  month. These days look tappable; other days look read-only. The Today card is still only about today.

### Editing a whole month
- R5: Every month, the current one included, can be switched to **editing**. Instead of a checkbox, there
  is a button in a slim row directly above the grid, in the same place in every month. While editing, the
  row is tinted and says "Editing <month>", with **Done** to finish. Otherwise:
  - **Current month:** the row says "The last 3 days can be edited" and the button is **Full edit**, so it
    is clear that the button opens the rest of the month.
  - **Past month:** the button is **Edit**, with no text beside it.
- R7: While a month is being edited, every checkbox in it up to today can be ticked and unticked. Days
  still to come never can.
- R6: While a past month is being edited, its top bar has the same button as the current month's, and it
  opens **<Month> habits** for that month. There, habits are added and removed as in 003 R8 and R9. The
  title includes the year if it isn't this year, and "N of D days" counts all the days of that month. A
  hint at the top says "This changes <month> only. To remove a habit that has checkmarks, untick them
  first."
- R10: **When editing ends.** It ends with Done, when another month is opened, and when the app is closed.
  It isn't saved. It stays on when opening <Month> habits or the Habits tab and coming back, so a new
  habit can be created and then added to the past month, and when the phone is rotated.
- R11: **Months are independent.** A new month starts with the habits of the month before it, as a
  default (002 R9). From then on each month has its own habits: adding or removing a habit in one month,
  past or current, never changes another. So a habit that last month had can be removed from the current
  month, and last month keeps it.
- R12: **A ticked habit can't be removed from a past month.** There, "−" is disabled for a habit that has
  checkmarks in that month, with "Has <N> checkmarks" in its subtitle. Untick them first, then remove it. Removing has Undo.
  The current month works as before: "−" keeps the checkmarks (003 R9).
- R13: **Columns don't vanish while editing.** Unticking a habit's last checkmark in a past month keeps
  its column, also for a habit that only showed there because of its checkmarks (003 R19). It leaves only
  with "−". Every column can be ticked, archived habits included. An archived habit must be restored
  before it can be added to a month that doesn't have it.

### Today card
- R14: **The Today card is compact**, so more days of the grid are in view. Its tiles are small and all
  have the same size, however long the name is: 40 dp high, with the checkbox beside the name, and a tap
  target of 48 dp. Names wrap to two lines, then end in "…". There are three tiles per row, or two at a
  large font size. Up to two rows show; with more habits, the two rows scroll sideways. This replaces the
  "large tap targets" of 002 R14.

| | Last 3 days | Earlier days of the month | Habits of the month |
|---|---|---|---|
| Current month | Always | While editing | Always, as today |
| Past month | Always (only on the 1st and 2nd) | While editing | While editing |

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `004 ACn - …`. "Today" is 15 December
2026 unless it says otherwise.

- AC1 (R1): Manual check, and a UI test if the project has them by then. When New habit is tapped, then
  the field has the focus, the keyboard is open, and typing works without another tap. The
  same for Rename, with the cursor after the current name.
- AC2 (R2, R8): Manual check. When "Read" is created with Create, and then "Walk" with the keyboard's
  Done key, then both are in the library, the sheet is still open with an empty, focused field and no
  error, and it says "Walk is in your library".
- AC3 (R2): Manual check. Given an archived "Yoga", when "yoga" is typed and Restore is tapped, then Yoga
  is back with its history and the sheet is open with an empty field.
- AC4 (R8): Given December has a habit, when the sheet closes after "Read" and "Walk" were added,
  then the snackbar is about Walk and offers "Add to December". After none, there is no snackbar. Given December is empty, then there is only the card.
- AC5 (R3, R9): Given Stretch has no checkmarks and is in no month, when it is deleted, then it is in
  neither the library nor Archived, a new "Stretch" can be created, and this is the same after saving and
  loading. When Undo is tapped instead, it is back in its old place.
- AC19 (R9): Given October and November had Walk, December doesn't, and Walk was never ticked, when it is
  deleted, then October and November no longer show it, and their other habits and checkmarks are
  unchanged. When Undo is tapped, it is back in the same column in both.
- AC6 (R9): Given Read has one checkmark in any month and isn't in December, then deleting it is rejected
  by the rules and archiving works. Archiving Stretch (AC5) is rejected.
- AC7 (R9): Given Yoga is in December and has no checkmarks, then Delete is shown disabled and the rules
  reject it. When it is removed from December, then it can be deleted.
- AC8 (R4): Given editing is off, then the 13th, 14th and 15th can be ticked and unticked. The 12th and
  the 16th are rejected by the rules.
- AC9 (R4): Given today is 1 December and editing is off, then 29 and 30 November can be ticked in
  November for the habits November shows, and 28 November is rejected. On 1 January the same holds for 30
  and 31 December of the year before.
- AC10 (R5, R7): Given November is being edited, then 1–30 November can be ticked, and 5 December and 5
  October are rejected. Given December is being edited, then 1–15 December can, and the 16th can't.
- AC11 (R6, R11): Given November has Water and Read, and December carried them over, when Walk is added to
  November and Read is removed from it (Read has no November checkmarks), then November has Water and Walk,
  and December still has Water and Read with the same checkmarks, as does January when it starts.
- AC12 (R6, R11): Given September is the first month with habits, when Water is added to July, then July
  has Water, August has no habits, and September is unchanged.
- AC18 (R11): Given November has Water and Read and December has just started, then December has both.
  When Read is removed from December, then November still has Water and Read with its checkmarks.
- AC13 (R6): Given November isn't being edited, then adding or removing a habit in it is rejected by the
  rules, not only hidden.
- AC14 (R10): Given November is being edited, when December is opened and then November again, then
  editing is off. When Habits or November habits is opened instead and then Month, then it is still on.
- AC15 (R12): Given Read has 3 checkmarks in November, then removing it from November is rejected. When
  the 3 are unticked, then it can be removed, and Undo puts it back in its column.
- AC16 (R13): Given Read shows in November only because of one checkmark, when that is unticked and ticked
  again, then its column stays in the same place. An archived habit's checkmarks can be changed the same
  way, and it stays archived.
- AC20 (R5): Manual check. Given editing is off, then December shows "The last 3 days can be edited" and
  "Full edit", and November shows only "Edit". "Read-only" appears nowhere.
- AC21 (R14): Manual check. Given habits with short and 40-character names, some ticked today, then all
  tiles in the Today card have the same height and width, also at the largest font.
- AC17 (R1–R14): Manual check on a device: the sheet with the keyboard open, the Edit row in both states,
  a past month's habits, in Arabic (mirrored), the dark theme, at the largest font on a 360 dp wide
  screen, and with TalkBack ("Edit November", "Full edit of December", "Editing November" is announced, and the line of R8 is
  read out without moving the focus).

These earlier criteria no longer hold as written, and their tests change: 001 AC4 and AC5 and 002 AC7
(only today can be ticked), 002 AC11 (past months), 003 AC11 (archiving Stretch) and 003 AC14 ("Delete"
appears nowhere).

## Edge cases
- **Midnight with the app open:** the three days move on by one. A late tap on the day that just became
  the fourth is rejected, unless the month is being edited.
- **The month changes while December is being edited:** the view stays on December, still being edited,
  and doesn't jump to January. With editing off it moves on, as 001 R13.
- **The month changes while November habits is open:** it stays on November. December habits, opened
  without editing, moves to January as in 003.
- **The device clock moved back:** "today" is the device's date, so later days can't be ticked. Their
  checkmarks stay stored.
- **A past month without habits**, also one from before the app was used: the Edit row is there. While
  editing, the empty text has the button "Choose habits for <month>".
- **A past month that loses its last habit while editing:** it shows the same empty text and button.
- **Undo of "−" in a past month** after leaving <Month> habits: the snackbar is gone, so it can't be
  tapped.
- **Undo of Delete** after a new habit took the name: opening the New habit sheet dismisses that snackbar.
- **Turning editing on or off** changes the height of rows; the grid stays at the same days.
- **A mistaken checkmark on a removed habit**, which 003 accepted as permanent: it can now be corrected by
  editing the month.
- **A habit whose only checkmarks are unticked:** it is unused from then on, so the menu shows Delete.
- **Habits already archived in v1.1 that were never ticked:** they stay under Archived, so an update never
  deletes anything by itself. They can be restored and then deleted.
- **The sheet with a long (40-character) or Arabic name:** the line of R8 wraps. On a small screen with
  the keyboard open, the field and Create stay reachable.
- **Rotation with the sheet open:** the typed text is kept. Text that wasn't created is dropped on Close,
  as today.
- **App killed while editing:** every change made is saved; editing is off at the next start.

## Out of scope
- The issues carried over to [v1.2](v1.2.md) (P2 to P7, P9 and F6). They stay there.
- Ticking or planning days that are still to come.
- Deleting a habit that has checkmarks.
- Anything beyond R1–R14: v1.2 is a slim release.
- Undo for single checkmarks (tapping again does that), and a log of what was changed.

## Open questions
None.

Closed:

- Q1: Which release? **v1.2**, and it stays slim.
- Q2 (R5): An Edit button instead of the checkbox? **Kept as designed**; no objection was raised.
- Q3 (R9): Can a habit that past months had, but that was never ticked, be deleted? **Yes.** Only
  checkmarks count as use.
- Q4 (R12): May "−" in a past month delete that month's checkmarks? **No.** A ticked habit can't be
  removed from a past month.
- Q5 (R1): Should Rename also open with the keyboard? **Yes.**

## Decisions
- **Edit button instead of a checkbox per month.** A checkbox looks like one more habit to tick, and one
  that stays on would leave old months open to accidental taps. A button with a visible "Editing" state
  and Done makes clear when history can change, and it ends by itself (R10).
- **Above the grid, not in the top bar.** The grid is what it changes. The top bar is also full: at the
  largest font on a 360 dp screen, a fourth button would leave too little room for the month's name
  (003 review, P1).
- **"Full edit" only in the current month.** There the last three days can already be ticked, so "Edit"
  alone didn't say what it adds. In a past month nothing else can be edited, so "Edit" is enough, and
  "Read-only" beside it said nothing more.
- **The last three days need no switch** (R4): correcting yesterday is common and low risk, while
  changing an old month should be deliberate.
- **Delete only where there is nothing to lose** (R9). An empty column isn't history, a checkmark is.
  This keeps the rule of 003 that history is never removed, and doesn't need a confirmation.
- **No change to the data format** is expected. A month's habits and the checkmarks are already stored per
  month and per day.

## Review
Build of 15 December 2026, on `feat/004-ui-enhancements`. R1 to R13 are built.

- **Unit tested:** AC4 to AC16, AC18 and AC19, plus the month changing while it is edited and a clock
  moved back. In AC7 the tests cover the rule; the disabled menu item itself is not tested.
  `EditPastMonthFlowTest` runs the three screens' view models together: edit November, create a habit, add
  and tick it, save, start again.
- **Android lint:** no errors. Its 6 warnings are about the target SDK, the app icon and plurals.
- **Added later the same day:** the button names of R5 and the compact Today card (R14). The build, the 147
  unit tests and lint pass. No test covers these two changes, and they were not seen running in the app.
- **Not checked yet:** AC1, AC2, AC3, AC17, AC20 and AC21. They need a device, and so does how every changed screen
  looks, the rotation, and the grid staying at the same days when editing is turned on or off.
- **For the designer:** an empty current month has no Edit row unless it is already being edited. R5 says
  every month has the row, but 003 R13 gives that screen a single button and there is nothing to tick.
