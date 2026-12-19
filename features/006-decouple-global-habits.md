# 006 — Decouple global habits

Status: in progress (branch `feat/006-decouple-global-habits`)
Release: v1.3
Changes: 003 R1, R3 and R6 (creating and renaming move from Habits to <Month> habits), 003 R7 (the app always
opens on Month), 003 R14 to R17 (no Archive or Restore; the
Archived section fills itself), 003 R19 and 004 R12 (a ticked
habit can be removed from any month), 004 R9 and 005 R12 (Delete moves to <Month> habits), 005 R1 (no button on
Habits), 005 R2 and R7 (no checkbox), 005 R11 (a new user starts on Month), 002 R14
and 004 R14 (the Today card only shows, and has no count), and the app's name and icon

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "006 · Decouple global habits"; the logo
and icon as vectors are in `design/logo/`

## Problem
- **Adding a habit to a month takes a detour.** To create a habit for November, people go from November to
  Habits, create it, go back to Month, and then open November's habits to track it there.
- **The sheet asks a question that shouldn't be needed.** "Track in <month>" only exists because habits are
  created outside any month.
- **Archiving is one more idea to learn.** People want a habit out of a month. They don't want to know the
  difference between no longer tracking it and archiving it.
- **The app has no face.** It is called "Habit Tracker" and has Android's default icon.

This changes an assumption of 003: **a habit now starts in a month**, not in a global list.

## Requirements
R1–R7 and R17 are the PM's requirements. R8–R16 fill gaps that they leave open. R17 was added after the first
drawings.

| Screen | Its one job | What can be done there |
|--------|-------------|------------------------|
| **Month** | Tick days, see the month | Tick, edit a month (004 R5), create the very first habit (R10) |
| **<Month> habits** | Manage the habits of that month | **Create, rename, delete**, track, stop tracking |
| **Habits** | See every habit the app knows | Nothing is changed here (R5). Habits that no month tracks are under Archived (R7) |

### Habits are managed in a month
- R1: **Creating** moves from Habits to <Month> habits. The "Create habit" button is there, in the place it had
  on Habits. The new habit is tracked in the month on screen, as its last column. No other month changes, so a
  habit created in November isn't added to December (004 R11).
- R2: **Renaming** moves there too. Every row, in both sections, has a ⋯ menu with Rename. A habit still has
  one name, so the sheet keeps its hint: "The new name shows in every month, including past ones."
- R4: The checkbox "Track in <month>" is gone. Creating always tracks, so there is nothing to ask.
- R16: **The Create sheet says which month it is for.** Its title is "Create habit for <month>", with the year if
  it isn't this year. After each habit the line under the field says "<name> is tracked in <month>". The last
  row is now a full-width Create button. Everything else stays: it opens ready to type, stays open for the
  next habit, and fits directly above the keyboard (004 R1 and R2, 005 R4).

### Removing a habit from a month
- R3: **Nobody archives a habit by hand any more.** There is no Archive and no Restore. What is left is "−" on
  <Month> habits, and it works **for every habit in every month, also when it was ticked**. Archiving is now a
  result of it (R7).
- R7: **A habit that no month tracks is archived, by itself.** Habits ends with the section "Archived (N)",
  collapsed each time the screen is opened and hidden when N is 0, as in 003 R15. It holds every habit that was
  created but isn't tracked in **any** month, past months included, whether or not it was ticked. All other
  habits are in the list above it.
  - Removing a habit from the last month that tracks it moves it to Archived. Undo moves it back.
  - Tracking it in any month moves it out again. That is done with "+" on <Month> habits, where archived habits
    are in "Not tracked" like the others, or by typing its name (R13).
  - A habit that is removed from December but that November still tracks isn't archived.
- R8: **"−" never loses anything.** The habit's column leaves that month, its checkmarks are kept, and the
  habit moves to "Not tracked" with "10 checkmarks kept". Tapping "+" brings the column and the checkmarks
  back. Undo works as before (003 R9). This is the same in past months, where "−" was disabled for a ticked
  habit (004 R12).
- R9: **A month shows the habits it tracks, and only those.** Until now a habit that was removed from a month
  came back by itself once the month had ended, if it had checkmarks (003 R19). Then "−" in a past month would
  do nothing that can be seen, so that rule ends. See Q2.
- R11: **Deleting is only for a habit that was never ticked**, in any month, such as a typing mistake. Its ⋯ menu
  has Delete under Rename. It is removed from every month, and Undo puts it back (005 R12). For a habit that was
  ticked, the menu has no Delete. It isn't shown disabled, because there is nothing to do first: "−" is the
  way to remove it.

