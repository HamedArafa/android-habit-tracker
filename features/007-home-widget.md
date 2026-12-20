# 007 — Today widget

Status: done (02d135c)
Release: v1.3
Changes: 006 R17 and its decision "One place to tick" (today can also be ticked on the home screen)

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "007 · Today widget": the widget to try,
its sizes, many habits, the empty states, the dark theme and Arabic, and the widget list.

## Problem
- **Ticking takes too many steps.** To tick a habit, people unlock the phone, find the app, open it, wait for
  Month and find today's row. Most days that is all they open the app for.
- **The day's habits are out of sight.** Habits are easy to forget when nothing reminds people of them. The home
  screen is where they look many times a day.

## Requirements
The senior engineer wrote the behaviour and the PM checked it; it is unchanged. The designer changed how the
widget looks and how it fits on the home screen: it is **the Today banner of 006 R17, made tappable**, with tiles
instead of a list of checkboxes (R1, R2, R4, R10, R11), a picture in the empty states (R8), and no setup step (R14).

**Why tiles.** One picture of "today" everywhere: the banner in the app and the widget on the home screen have the
same tiles in the same order, so nothing new has to be learnt. A row of gold tiles answers "am I done?" at a glance, without a count
(Q1). And tiles use the space better: at its first size the widget shows six habits without scrolling, where a
list shows two.

### What it shows
- R1: **A home screen widget called "Today"** shows one tile per habit that the current month tracks, in its
  column order. Above them is the title "Today · Sat 19", the same as the banner (006 R17).
- R2: **The widget wears the logo's two colours.** The widget is the logo's deep green, with a faint gold glow in
  its top corner, and the title in cream. **Ticked today:** the tile turns gold, with a check and the name in dark
  brown. **Not ticked yet:** a see-through tile with only the name in cream and a thin cream outline, which says
  it can be tapped. Tiles never move and all have the same size, so ticking one changes its colour and nothing
  else (002 R16).
- R3: **It always shows the current day.** At midnight it moves on to the new day with nothing ticked. When a
  month starts, it shows that month's habits, which a new month carries over (004 R11). It isn't affected by a
  past month being edited in the app.

### Ticking
- R4: **Tapping a tile ticks or unticks that habit for today.** Every tile is at least 48 dp high, and tiles are
  8 dp apart so that a tap lands on one tile only. The tile changes at once. There is no Undo: tapping again
  unticks it.
- R5: **Only today.** Yesterday and earlier are corrected in the app, as before (004 R4 and R5). The widget follows
  the same rules as the grid: it can tick a habit only if the current month tracks it.
- R6: **The widget and the app always agree.** A tick in the widget shows in Month's grid and banner at once,
  also when the app is open. A tick, a new habit, a rename or a removal in the app shows in the widget at once.
- R7: **A tick is kept.** It is saved like a tick in the app, also if the phone or the app is closed right after
  it. If it can't be saved, the tile goes back to not ticked, and the app shows its banner "Couldn't save your
  latest change" (001) the next time it is opened.

### Other states
- R8: **When there is nothing to tick,** the whole widget is one button. It shows the app's emblem in gold and
  cream (006 R14, `design/logo/`), centred above one line that says why, and opens the app to fix it:

  | Situation | The widget says | Tapping it opens |
  |-----------|-----------------|------------------|
  | No habits at all | "Create your first habit" | Month, with "Create your first habit" (006 R10) |
  | Habits, but the current month tracks none | "Track habits for December" | December habits |
  | The saved data can't be read | "Open وقل اعملوا to see your habits" | Month, with its error and Retry |

  At 2 × 2 the emblem is left out when the line needs the room.
- R9: **The title opens the app** on Month, at the current month. The app's emblem sits small at the end of the
  title line, so it is clear which app the widget belongs to and where a tap on the title goes. The tap area is the
  whole title line, 48 dp high.

### Size and look
- R10: **Size.** The widget starts at **4 × 2** cells and can be resized from 2 × 2 to the whole screen. The
  number of tiles in a row follows the width, so that a tile is about 100 dp wide, with at least two in a row:

  | Width | Tiles in a row | At 2 cells high it shows |
  |-------|----------------|--------------------------|
  | 2 cells | 2 | 4 habits |
  | 3 cells | 2 | 4 habits |
  | 4 cells | 3 | 6 habits |
  | 5 cells | 4 | 8 habits |

  At 2 cells wide the tiles are narrower, so they have less space inside and names wrap sooner. More cells high
  show more rows: 4 × 4 shows fifteen habits. Tiles that don't fit scroll up and down inside the widget, under the title,
  which stays. At 2 cells wide the title shortens to "Sat 19".
