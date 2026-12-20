# Review: 009 — Design changes after the new identity (build)

Reviewer: Claude (engineer)
Date: 2026-12-19
Feature: [009 — Design changes after the new identity](../009-identity-design-changes.md)
Reviewed version: the build on `feat/009-design-changes`, not committed yet, from the spec and the canvas page
"009 · Design changes" (version `1797684871-21a6`)
Checked with: 208 unit tests, 17 deliberate mistakes (each made a test fail), Android lint. **Nothing has been seen
on a device.**

**Verdict:** ready to try on a phone. No data change: each month already kept its habits in column order, so
reordering only changes that list, and an update moves nothing. Two findings should be settled before release
(E1, E2), and two need the designer (E3, E4). The rest are small, or for later.

When you work on a finding, update its Status here: `Open`, `Fixed (commit)`, `Accepted (why)` or
`Deferred (to where)`.

| #   | Finding                                                              | About        | Priority       | Status |
|-----|----------------------------------------------------------------------|--------------|----------------|--------|
| E1  | Dragging on <Month> habits can't reach rows off the screen           | Build, R22   | Before release | Fixed (67fb574); check on a phone (v1.4) |
| E2  | Holding a name on Month didn't lift the column                       | Build, R21, R22 | Before release | Fixed (67fb574); check on a phone (v1.4) |
| E3  | A day still to come was too faint on parchment; the build darkens it | Design, R11  | Designer       | Fixed (the designer kept #736E60: v1.4 review, V1) |
| E4  | The week line's colour: the spec and the canvas differ               | Design, R9   | Designer       | Fixed (67fb574: the canvas's colours, v1.4 review, V2) |
| E5  | The phone's theme shows for a moment when the app opens              | Build, R16   | Small          | Deferred (v1.5); check on a phone (v1.4) |
| E6  | Settings shows version 1.1                                           | Release      | Before release | Fixed (67fb574: version 1.4) |
| E7  | A move the rules refuse leaves the screen in the moved order         | Build, R20   | Small          | Fixed (not committed yet): the month's order comes back when the rules refuse a move |
| E8  | The launcher icon has the word at every size                         | Platform, R14 | Accepted      | Accepted (Android draws one foreground at every size; the themed icon is the arch alone) |
| E9  | A stray copy of the 008 spec is staged in `features/reviews/`        | Repository   | Before commit  | Fixed (unstaged and left out of every commit; the file stays on disk, untracked) |
| E10 | بناء didn't show with Light chosen on a dark phone                   | Build, R16   | Before release | Fixed (67fb574); check on a phone (v1.4) |
| E11 | Drag and drop on <Month> habits didn't work when the handle was held | Build, R22   | Before release | Fixed (not committed yet); check on a phone |

## What works
- **The order is the month's list of habits, which already existed** (R20). Month's columns, <Month> habits and the
  widget read the same list, so they can't disagree, and a new month copies it as it copies its habits (AC16).
- **One rule moves a habit** (`HabitRules.moveHabit`), with the same checks as adding and removing: the current
  month always, a past month only while unlocked (R24), and a past month's change never reaches the next month
  (004 R11). Month, its habits page, the menu and TalkBack all go through it.
- **The column widths are a small pure function** (`habitColumnWidth`), so AC1 is tested without a phone: five fit on
  360 dp (58.4 dp each), six scroll, fewer stop at 96 dp.
- **The theme choice is read before the first frame** and kept in its own preference file, apart from the habits'
  data.
- **Every logo, icon and mark is generated from `design/logo-bina/`,** and tests check each one against the
  designer's vectors.

## E1: Dragging on <Month> habits can't reach rows off the screen
**What happens:** the list doesn't scroll while a row is dragged. With more tracked habits than fit on the screen,
a habit can only be dragged as far as the rows in view.
**Why it matters:** people with eight or more habits can still use Move up and Move down, one step at a time, but
dragging a habit from the bottom to the top takes several drags.
**Proposal:** scroll the list when the lifted row nears its top or bottom edge, as Month's columns do (R21).
**Fixed:** within 56 dp of the list's top or bottom, the list scrolls on every frame, also while the finger stays
still, and the row stays under the finger, passing the rows as it goes.

## E2: Holding a name on Month didn't lift the column
**Found on a phone (19 December):** holding a finger on a habit's name did nothing; the column didn't move.
**Why:** the name's tap handler also listened for a long press, and took the press away from the drag, which waited
for the finger to move first.
**Fixed:** one gesture (`liftAndDrag` in `Common.kt`) lifts at once when the finger is held still, with a short
vibration, then the column follows the finger until it is let go. Once lifted it takes every touch, so letting go
never opens the habits page and the columns don't scroll under the finger. Near the screen's edge the columns now
keep scrolling while the finger stays there. A long press on a row of <Month> habits uses the same gesture.

