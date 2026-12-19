# 009 — Design changes after the new identity

Status: in progress (branch `feat/009-design-changes`)
Release: [v1.4](v1.4.md)
Changes: 008 R18 (the lock loses its word), R20 (the + moves to the top bar), R23 (Month is no longer a card),
R24 (no mark in Month's top bar), R11 (no gold in snackbars), the logo and icon of 008 R2, R3, R14 to R16, 002's
two tabs (a third tab, Settings) and 002's column order (habits can be reordered, R20 to R25). It also fixes D1 to D4 of the
[designer's review of 008](reviews/009-review-claude-senior-designer.md).

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "009 · Design changes": ten
screens. The logo there is drawn from the vectors in `design/logo-bina/`, with five stones.

## Problem
The app UI doesn't resonate yet as a productivity app, it looks premium and nice, the colors are good
but the month designs have boarders like a school notebook. It needs to be less limited and more open.
The logo looks nice but when it's displayed in a small image the squares are many which makes it hard to read.
The logo was designed not keeping in mind it will be displayed small.
We have dark and white designs but there is nowhere to toggle between them, with only 2 screens and future
needs it makes sense to make a settings page and add the theme switch there.
lots of users have 5 habits so we need the month page to show all 5 without having to scroll horizontaly, but
the + sign is big and takes precious space.

**User feedback (after the PM wrote the above):** people put their habits in order of priority, and want to rearrange
them. Today a month's columns are in the order the habits were added (002), and nothing can change it.

The designer adds:
- **The numbers today.** On a 360 dp phone Month shows two and a half habits: the date column takes 84 dp (the
  lock and "Day"), the + 52 dp, each habit at least 72 dp, and the card 32 dp of margins. Five habits need about
  60 dp each, so the space has to come from the date column, the + and the margins together.
- **The card's border, the line under every day and the 20 dp corners** draw a box around every part of the
  month. Each line is fine; together they make the grid look ruled like a notebook.
- **The arch has nine shapes.** At 24 dp, in the top bars and on the widget, each block is 2 to 3 dp and they
  blur into a smudge.

## Requirements (PM)
- R1: Support no scrolling for 5 habits by resizing the page and changing the position or size of the + button
  if necessary, aligning with the best design principles.
- R2: Remove the borders from the month page and do the design changes to make the page look structured. You can
  use lines but not full notebook style borders; use the best design principles that align with a productivity app.
- R3: Reduce the number of squares in the logo while keeping its personality and elegance, so it is readable when
  it appears in a small size, and add the word "بناء" with elegant Arabic letters. Adjust the word and squares
  within the square where the logo appears so all elements are well placed. Apply the new logo in all places
  where it's present.
- R4: Add a home page, for now empty but add a theme toggle in it that could be migrated later to a different
  place. (The Problem calls it a settings page; it is one, see Q1.)
- U1 (users): Rearrange the habits, from the month view and from the month's habits screen (user feedback). The design's
  answer is R20 to R25.

## The design
The designer's answers to R1 to R4 (R5 to R16), and the fixes from the review of 008 (R17 to R19).

### Month: five habits, open and structured (R1, R2)
- R5: **Five habits fit on a 360 dp phone without scrolling sideways.** The space comes from four places:
  - **The margins** go from 16 dp plus the card's border to 12 dp on each side.
  - **The date column** becomes 44 dp: the weekday above the day's number ("Tue" in 11 sp moss over "15" in
    16 sp ink), instead of "Tue 15" on one line. The word "Day" in the header goes; the dates say what they are.
  - **The + leaves the grid** for the top bar (R7).
  - **Habit columns** share the rest equally: about 58 dp each on a 360 dp phone with five habits, 64 dp on a
    390 dp phone. A box is still 22 dp inside a 48 dp tap area.
  - **With six habits or more,** the columns keep 58 dp at least and scroll sideways, with the date column pinned,
    as in 008 R20. With fewer than five they share the width, up to 96 dp each.
- R6: **Names in the header are 12 sp, on up to two lines,** then "…"; the percentage is under them in 11 sp moss.
  TalkBack reads the whole name. At the largest font sizes, the minimum width wins and the grid scrolls sideways
  (edge cases).
- R7: **The + is in the top bar,** at its end, as a 40 dp round sage button with a + in emerald (dark: #1F3D2F with
  mint), inside a 48 dp tap area. It opens <Month> habits, as the + of 008 R20 did; tapping a habit's name still
  opens the same page at that habit. In a locked past month it shows the snackbar of R18. TalkBack reads "Add or
  remove December habits".
  - It moves rather than shrinks: below 36 dp a round button stops looking like one, and the top bar has had a free
    end since 008 R20. It is where most apps put "add".
  - When the title doesn't fit beside it (a narrow phone or a large font), the title shortens to the month's
    short name, "Dec 2026", as in 008 before R20.
- R8: **The lock stays in the header's first cell,** above the dates, as an icon without a word, in a 48 dp tap area.
  Everything else about it stays (008 R18, R22).
- R9: **No card and no borders.** Month's grid sits on the screen's own parchment, not on a paper card: no outline,
  no rounded corners, no line under every day. Structure comes from alignment and three quiet lines:
  - **A line under the header** (1 dp, Line #E3DAC7, dark #2A3D33), which stays in place while the days scroll.
  - **A line between weeks,** before every Monday (1 dp, #E8E0CF, dark #2A3D33), so the month reads in weeks, like
    a calendar. Days within a week have no line; 48 dp rows and the columns keep them in order.
  - **No vertical lines.** The columns are held by the boxes, which line up.
- R10: **Today is a soft sage band with rounded ends** (12 dp), 4 dp in from the screen's edges, instead of a
  full-width row. It is the one shape on the screen, so the eye lands on today first.
- R11: **Days still to come stay shorter (44 dp) and faint** (date #736E60, dark #7F8C84: 4.5:1 or more); locked days keep their moss dates and grey outlines
  (008 R18).

### The logo (R3)
- R12: **The PM's arch, in five stones instead of seven.** The logo of 008 stays as it is, with fewer, larger stones
  so it reads when small (the PM chose this after two redesigns that changed too much):
  - **The two cornerstones stay exactly as they are:** the smallest stones, a little crooked and off the arch's line,
    at its left foot. Small, imperfect habits are what everything rests on, so they are literally the cornerstones.
  - **One green stone replaces the two** that rose from them. It is bigger than either, and smaller than the keystone,
    so the stones still grow towards the top.
  - **The gold keystone** stays at the top, a little larger (outer radius 500 instead of 484 in the logo's drawing).
  - **The next stone stays,** outlined in gold with a pale fill, as in 008: about to be built.
  - **The right pier goes.** With it the arch ends past the keystone, unfinished, as a habit always is.
  - Gaps between stones are wider, so at 24 dp each stone is a separate shape. Colours are those of 008's logo.
- R13: **The word بناء is the traced Kufic lettering of 008,** unchanged, under the arch (Q3). It is not retyped in a
  font (006 R15, 008 R2).
- R14: **Two versions, by size:**

  | Version | Where | Contents |
  |---------|-------|----------|
  | **Full logo** | Month before the first habit, Settings (R16), the start screen, the launcher icon | Arch and word |
  | **Mark** | The top bars of Habits and a month's habits (R15), the widget's title, notifications, themed icons, anything under 40 dp | Arch only |

  - **The icon** (008 R14) holds the full logo, about two thirds of the visible icon's width, centred on the logo's optical
    centre, inside Android's 66 dp safe area. Under 40 dp, as in the launcher's smallest sizes and the themed icon,
    it uses the mark only.
  - **Everywhere the old logo shows,** the new one replaces it in the same release (008 R1's list), and
    `design/logo-bina/` gets the new vectors.
- R15: **The mark leaves Month's top bar only.** Month's top bar holds the + (R7), and Month is where people tick, so
  the end of its bar is for the action. Habits and a month's habits keep the mark at the end of their top bar, as in
  008 R24, now the new arch. Settings shows the full logo (R16).

### Settings (R4)
- R16: **A third tab, Settings,** after Month and Habits, with a gear icon. Its page has:
  - The top bar "Settings".
  - **Appearance → Theme:** three choices in one segmented button, **System**, **Light** and **Dark**. System
    follows the phone and is the default. The choice applies at once, without a restart, and is kept after the app
    is closed.
  - At the bottom, the full logo (R14) centred, with the app's version in moss under it ("Version 1.4"): the one
    place in the app where the whole logo, with its word, always shows.
  - Nothing else for now: no empty sections or placeholders for later.
  - A tab rather than a gear in a top bar: Month's top bar has no room left (R7), a tab is in the same place on
    every screen, and settings will grow. When it does, the page can move (R4) without changing anything else.

### Rearranging habits (U1, user feedback)
- R20: **Each month has its own order.** The order of a month's habits is the order of Month's columns, of the
  "Tracked in <Month>" list on <Month> habits, and of the widget's tiles for the current month (007 R2). Changing it in
  one place changes all three at once. Months stay independent (004 R11): reordering December doesn't change
  November. A new month starts with the order of the month before it, as it starts with its habits (002 R9).
- R21: **On Month, a long press on a habit's name picks its column up.** The whole column lifts: its header and its
  boxes get a sage tint, the header a soft shadow, and the phone gives a short vibration. Dragging left or right moves
  it; the other columns slide aside to show where it will land. Letting go drops it there, and the new order is saved
  at once.
  - A tap on the name still opens <Month> habits at that habit (008 R20); only a long press lifts it.
  - With more habits than fit (R5), dragging near the card's edge scrolls the columns.
  - Ticks never move with a drag: they belong to the habit, so they travel with its column.
- R22: **On <Month> habits, every tracked habit has a handle** (six dots, in moss) at the start of its row, in a 48 dp
  tap area. Pressing the handle, or a long press anywhere on the row, lifts the row: it rises on a paper card with a
  soft shadow, and the rows around it slide to make room. Dropping it saves the order. The handle shows only when two
  or more habits are tracked. "Not tracked" habits have no order and no handle.
- R23: **Reordering without dragging.** The row's ⋯ menu has **Move up** and **Move down** (disabled at the ends), for
  people who can't drag precisely. TalkBack offers the same as actions on the row ("Move up", "Move down") and on each
  Month column header ("Move left", "Move right"), and announces the new place: "Read, moved to 2 of 5".
- R24: **A past month is reordered only while older days are unlocked,** like adding and removing its habits (008 R20,
  R22). Locked, a long press on a name, the handle and the menu items show the snackbar of R18. The current month can
  always be reordered.
- R25: **No Undo is needed.** Reordering loses nothing: dragging it back restores the order. There is no snackbar.
  - In right-to-left languages the columns and "left/right" are mirrored: "Move left" moves a column towards the
    start of the row in reading order, and TalkBack says "Move earlier" and "Move later" there instead.

### Fixes from the review of 008 (D1 to D4)
- R17: **Percentages count only finished days** (005 R6, review D1). On the 15th, they count the 1st to the 14th;
  ticking today doesn't change them. On the 1st they show "–".
- R18: **One locked snackbar, naming the month** (review D3). A locked box, the + or a name in a locked past month
  shows "November is locked" with **Unlock**. In the current month, a locked box shows "Older days are locked"
  with **Unlock**, as before.
- R19: **No gold in snackbars** (review D2, D4). The action on a snackbar (Unlock, Undo) is mint #8CC5A6 on the dark
  bar in the light theme, and emerald on the light bar in the dark theme: gold stays only for what is done
  (008 R11). The scheme's `inversePrimary` becomes #8CC5A6 in the light theme.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `009 ACn - …`.

- AC1 (R5, R6): Given five habits on a 360 dp phone at the default font size, then all five columns are fully in
  view and the grid doesn't scroll sideways. Given six, it scrolls sideways and the date column stays in place.
- AC2 (R7): Given the current month, then the top bar ends with the + and tapping it opens December habits. Given a
  locked past month, tapping it shows "November is locked" with Unlock and opens nothing.
- AC3 (R8): The header's first cell has the lock and no text; TalkBack reads "Unlock older days" or "Lock older days".
- AC4 (R9, R10): Manual check: Month has no card, no outline and no line between days of the same week; there is a
  line under the header and one before every Monday; today is a rounded sage band. In both themes.
- AC5 (R12 to R14): Manual check on a device: the icon with a round and a square mask, at the smallest launcher size
  and as a themed icon; the mark on the widget at 2 × 2 and 4 × 2. The five stones, the two cornerstones included, can be told apart at 24 dp. The
  word is traced, not typed.
- AC6 (R15): Month's top bar has the + and no mark; Habits and a month's habits end with the new mark.
- AC7 (R16): Given the Settings tab, when Dark is chosen, then every screen turns dark at once, and stays dark after
  the app is restarted. System follows the phone's setting. A new install starts on System.
- AC8 (R17): Given the 15th, when a habit is ticked today, then its percentage doesn't change.
- AC9 (R18): Given a locked past month, when a box, the + or a name is tapped, then the snackbar says "<Month> is
  locked". Given the current month, a locked box shows "Older days are locked".
- AC10 (R19): No snackbar text or action uses a gold colour, in either theme.
- AC11 (R1 to R19): All tests of 001 to 008 pass, except those that name a changed text, colour or layout.

- AC12 (R20, R21): Given December with Drink water, Read, Walk, when Walk is dragged before Read on Month, then Month
  shows Drink water, Walk, Read, <Month> habits and the widget list them in that order, and November's order is
  unchanged. The order is kept after the app is restarted.
- AC13 (R22): Given December habits with two tracked habits or more, then each tracked row has a handle; with one, none.
  Dragging a row changes Month's columns to match.
- AC14 (R23): The ⋯ menu's Move up is disabled on the first tracked habit and Move down on the last; TalkBack's Move
  left and Move right on Month do the same as dragging.
- AC15 (R24): Given a locked past month, a long press on a name or the handle moves nothing and shows "<Month> is
  locked"; unlocked, it moves the habit.
- AC16 (R20): Given a new month, its habits start in the order of the month before.

## Edge cases
- **Large font sizes:** at 200 % a name needs more than 58 dp; the columns keep their minimum width and the grid
  scrolls sideways even with five habits. The title shortens before the + leaves the top bar.
- **Long names:** two lines, then "…"; the full name is on <Month> habits and read by TalkBack.
- **Arabic (right to left):** the grid, the + and the tabs are mirrored; the logo isn't (006 R15). The word بناء
  reads naturally in both directions.
- **A month that starts on a Monday:** no line above its first day; the line only separates weeks.
- **Theme and the widget:** the widget follows the phone's theme, as in 007 R11, not the app's choice, because
  Android draws it outside the app. The start screen is deep green in both themes (008 R15).
- **Changing the theme while older days are unlocked:** they stay unlocked; switching tabs doesn't end it (008 R22).
- **Phones before Android 12:** the start screen and the widget preview picture of their own must change too
  (008 edge cases).

- **A habit added to a month** goes to the end of its order; a habit tracked again goes to the end too.
- **Dragging while a snackbar shows:** the snackbar stays; dropping doesn't dismiss it.
- **One habit:** nothing to reorder; no handle, and a long press on its name does nothing.

## Out of scope
- Other settings (notifications, language, backup, reminders).
- Reordering the Habits tab, which stays in creation order (002 R16), and sorting by anything (name, percentage).
- Taking colours from the wallpaper (Material You).
- Changing the palette (008) beyond R19.
- A home or dashboard screen with summaries.
- A typeface of our own for the app's text (008 R17): only the logo's word is drawn.

## Open questions
None open. Answered:
- Q1 (PM): **"Home page" or "settings page"?** A Settings tab (R16), approved as drawn.
- Q2 (PM): **May the mark leave the top bars?** Only Month's (R15): there it gives way to the +; the other screens
  keep it.
- Q3 (PM): **Which lettering for بناء?** Kufic (R13).
- Q4: Which release? Not decided in this spec.

## Decisions
- **The + moves, it doesn't shrink** (R7). A round button smaller than 36 dp stops looking like one, and the top
  bar's end is free since 008 R20.
- **Stacked dates** (R5). The weekday and number on two lines save 40 dp, the most of any single change, and read
  like a calendar.
- **Weeks, not days, are divided** (R9). One line a week gives the month a rhythm with a quarter of the lines; the
  aligned boxes keep the columns without vertical lines.
- **Five stones: keep the cornerstones and the next stone, merge the greens, drop the pier** (R12). The cornerstones
  carry the logo's story and the outlined stone its "not yet", so both stay; two green stones become one, and the
  pier, the second outlined shape, goes. Leaving the pier and dropping the next stone was tried: it left a hole at the
  top right.
- **Kufic for the word** (R13). Its square strokes are the blocks in letters, and it survives small sizes better
  than a script with fine contrast.
- **Settings is a tab** (R16). It needs no room in a top bar and has a fixed place to grow into.

- **The order belongs to the month** (R20). Months are independent everywhere else (004 R11); a priority that changed in
  December shouldn't rewrite November's history. Copying it into the next month keeps people from redoing it.
- **Long press on Month, a handle on <Month> habits** (R21, R22). On Month a tap already opens the habit and boxes are
  for ticking, so only a long press on the header can lift a column without new controls. On the list there is room
  for a handle, the usual sign that rows can be moved.
- **Move up and Move down in the menu** (R23). Dragging alone would leave out people who can't hold and drag.

## Notes for the engineer
- Remove the card around Month's grid (`surfaceContainerLowest` background, outline and corners of 008 R23) and
  the divider under each day; add the header divider and the week divider of R9.
- The date column's two lines: weekday `labelSmall` in `onSurfaceVariant`, day number `titleMedium` in `onSurface`.
- The theme choice is a small saved preference (System, Light, Dark), read before the first frame so the app
  doesn't flash the wrong theme.
- Texts: `settings` ("Settings"), `theme` ("Theme"), `theme_system` ("System"), `theme_light` ("Light"),
  `theme_dark` ("Dark"), `version` ("Version %1$s"), `month_locked` ("%1$s is locked"). Remove the `day` header
  text.
- The new logo files will be in `design/logo-bina/` under the same names (008 Notes); generate the drawables the
  same way.
- The month's order is new data: a position for each habit in each month, set to the end when a habit is added to the
  month, and copied with the habits when a new month starts. Existing months take the order they show today (the
  order habits were added), so nothing moves after the update.
- Texts: `move_up` ("Move up"), `move_down` ("Move down"), `move_left` ("Move left"), `move_right` ("Move right"),
  `move_earlier` ("Move earlier"), `move_later` ("Move later"), `moved_to` ("%1$s, moved to %2$d of %3$d"),
  `reorder_handle` ("Reorder %1$s").

## Review
Build of 19 December 2026, on `feat/009-design-changes`, from this spec, the canvas's 009 page and the new vectors
in `design/logo-bina/`. Nothing has been seen on a device yet.

- **Unit tested:** AC1 (the column widths: five fit at 360 dp, six scroll, fewer share up to 96 dp), AC3, AC6, AC7,
  AC8, AC9, AC10, AC12 to AC16, and R12 and R14 (every logo, icon and mark is drawn from the designer's vectors; the
  themed icon is the arch alone). 208 tests pass. They cover the rules, the order, the theme choice, colours and
  texts, **not how the screens look or how a drag feels**.
- **Do the tests notice mistakes?** 17 deliberate mistakes in moving a habit, when Month and the habits page allow it,
  the column widths, the theme choice and the + were tried one at a time. 16 were caught at once; the one that
  wasn't (the habits page ignoring the unlock) has a test now, which catches it.
- **After the first try on a phone** (see [the engineer's review](reviews/009-review-claude-engineer.md), E1, E2
  and E10): holding a name now lifts the column at once, the habits list scrolls while a row is dragged, and the
  logo follows the theme chosen in Settings instead of the phone's. 209 tests pass.
- **Android lint:** no errors, and no new warning.
- **Not checked yet:** AC2 and AC4 as screens, AC5, and how dragging feels (R21, R22): they need a device. Look first
  at Month with five habits on a 360 dp phone, dragging a column and a row, the icon with a round and a square mask,
  the start screen, and Settings switching to Dark.
- **AC11:** the tests of 001 to 008 pass. One changed, because 009 changes it: "the top bar's mark shows on Month"
  (008 R24) is now "Month's top bar ends with the +" (R7, R15). Two identity tests follow the new logo: the widget's
  mark has one soft tint instead of two, as the green pier is gone.
- **Review of 008:** D1 needed no change in the build, which already counted finished days only (005 R6); AC8 now
  tests it. D2 and D3 are fixed (R18, R19). D4 is the canvas's.

**For the designer:**
- **The date of a day still to come** was #7A7566, 4.5:1 on 008's paper card. On the parchment it is 4.1:1, below
  R5, so the build uses #736E60 (4.6:1). The canvas's #9A9383 is 2.7:1. The dark theme's #7F8C84 passes (5.0:1).
  *Designer: keep #736E60; R11 now says so (release review, V1).*
- **The line between weeks** follows the spec, #EFE8DA (dark #22342B). The canvas draws #E8E0CF (dark #2A3D33), a
  touch stronger; say if the build should take those.
  *Designer: take the canvas's #E8E0CF and #2A3D33; R9 now says so (release review, V2).*

Where the build differs from the spec and the canvas:

- **The launcher icon under 40 dp** can't switch to the arch alone: Android draws one foreground at every size. The
  themed icon is the arch alone (R14).
- **Settings shows the app's own version,** which is still 1.1 in the build, not "1.4" as drawn. Raising it is part of
  releasing.
- **Settings has the canvas's line under Theme** ("Follows your phone. Your phone is light now.", and one for Light
  and Dark), which the spec's texts don't list.
- **<Month> habits keeps its line about checkmarks** under the canvas's new line about the order, which shows only
  when the habits can be reordered.
- **A moved column's tint in the dark theme** is #18302A; the canvas draws only the light one (#E9F1EB).
- **A long press on a name in a locked past month** shows "<Month> is locked" (R24). Its habits page can't be opened
  locked, so its handle and menu items only show that snackbar if it ever is.
- **The widget** follows the phone's theme, as the edge cases say, and its tiles follow the month's order (R20).
- **The status and navigation bar icons** follow the theme chosen in Settings, not the phone's.