- R11: **Look.** The colours of R2 are the logo's (006 R14): green #33735A to #1F4A36 for the widget, and gold
  #E4BF6A to #C99A3E for a ticked tile, both as soft gradients. In the dark theme the widget is a
  deeper green (#1A3A2D to #0E1F18) and the gold a little darker (#D6AF5C to #B88A36), so it doesn't glare at
  night. The widget doesn't take its colours from the wallpaper. Text on gold is #2B1F07 and text on green is
  #F6F1E4; every name has a contrast of at least 5:1, and 9:1 on the lightest gold. Names are centred, at most
  two lines, and end in "…" if they are longer. The corners follow the launcher's widget corners (16 dp where the
  launcher doesn't say).
- R12: **In the widget list** it shows the widget itself at 4 × 2 with "Drink water", "Read" and "Walk 30 min",
  the first two ticked, and the description "Tick today's habits from your home screen". Where the phone can't
  show a live preview, it shows a picture of the same.
- R13: **Arabic and TalkBack.** In Arabic the tiles are mirrored: the first habit is at the top right, and the
  check is to the right of the name. TalkBack reads each tile as a checkbox, with the words of the banner:
  "Read, not done yet", and after a tap "Read, done today".
- R14: **No setup.** The widget works as soon as it is placed on the home screen; there is no screen to choose
  anything first.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `007 ACn - …`. "Today" is Saturday 19 December
2026 unless it says otherwise.

- AC1 (R1, R2): Given December tracks Water, Read and Walk and only Read is ticked today, then the widget's tiles
  are Water, Read, Walk, with only Read ticked.
- AC2 (R4, R6): When Water is tapped in the widget, then Water is ticked today, Month shows it in the grid and the
  banner, and the tiles keep their order. When it is tapped again, then it isn't ticked any more.
- AC3 (R5): A tap from the widget can only change today. Given Water was removed from December just before the
  tap, then the tap changes nothing.
- AC4 (R6): When Read is ticked in Month's grid, renamed, or removed from December, then the widget shows that.
- AC5 (R3): Given Water is ticked at 23:59 on 31 December, when 1 January starts, then the widget shows January's
  habits, carried over from December, with none ticked, and its title says "Today · Fri 1".
- AC6 (R8): Given no habits, then the widget offers "Create your first habit". Given only archived habits, then it
  offers "Track habits for December".
- AC7 (R7): A tick from the widget is still there after the app is started again.
- AC8 (R10): Given the widget's width, then it puts 2, 2, 3 and 4 tiles in a row at 2, 3, 4 and 5 cells. Phones
  don't say how many cells a widget has, only how wide it is, so the test uses the widths of those cells on the
  canvas's phone (171, 260, 350 and 440 dp) and on the smallest common grid.
- AC9 (R8 to R14): Manual check on a device, against the canvas: each empty state and where it leads; the sizes
  2 × 2, 4 × 2 (six habits without scrolling) and 4 × 4 with 15 habits; a 40-character name; the dark theme; Arabic; TalkBack; the preview in the widget list; and that placing the widget asks nothing.
- AC10 (R4, R6): Manual check on a device: tapping quickly several times leaves the tile in the state of the last
  tap, and the app, open in the background, shows the same.

## Edge cases
- **Midnight while the phone is asleep:** the widget shows the new day when the screen is turned on, not yesterday.
- **The device clock or time zone changes:** the widget moves to the day of the new time.
- **A tap at 23:59:59 that is saved after midnight:** it counts for the day that was shown when it was tapped,
  which is yesterday, and that is allowed (004 R4).
- **A habit is deleted in the app while the widget shows it:** its tile goes, and the tiles after it move up one
  place. A tap that was already on its way changes nothing.
- **Many habits:** the tiles scroll inside the widget, and the title stays.
- **One habit:** one tile, as wide as a tile in a full row, at the start of the row; it doesn't stretch.
- **Two Today widgets on the home screen:** both show the same and change together.
- **The app was never opened after an update from 005:** the widget waits for the data to be read once, as the
  app does (006 R12).
- **A launcher that doesn't allow resizing:** the 4 × 2 size shows the title and six tiles, and scrolls.

## Out of scope
- Ticking another day than today.
- Creating, renaming or removing habits from the widget.
- Counts, percentages, streaks or a progress bar in the widget.
- Colours taken from the wallpaper.
- A layout for large font sizes. The widget is designed for the normal font size only.
- A widget per habit, a lock screen widget, and widgets for watches or cars.
- Reminders and notifications.

## Open questions
- Q1 (R1): Should the title show a count, such as "Today · 2 of 4"? 006 removed the count from the banner, but on
  the home screen a count may be the quickest answer to "am I done?". Proposal: **no**, to match the banner.
  Designer: **no.** With tiles, the answer is the colour: when every tile is gold, the day is done. A count
  would say the same thing twice.
- Q2 (R4): Should a tick ask for confirmation, or be delayed, because home screen taps happen by mistake?
  Proposal: **no.** Tapping again undoes it, and a mistake is visible right away. Designer: **no.** The 8 dp gaps
  between tiles (R4) keep mistakes rare, and a mistake is a whole tile changing colour, which is hard to miss.
- Q3: Which release? It needs the data of 006, so v1.3 or later. **v1.3**, with 008, which restyles it.

## Decisions
- **Today can be ticked in two places again** (R4). 006 left one place to tick inside the app, to avoid two
  targets on one screen. The widget is on another screen, and saves opening the app, which is its whole point.
- **Only today** (R5). Corrections are rarer and need the month around them, which the app shows.
- **The widget is the banner, made tappable** (R1, R2). Not a list of checkboxes: tiles are the picture of today
  the app already uses, show three times as many habits at the first size, and need no count. A tile that isn't
  ticked has an outline, which says it can be tapped.
- **Green and gold on the home screen** (R2, R11). The banner sits inside the app, next to the grid, and stays
  quiet. The widget sits among other apps and wallpapers, and has to be recognised at a glance: the logo's green
  and gold make it the app's own, and gold for "done" feels like a small reward. It stays the same on every
  phone and wallpaper.
- **No setup** (R14). There is nothing to choose: the widget always shows today and the current month.

## Notes for the engineer
- No new library is needed. Android's own widget support covers a scrolling grid of tappable tiles and sizes that
  follow the widget's width; Jetpack Glance would be a new dependency.
- The widget's ticks must go through the same rules and repository as the app's (`HabitRules.setCompleted`), so
  R5 to R7 hold.
- The colours are the widget's own, not the theme's (R11). A tile that isn't ticked is cream at 7 % over the
  green, with a 1 dp cream outline at 26 % (dark theme: 6 % and 20 %); its name is cream at 88 %. A ticked tile has
  a thin light line along its top edge (white at 35 %). The gradients can be drawables.
- **Changed after the build of 19 December** (see Review): the colours of R2, R8 and R11. Layout and behaviour are
  the same. Built in the second build.

## Review
### Second build, 19 December 2026
The designer's green and gold style (R2, R8, R11) is built, and a bug from the first test on a phone is fixed.

- **Bug: "Couldn't add widget" in the widget list.** The live preview couldn't be shown, because its layout held a
  view that widgets can't hold (a spacer). Adding the widget still worked, because the placed widget doesn't use
  that layout. Fixed, and a new test checks every widget layout, the preview included, for views that widgets can't
  show. The test fails with the old preview.
- **The new colours** are the canvas's, for the light and dark theme: the green gradient with the gold glow, gold
  tiles with their light top line, see-through tiles with the cream outline, and the emblem in gold and cream. The
  picture for phones before Android 12 is redrawn in the same colours.
- **Not like the canvas:**
  - the widget has no shadow of its own: the launcher draws widgets without one;
  - the gold glow is round, not oval. In Arabic it stays at the top right, as on the canvas.
- All 172 tests pass. Lint has no errors and no warning in the widget's code. Nothing has been seen on a phone yet.

### First build, 19 December 2026
Build of 19 December 2026, on `feat/007-home-widget`, from this spec and the canvas's 007 page. Nothing has been seen
on a device yet.

- **Unit tested:** AC1 to AC8, plus a tap just before midnight, the loading state, data that can't be read, and a
  save that fails. All 171 tests pass. They cover what the widget shows and what a tap does, **not how the widget
  looks or how a launcher draws it**.
- **Do the tests notice mistakes?** 8 deliberate mistakes in the widget's code were tried one at a time. Each made
  at least one test fail.
- **Android lint:** no errors, and no warning in the widget's code.
- **Not checked yet:** AC9 and AC10, which need a device. Look first at:
  - how a tap feels: Android redraws the tile after the tick is saved, usually within a fraction of a second;
  - midnight with the phone asleep, and the widget after the phone restarts;
  - the widget list on Android 12 and later (live preview) and before (picture).

Where the build differs from the spec and the canvas:

- **R7, a tick that can't be saved:** the tile doesn't go back. The widget shows what the app shows: the tick stays
  while the app is running, with the app's banner, and is gone after a restart. Undoing it in the widget alone would
  make the widget and the app disagree (R6).
- **R13, TalkBack:** each tile is read as a button with its state, "Read, not done yet", not as a checkbox. Widgets
  can only say that they are checkboxes from Android 12 on, and only with a different kind of tile.
- **Font weights:** a ticked name is medium and a name that isn't ticked is regular, one step lighter than on the
  canvas. Widgets can only use the phone's built-in fonts.
- **Tiles at 2 cells wide:** their inner space is 6 dp, the same as at other widths, and not 4 dp.
- **Width:** at most 5 tiles in a row on very wide widgets, such as on a tablet.
- **Previews:** both say "Today", without a date, because a preview can't know the date. The picture for phones
  before Android 12 has no emblem.
- **Opening the app** from the widget starts it afresh on Month, or on the month's habits. A sheet that was open in
  the app is closed.
- **Midnight:** the widget moves to the new day at once while the app runs. Otherwise an alarm moves it within a few
  minutes of midnight, waking the phone for a moment if it sleeps. A restart or an update of the app sets the alarm
  again. (Fixed in v1.5: the first alarm didn't wake the phone, and Android could hold it back for hours, so the
  widget showed the day before until the app was opened.)