### Using a habit again
- R5: A habit created in any month appears on **Habits**, and in "Not tracked" of every other month, where "+"
  tracks it as today. Habits lists them in creation order, with the subtitles of 003 R5, and the archived
  ones in their own section (R7). It has no
  button and no ⋯ menu. A month counts for "Last tracked in <month>" if it tracks the habit or has checkmarks
  of it.
- R13: **Typing the name of a habit that exists offers that habit.** There is one habit per name (003 R3).
  Create is disabled, and:

  | The habit is | The sheet shows |
  |--------------|-----------------|
  | Not tracked in this month | "You already have Read. Track it in November with its history." and a **Track** button, where Restore was |
  | Already tracked in this month | The error "Read" is already tracked in November. |

  After Track, the sheet stays open and says "Read is tracked in November", as after Create.
- R12: **Habits archived in earlier versions follow the same rule.** If a past month tracks them they are in the
  normal list on Habits, and otherwise under Archived. All of them are in "Not tracked", with their
  checkmarks, so nothing is out of reach now that Restore is gone. No month starts to
  track them by itself. The update also keeps every past month as it looks today: a column that shows only
  because of its checkmarks (003 R19) becomes a tracked habit of that month, once.

### Starting
- R10: **The app always opens on Month**, also without any habits (this replaces 003 R7). The empty month then shows
  the logo (R14), "What habits do you want to keep up?" and "Create your first habit". The button opens the
  Create sheet right there, for the month on screen. Closing the sheet shows that month, ready to tick. If
  there are habits but the month tracks none, the button is "Track habits for <month>" and opens <Month> habits,
  as today.

### The Today banner
- R17: **The banner at the top of Month only shows; ticking happens in the month grid.** It has today's date and
  one box per habit that the current month tracks. The boxes can't be tapped. The count "N of M done" and the
  progress bar are gone. This replaces the Today card of 002 R14 and 004 R14.
  - **Ticked today:** a soft green box with a check before the name. **Not ticked yet:** a quiet, neutral box with only the
    name. It has no empty checkbox and no outline, because those invite a tap.
  - The boxes follow the column order and never move when something is ticked. They change at once when a habit is
    ticked in today's row of the grid.
  - All boxes have the same size: 38 dp high, three per row, or two at a large font size. Names wrap to two lines,
    then end in "…". Up to two rows show; with more habits, the rows scroll sideways (as 004 R14).
  - Because today is now ticked only in the grid, Month always opens with **today's row in view**, tinted as
    today, with checkboxes that have a tap target of 48 dp.
  - TalkBack reads the banner as one text: "Today, Tue 15. Done today: Drink water. Not done yet: Read, Walk 30 min."
    It doesn't announce checkboxes or buttons. If one of the two lists is empty, it says "none".

### Name and logo
- R6: **The app is called وقل اعملوا**, in every language of the phone. That is how the logo writes it, with the
  final alef. The logo is `logo-gemini.jpeg` in the project's main folder.
- R14: **Where the logo shows.** In few places, so that it stays special:

  | Place | What shows |
  |-------|------------|
  | The icon on the phone | Only the emblem: the crescent, the compass needle and the gold star. The ring and the lettering are too fine at this size, and the phone writes the name under the icon |
  | While the app starts | The emblem in the middle of the app's background, as Android's own start screen. It takes no extra time |
  | Month, before the first habit | The whole logo, 200 dp wide, above the title |

  It isn't repeated in the top bars: they have no room (004, Decisions), and the month's name is what people
  look for there.
- R15: **How the logo is used.**
  - It is redrawn (`design/logo/`) as a clean vector drawing with a transparent background. The file is a photo format with its own
    off-white background, which would show as a box on the app's background. The lettering is **traced
    exactly**, with every vowel mark, and never retyped in a font. Only its colour changes.
  - The words are from the Quran (9:105). They are never cropped, mirrored, tilted, animated or used as a
    pattern. The emblem isn't mirrored in Arabic either.
  - **Icon:** the emblem is 60 dp wide and high at most, in the middle of Android's 108 dp icon, so that a round,
    square or other mask never cuts it (the safe area is 66 dp). Where the lettering covered the crescent, its edge is
    completed. The background is #F6F5F0. There is also a one-colour version for
    Android's themed icons.
  - **Colour:** the logo takes the app's green, so that they belong together: its dark green #153E35 becomes
    **#2F6B4F**, the green of the buttons and checkmarks. The app's own colours don't change. The gold #C69941
    stays, and is **only in the logo**: on the light background its contrast is 2.4, too little for text or icons.
  - **Dark theme:** the green parts become the dark theme's green #8CC5A6, because a dark green can hardly be seen
    there. The gold stays.