Still to check on a phone, as written before the fix:
**What happens:** the tests cover what a move does, not the gestures. On Month, a long press on a name has to lift the
column without also opening the habits page or scrolling the columns sideways. On <Month> habits, the handle drags at
once, and a long press anywhere on the row does too.
**Check on a phone:** the long press and the drag on Month, with five and with eight habits, in English and in Arabic;
the handle and a long press on <Month> habits; TalkBack's Move left/right and Move up/down.

## E3: A day still to come was too faint on parchment; the build darkens it
**What happens:** 008 drew future dates in #7A7566, 4.5:1 on its paper card. Without the card they sit on the
parchment, where #7A7566 is 4.1:1, below R5. The canvas's #9A9383 is 2.7:1.
**In the build:** #736E60, 4.6:1, the smallest change that passes. The dark theme's #7F8C84 passes (5.0:1).
**For the designer:** keep #736E60, or choose another colour of at least 4.5:1.

## E4: The week line's colour: the spec and the canvas differ
**What happens:** R9 says #EFE8DA (dark #22342B); the canvas draws #E8E0CF (dark #2A3D33), a little stronger. The
build follows the spec. On parchment, #EFE8DA is very light (1.1:1), which a line may be, but it may disappear on
some screens.
**For the designer:** say which to keep; it is one value in `Theme.kt`.

## E5: The phone's theme shows for a moment when the app opens
**What happens:** after the deep green start screen, the window's background follows the phone's theme until the
first frame, which follows the choice in Settings. With Dark chosen on a light phone, a light flash can show for
a moment.
**Proposal:** check it on a phone; if it shows, set the window's background from the saved choice before the first
frame.

## E6: Settings shows version 1.1
**What happens:** Settings shows the version the build declares, which has been 1.1 since that release (v1.2 and
v1.3 didn't change it). The canvas draws "Version 1.4".
**Proposal:** raise `versionName` and `versionCode` when the release is made, as for v1.1.

## E7: A move the rules refuse leaves the screen in the moved order
**What happens:** when a drag ends, the screen keeps the new order and asks the rules to save it. If the rules
refuse, the screen keeps showing the moved order until the month's habits change. Today this can't happen: the
screen allows a drag only when the rules would accept it, and the lock can't change during a drag.
**Proposal:** put the order back when `moveHabit` returns an error, so it stays true if the rules change.

## E11: Drag and drop on <Month> habits didn't work when the handle was held
**Found on a phone (20 December):** dragging a habit on the month's habits page didn't move it.
**Why:** the handle only started dragging once the finger moved, and the whole row also lifts on a long press. A
finger held still on the handle for half a second set off the row's long press, which lifted the row a second time
and took every event from then on, so the handle's drag was cancelled and the row went back to its place.
**Fix:** the handle lifts the row as soon as it is touched and keeps the gesture until the finger is let go, as R22
asks. The row's long press does nothing while a row is already lifted (`LiftAndDrag.busy`). The gesture can't be
tested on the JVM: check on a phone that holding the handle, then moving, carries the row, and that a long press on
the row still works.

## E8: The launcher icon has the word at every size
R14 asks for the arch alone under 40 dp. Android draws an app's icon from one foreground at every size, so the
launcher can't switch. The themed icon, which is one colour, is the arch alone. Accepted.

## E9: A stray copy of the 008 spec is staged in `features/reviews/`
`features/reviews/009-design-changes-after-new-identity` has no extension, is staged, and holds the 008 spec
retitled "009 — New identity". It looks like a leftover. Ask whoever added it before committing 009, so it isn't
committed by mistake.

## E10: بناء didn't show with Light chosen on a dark phone
**Found on a phone (19 December):** in the light theme the word بناء under the arch didn't show.
**Why:** the logo had a light and a dark version in `drawable` and `drawable-night`. Android picks between those by
the phone's theme, not by the theme chosen in Settings, so with Light chosen on a dark phone the app drew the dark
logo, whose word is cream, on the light parchment. The arch's stones still showed, the word didn't. The mark in the
top bars had the same problem, less visibly.
**Fixed:** the light and dark logos and marks are now separate drawables (`logo_light`, `logo_dark`, `mark_light`,
`mark_dark`), and the app picks them by its own theme (`LocalIsDark`). A test checks that no logo follows the phone,
and that the word is at least 4.5:1 on each theme's background.

## For later
- The habits page's "keep the scroll position" rule (003 R8) also runs after a reorder. That is right for the rows
  around the moved one, but worth watching on a phone together with E1.
- TalkBack's announcements use `announceForAccessibility`, which Android has deprecated but which has no
  replacement for saying something without moving the focus. 008's bar uses it too.