### Texts

| Where | Now | New |
|-------|-----|-----|
| App name | Habit Tracker | وقل اعملوا |
| Create sheet: title | Create habit | Create habit for December |
| Create sheet: name exists, not tracked here | "Read" already exists. / You archived a habit called Read. Restore it with its history. | You already have Read. Track it in December with its history. (button: Track) |
| Create sheet: name exists, tracked here | "Read" already exists. | "Read" is already tracked in December. |
| Habits: hint | Create a habit once, track it in any month. | Every habit you have created. To change them, open a month's habits. |
| Habits: empty | What habits do you want to keep up? (and a button) | No habits yet. Create your first one in Month. |
| December habits: hint | If you stop tracking a habit, its checkmarks are kept. | No change |
| A past month's habits: hint | …To stop tracking a habit that has checkmarks, untick them first. | This changes November only. If you stop tracking a habit, its checkmarks are kept. |
| December habits: first section empty | Nothing here yet. Tap + to track a habit. | No change, or "Nothing here yet. Create a habit to start." if there are no habits at all |
| December habits: link at the end | Create a habit in Habits | Removed |

Rename keeps "“Read” already exists." for a name that is taken. The only text about archiving is
"Archived (N)"; no text says archive or restore.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `006 ACn - …`. "Today" is 15 December
2026 unless it says otherwise.

- AC1 (R1): Given November is being edited, when "Read" is created on November habits, then Read is November's
  last column, December's and October's columns are unchanged, and this is the same after saving and loading.
- AC2 (R1, R4): When "Read" is created on December habits, then it is December's last column and can be ticked
  today.
- AC3 (R1): Given November isn't being edited, then creating a habit in it is rejected by the rules, and no habit
  is made.
- AC4 (R2): Given Read is tracked in November and December, when it is renamed on November habits, then both months
  and Habits show the new name. A habit in "Not tracked" can be renamed too.
- AC5 (R3, R8): Given Read has 10 checkmarks in December, when "−" is tapped, then December doesn't show it, and
  it is in "Not tracked" as "10 checkmarks kept". When "+" is tapped, then the same 10 checkmarks show.
- AC6 (R3, R8): Given November is being edited and Read has 3 checkmarks in it, when "−" is tapped, then
  November doesn't show Read, and December and its checkmarks are unchanged. Undo puts it back in its column, with the
  3 checkmarks.
- AC7 (R9): Given Read was removed from December with 10 checkmarks, when January starts, then neither December
  nor January shows it, and December habits has "10 checkmarks kept" while December is being edited.
- AC8 (R5): Given Read was created in November, then Habits lists it, December habits has it in "Not tracked", and
  "+" makes it December's last column.
- AC9 (R5): Given Read was removed from November with 3 checkmarks and no other month had it, then Habits says
  "Last tracked in November", not "Never tracked".
- AC10 (R11): Given Walk was never ticked and is tracked in November and December, when it is deleted on
  either month's habits screen, then it is gone from both months and from Habits, and Undo puts it back in both. Given it
  was ticked once in any month, then there is no Delete, and the rules reject it.
- AC11 (R13): Given Read exists and isn't tracked in November, when "read " is typed on November habits, then
  Create is disabled and Track is offered. Track adds it to November with its checkmarks, and no second habit is
  made. Given Read is tracked in November, then only the error shows.
- AC12 (R12): Given data from 005 with an archived Yoga that has September checkmarks, when the app is updated,
  then Yoga is in the normal list on Habits, because September tracks it, and in "Not tracked" of December.
  September looks the same as before, and December's columns are unchanged.
- AC13 (R12): Given data from 005 where October shows Yoga only because of its checkmarks, when the app is
  updated, then October still shows Yoga, and November's columns are unchanged. When Yoga is then removed from
  October, then it stays removed after the app is started again.
- AC14 (R10): Given no habits, when the app starts, then Month opens on December with "Create your first habit".
  When "Water" is created and the sheet is closed, then December shows Water's column.
- AC15 (R16): Manual check. The sheet's title and message name the month on screen, for the current month, a past
  month, and a month of last year.
- AC16 (R2, R3, R5): Manual check, and a search of the app's texts: Habits has no button and no ⋯ menu, and no
  text says "archive" or "restore". "Archived (N)" is the only exception.
- AC21 (R7): Given only December tracks Read, when "−" is tapped on it, then it is under "Archived (1)" on Habits and
  in "Not tracked" on December habits. When Undo or "+" is tapped, then it is back in its place in the normal list
  and the Archived section is gone. This is the same with and without checkmarks, and after saving and loading.
- AC22 (R7): Given November and December track Read, when it is removed from December, then it isn't archived. When
  it is also removed from November, then it is.
- AC17 (R6): The app's name is وقل اعملوا under the icon, in the phone's app settings and in the list of recent
  apps, on an English and on an Arabic phone.
- AC18 (R14, R15): Manual check on a device: the icon with a round and a square mask, at the smallest icon size,
  and as a themed icon; the start screen in the light and the dark theme; the empty month in both themes and at the
  largest font size. There is no box around the logo, and no part of the lettering is missing or mirrored.
- AC19 (R1–R16): Manual check on a device: Arabic (mirrored), the dark theme, the largest font size on a 360 dp wide
  screen, and TalkBack ("More options for Read", "Stop tracking Read in November"). The logo reads "وقل اعملوا".
- AC20 (R15): Updating from 005 keeps all habits and checkmarks, and replaces the installed app instead of adding
  a second one.

- AC23 (R17): Given December tracks Water and Read and only Water is ticked today, then the banner shows Water as ticked
  and Read as not ticked. When Read is ticked in today's row, then it shows both as ticked, in the same order.
  Ticking yesterday changes nothing in the banner.
- AC24 (R17): Manual check on a device: tapping a box in the banner does nothing. There is no count and no progress bar.
  Today's row is in view when Month opens. Check it with one habit, with more than six, and with a 40-character
  name, in the dark theme, at the largest font size and with TalkBack.

These earlier criteria no longer hold as written, and their tests change or go: 003 AC1 (the start screen), AC9 to
AC12, AC16 to AC19, AC21 and AC25 (archiving and restoring), AC22 to AC24 (removed habits that come back); 004 AC6,
AC15 and AC21 (the tiles); 005 AC2, AC4, AC5, AC7 and AC17, and the end of 005 AC19 (the disabled Archive).

## Edge cases
- **The month changes while December habits is open:** as today, it moves on to January, also with the sheet open:
  the title changes, and Create uses the month that is current when it is tapped. A past month that is being
  edited stays.
- **A habit is created in November by someone who wants it in December too:** it is in "Not tracked" there,
  one tap away. If November is last month and December has already started, December doesn't get it by itself.
- **"−" is tapped on a habit with checkmarks by mistake:** Undo, or "+" later. Nothing is lost.
- **Midnight with the app open:** the banner moves on to the new day with nothing ticked, and so does the tinted row.
- **A habit's column is off screen:** the banner still shows it. To tick it, scroll the grid sideways.
- **A past month, or a month without habits:** there is no banner, as today.
- **The last habit of a past month is removed:** the month shows its empty text, although checkmarks are kept.
- **Unticking a habit's last checkmark in a past month:** its column stays (004 R13), and the ⋯ menu offers Delete if
  it has no checkmark in any other month.
- **Delete is tapped after the habit was ticked meanwhile:** it is decided when Delete is tapped, as today.
- **Two habits with the same name in older data:** both are listed, with their own subtitle. "+" on one whose
  name is also tracked in that month first asks for a new name, with the sheet that Restore used until now. Its title
  is "Track with a new name" and its button is Track. Nothing changes until a free name is saved. Both can be renamed at any time.
- **Typing a name that two older habits share:** the one that was tracked most recently is offered (003 R17). If the
  month on screen already tracks one of them, only the error shows, so a month never gets the name twice.
- **Create or Track is tapped twice quickly:** one habit, tracked once.
- **The app is killed right after Create:** the habit and its tracking are saved together (005 R2).
- **Many habits over the years:** "Not tracked" and the list on Habits keep growing, because a habit that any
  past month tracks isn't archived. See Q3.
- **A typing mistake that is removed with "−" instead of deleted:** it is archived. Delete is still in its ⋯ menu
  on <Month> habits.
- **Every habit is archived:** Habits shows its empty text and "Archived (N)" under it. Month's button is "Track
  habits for <month>", because there are habits to track.
- **A long month name, with the year, or a large font:** the sheet's title takes a second line. ✕ stays on screen.
- **A 40-character name in a row with ⋯ and "−":** the name wraps, and both buttons keep their 48 dp.
- **No habits at all, and a past month is being edited:** "Create your first habit" opens the sheet for that month.
- **Phones older than Android 12:** they get the same start screen. Phones older than Android 13 have no themed icon.
- **A launcher that cuts long names:** وقل اعملوا has 10 characters, which fits under an icon.
- **The device clock moved back** (002 review F6): no longer a problem, because a tracked habit is never archived.

## Out of scope
- A page for one habit with its history over several months. A row on Habits stays reserved for it (003).
- Deleting a habit that has checkmarks.
- Putting habits away, searching or sorting them.
- Translating the app into Arabic. Only the name is in Arabic; the texts stay as they are.
- Setting up a month before it starts.
- Changing the app's technical id (`com.example.habittracker`). Google Play doesn't accept "com.example", so it
  must change before publishing there, and the phone then treats it as a new app.

## Open questions
None.

Closed:

- Q1 (R6): Is the name **وقل اعملوا**, with the alef at the end? **Yes.**
- Q2 (R8, R9): May "−" hide checkmarks from a **past** month? **Yes.** They are kept, and "+" brings them back.
  This ends the rule of 003 and 004 that a past month never hides its history.
- Q3 (R7): Does "unlinked from all months" include **past** months? **Yes.** A habit that was tracked last year and
  then stopped isn't archived, unless it is also removed from each of those months.
- Q4: Which release? **v1.3**, a new one.
- Q5 (R15): Should the app take the logo's darker green? **No, the logo may change instead.** It takes the app's
  green.

## Decisions
- **The month is where habits are managed** (R1, R2). This reverses 003's "managing and choosing are separate
  screens". A habit is wanted because of a month, so that is where people look for it.
- **Habits stays as an overview** (R5). It has little to do for now, but it is the place for each habit's history
  later, and it answers "what did I ever track?".
- **Archived is worked out, not set** (R3, R7). It follows from the months that track a habit, so it is always
  right, and there is nothing to archive or restore by hand. The archived state that earlier versions stored no
  longer decides anything; the app only has to keep reading that data.
- **Archived habits stay in "Not tracked"** (R7). Otherwise there would be no way to use them again, which R5 asks
  for.
- **The first habit is created on Month** (R10). With no habits, <Month> habits would be two empty sections.
  This is the only place outside it where the sheet opens.
- **An existing name offers the habit, not an error** (R13). In a monthly flow, typing "Read" again for a new
  month is the normal thing to do, not a mistake.
- **The logo follows the app's colours** (R15), not the other way round. No screen has to change for it, and the
  app looks the same to people who already use it.
- **The emblem alone is the icon** (R14). The full logo is about as wide as it is high, but its vowel marks
  would be thinner than one pixel at icon size.
- **One place to tick** (R17). Today could be ticked in the card and in the grid, which are close together on the same
  screen. Now the banner answers "what have I done today?" and the grid is where it changes. The cost is a smaller
  target for the daily tick: a checkbox in a row instead of a tile.
- **Data:** habits, months and checkmarks are stored as before. Only the one-time step of R12 is new, and the app
  must remember that it was done. It does so with the number of the data format, which is now 3. The data is
  saved in that format as soon as the updated app has read it, so the step also isn't repeated if nothing is changed.

## Review
Build of 15 December 2026, on `feat/006-decouple-global-habits`. R1 to R17 are built, from this spec and the canvas's
006 page. Nothing has been seen on a device yet.

- **Unit tested:** AC1 to AC14 and AC21 to AC23, plus the edge cases for older data with a name twice, the month
  changing with the sheet open, and midnight in the banner. All 159 tests pass. They cover the rules, the stored data
  and the view models, **not the screens**: that the buttons, menus, sheets, banner and logo are drawn as designed is
  not tested.
- **Do the tests notice mistakes?** 17 deliberate mistakes were put in the code one at a time. Each made at least one
  test fail.
- **AC16:** a search of the app's texts finds "archive" only in "Archived (N)", and "restore" nowhere. The rest of it
  needs a device.
- **Not checked yet:** AC15, AC17 to AC20 and AC24, which need a device. Look first at:
  - the icon and the start screen, also on a phone older than Android 12, which uses a drawing of our own;
  - today's row being in view at the largest font size;
  - updating from 005 (AC20), on a copy of real data.
- **Going back to an older version** after the update isn't possible with the same data: 005 can't read format 3.
- **Earlier tests changed or removed** as listed under the acceptance criteria.
- **Android lint:** no errors, 15 warnings. The warning about the missing app icon is gone. Three are new, about the
  size and detail of the logo drawings. They are kept: the lettering is traced exactly (R15), and the logo shows in one
  place only. The others are about newer versions and plurals.
