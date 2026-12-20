# 008 — New identity

Status: done (ef773cc), released with [v1.4](v1.4.md)
Release: v1.3
Changes: 006 R6, R14 and R15 (the name, the logo and where it shows: now also every screen's top bar, R24), 007 R2, R8 and R11 (the widget's colours),
the palette of 002 R8 that every screen uses, 004 R5 and R10 (a lock for older days instead of the Edit row, one
unlock for every month), 004 R6 and 003's top bar icon (a + in the grid's header instead), 007 R12 (the widget's
name and description) and 006 R17 (the Today banner is removed)

Design: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "008 · New identity". The logo
and icon as vectors are in `design/logo-bina/`.

## Problem
- **The app looks like it was put together from parts.** The screens use one green (002), the widget a deeper
  green with gold (007), and the icon a third look (006). Each part is fine on its own; side by side they feel
  like different apps.
- **It has no personality.** Warm paper and one green is calm, but forgettable. People should recognise the app
  at a glance, on the home screen and inside, and feel that keeping a habit is something worth celebrating.
- The identity is spread over many places that were made at different times (002, 006, 007). Changing it in
  some of them and not others would leave the app looking like two apps.

## The identity
The engineer and the PM set the scope (R1 to R8); the designer chose the identity below, answered Q1 to Q5, and
added R9 to R24. The PM asked for R22 and a more defined Month (R23).

**Name: بناء ("building").** A habit is built the way a wall is: one block a day.

**Logo:** an arch of blocks over the name. It starts as a trail of small squares and grows block by block to a gold
keystone; the last two blocks are still outlined, waiting to be built. Filled means done, outlined means not yet:
the same idea as a ticked and an open tile in the app.

**One rule for colour: green builds, gold marks what is built.**
- **Emerald** is for everything people can do: buttons, the selected tab, a box to tick, links.
- **Gold** is only for what is done: a ticked day, a ticked tile, the keystone of the logo. Nothing else is gold,
  so gold always means "done".
- Everything else is quiet: warm parchment and paper, green-black ink, moss for quiet text. Colour shows only
  where it means something.

### Palette

| Name | Light | Dark | Used for |
|------|-------|------|----------|
| Emerald | #1F4A36 | #8CC5A6 | Buttons, the selected tab's icon, boxes to tick, links |
| Gold | #DDB45A → #C0913A, edge #8F6822 | #E0B85E | A ticked box in the grid; the check on it is #2B1F07 (dark: #22180A) |
| Sage | #DCE9DF | #1F3D2F | Today's row in the grid, the selected tab's pill |
| Parchment | #F6F2E9 | #0F1B16 | Background of every screen |
| Paper | #FFFDF8 | #15241D | Cards, sheets, the grid |
| Quiet tile | #EFE9DC | #1C2D25 | A tile not ticked yet, a disabled button |
| Line | #E3DAC7 | #2A3D33 | Dividers and card borders |
| Ink | #18241E | #ECE5D3 | Text |
| Moss | #59645D | #A7B1A9 | Quiet text, hints, "not done yet" |
| Terracotta | #A63D2A | #E8907A | Errors |
| Deep green | #1F4A36, icon #2A5E47 → #1A3D2D | the same | The icon's background and the start screen |

The widget keeps the colours of 007 R11: they are the same green and gold, at full strength (Q4).

## Where the identity shows today
For the designer and the engineer: every place that has to change, or be checked, so that nothing is missed.

| Place | What it shows today | Made in | What it shows after 008 |
|-------|---------------------|---------|-------------------------|
| The name under the icon, in settings and in recent apps | وقل اعملوا | 006 R6 | بناء (R9) |
| The icon on the phone | The emblem in gold #C69941 and green #2F6B4F on #F6F5F0, and a one-colour version for themed icons | 006 R14, R15 | The arch on deep green; one colour for themed icons (R14) |
| The start screen | The emblem in the middle of the app's background (#F7F5F0, dark #1A1917) | 006 R14 | The arch on deep green, in both themes (R15) |
| Month, before the first habit | The whole logo, 200 dp wide | 006 R10, R14 | The new logo, the same size |
| Every screen | The palette: green #2F6B4F (dark #8CC5A6) for buttons, checkmarks and the selected tab; warm paper backgrounds; soft green #DCEBE1 for what is done | 002 R8 | The palette above (R10 to R13) |
| The Today banner | Soft green tiles for done, neutral tiles for not done yet | 006 R17 | Removed (R21) |
| The Today widget | The logo's green gradient with a gold glow, gold tiles for done, the emblem in gold and cream | 007 R2, R8, R11 | The same, with the new mark, larger, at the end of its title (R16) |
| Every screen's top bar | Nothing | — | The mark at its end (R24) |
| The widget list | "Today", "Tick today's habits from your home screen", a live preview, and a picture for phones before Android 12 | 007 R12 | "Today's habits", "Tick off your habits in one tap", redrawn (R19) |
| The status bar | Light or dark to match the background | 006 R14 | The same |
| The logo files | `design/logo/` (vectors) and `logo-gemini.jpeg` (the original) | 006 R15 | `design/logo-bina/` replaces `design/logo/` |

## Requirements
- R1: **One identity everywhere.** The new logo, colours and name replace the old ones in every place in the table
  above, in the same release. No screen, icon or widget keeps the old identity.
- R2: **The new logo is delivered as vectors** with a transparent background, like `design/logo/`: the whole logo
  for light and dark, and the mark that the icon uses. Lettering in it is traced, never retyped in a font (006 R15).
- R3: **The icon still works on every phone.** The mark fits Android's safe area (66 of 108 dp), so no mask cuts it.
  It is clear at the smallest icon size, and has a one-colour version for themed icons.
- R4: **The palette has a light and a dark theme**, and keeps the roles the screens rely on today: one main colour
  for buttons, checkmarks and the selected tab, a soft colour for what is done, a quiet one for what isn't, a
  background, cards, and an error colour.
- R5: **Readable everywhere.** Text has a contrast of at least 4.5:1 against its background, and checkmarks, icons
  and outlines at least 3:1, in both themes. This includes the widget on its own background.
- R6: **Done still looks done.** A habit ticked today is recognised at a glance in the grid and the widget, in
  both themes. Done and not done differ by more than their colour (the check stays), for people who
  don't see colours well.
- R7: **Nothing else changes.** Layouts, texts, behaviour and the saved data stay the same, except for the two
  text of R19 and the changes to Month of R18 and R20 to R23. People who update keep
  all their habits and checkmarks, and the update replaces the installed app.
- R8: **Updating is seamless.** The new icon and name show as soon as the update is installed. Widgets already on
  the home screen take the new look without being placed again.

### The designer's requirements
- R9: **The name is بناء** under the icon, in settings, in recent apps and in the logo. It is the same in every
  language: it is a name, not a word to translate.
- R10: **Emerald is for what can be done.** Buttons, the selected tab, a box that can be ticked and links are
  emerald; text on emerald is paper. Nothing that can't be tapped is emerald, except the logo.
- R11: **Gold is only for what is done.**
  - **In the grid,** a ticked box is filled gold with a dark check and a thin darker edge, so it stands out on
    paper and on today's sage row alike. An open box is an emerald outline, as before; a locked future day a
    faint line.
  - **In the widget,** ticked tiles are gold, as in 007.
  - No other element is gold. Even the snackbar's "Undo" uses the light gold only because it sits on a dark bar.
- R12: **The dark theme is a deep green-black, not grey,** so the app at night feels like the widget. Gold stays
  gold; emerald turns to a soft mint, so buttons and boxes to tick stay easy to see.
- R13: **Quiet screens stay quiet.** Habits, a month's habits and the sheets use parchment, paper, ink and moss,
  with emerald only on buttons and the selected tab. Colour shows only where it means something.
- R14: **The icon is the arch on deep green**, a soft gradient from #2A5E47 to #1A3D2D, with the arch in its dark
  colours: light greens and gold. Next to the widget on a home screen, the two look like one family. Themed icons
  use the arch in one colour, tinted by the phone.
- R15: **The start screen is deep green in both themes,** with the arch in the middle, so the app always opens
  with the same moment.
- R16: **The widget keeps its look** (007 R2, R8, R11): it is the identity at its loudest, and the app's screens are
  the same palette, quieter. Only its emblem changes to the new arch:
  - **The mark at the end of the title row,** 26 dp high (about 41 dp wide), in its dark colours, 2 dp in from the
    tiles' edge. The old emblem was drawn inside an icon's frame, so its padding made the arch tiny; the mark is
    drawn edge to edge.
  - **Its two "not yet" blocks are softly tinted** (#50704C for the gold one, #3D7159 for the green one) instead of
    the dark fills of the in-app dark logo, which turn muddy on the widget's green. Outlined and see-through, they
    echo the widget's own untouched tiles.
  - It stays decorative and part of the title's tap (007 R9).
- R17: **The typeface stays the phone's own.** The identity comes from the logo and the colours; a font of our own
  would add weight and download size for little gain, and would not cover the phone's Arabic as well.
- R18: **Older days have a lock, not a button.** The row above the grid with **Full edit**, **Edit** and "The last
  3 days can be edited" is gone (004 R5). Instead:
  - **Locked days** are the ones that can't be ticked without unlocking: in the current month every day before the
    last three (004 R4), in a past month every day. Their date is moss and their open boxes a grey outline
    (#948B7A, dark #627268); ticked boxes stay gold. Days still to come keep their faint line and never open (004 R7).
  - **A lock sits before "Day"** in the grid's header, in a 48 dp tap area. Tapping it unlocks.
  - **Tapping a locked box** ticks nothing and shows a snackbar "Older days are locked" with **Unlock**.
  - **While unlocked,** the lock is open and emerald, older days look like any day that can be ticked, and a bar
    right above the tabs says "Editing older days" with **Done**. Done, or the open lock, locks again.
  - TalkBack reads "Unlock older days" and "Lock older days", and announces "Editing older days" when the bar shows.
  - The lock is where people find out: when an old box doesn't respond, the snackbar says why and how. A whole row
    for a rare action, with a label that hid what it changed, is no longer needed.
- R19: **The widget says what it is.** In the widget list, people choosing a widget don't know the app's name yet,
  so the widget's name and description say "habits":
  - Name: **Today's habits** (was "Today").
  - Description: **Tick off your habits in one tap** (was "Tick today's habits from your home screen").
  The title inside the widget stays "Today · Sat 19": on the home screen the habit tiles already say what it is,
  and the title has to fit at 2 × 2.
- R20: **A + in the grid's header manages the month's habits.** The sliders icon leaves the top bar (003, 004 R6).
  - At the end of the header row, after the last habit, is a round sage button with a **+** in emerald (dark:
    #1F3D2F with mint), 36 dp inside a 48 dp tap area. It opens <Month> habits for the month shown, where habits
    are created, added, removed with "−" and renamed, as before (003, 006). TalkBack reads "Add or remove December
    habits".
  - **Tapping a habit's name** opens the same page with that habit scrolled into view and its row tinted sage with
    an emerald bar at its start for about 2 seconds, then fading, so its "−" and ⋯ are at hand. TalkBack reads "Read, habit. Opens December habits". The names get no underline; nothing is
    lost if someone never finds this, because the + reaches the same page.
  - In a past month, the + and the names work while older days are unlocked (R22), as editing did (004 R6).
    Locked, they show the same snackbar as a locked box. They are always shown, so the header never changes shape.
  - **With more habits than fit,** the habit columns scroll sideways as before (001 R15, 72 dp at least each), and
    the + stays pinned at the card's end, like the date column at its start, behind a 1 dp line. The cut-off column
    at the edge shows there is more. On a 360 dp phone, two and a half habits show.
  - The top bar now holds only the month and its arrows, so the title never has to shorten.
- R21: **No Today banner.** Month goes from the top bar straight to the grid's card (R23). This
  ends 006 R17's banner; the rest of 006 R17 stays: today's row is tinted, in view when Month opens, and is where
  today is ticked.
  - Since 006 the banner only repeated today's row, and the widget now answers "how is today going?" on the home
    screen. The banner's place, about 100 dp, now shows two more days of the month.
- R24: **The mark sits at the end of every screen's top bar.** The arch without the word, 24 dp high (about 38 dp
  wide), at the end of the top bar of Month, Habits and a month's habits, 16 dp from the screen's edge so it lines
  up with the cards below. Light colours in the light theme, dark colours in the dark theme. In right-to-left it
  sits at the left end; the drawing itself isn't mirrored (006 R15).
  - **It isn't a button** and TalkBack skips it: the app's name would be noise on every screen.
  - **Not on** Month before the first habit, which already shows the whole logo, the start screen, which is the
    arch, or sheets and dialogs, which sit over a screen that already has it.
  - **Why the end, and why only the arch:** the start of the bar holds the back arrow or the month's arrows, and
    since R20 the end is free on every screen. The word at 24 dp would be too small to read; the arch is what people
    recognise, from the icon and the widget.
  - This widens 006 R14's "few places": the identity now carries the whole app, so the mark is a quiet signature
    on every screen. At 24 dp it never competes with the title.
- R22: **One unlock for every month.** Unlocking opens older days in all months, not only the one shown. While
  unlocked, the bar of R18 shows on every month and the lock is open in every header. It ends with Done or the
  open lock, and when the app is closed; opening another month no longer ends it (this changes 004 R10). It isn't
  saved, as before.
  - Fixing history often spans the end of a month (a forgotten week from the 28th to the 3rd). One unlock covers
    it, and the bar, always on screen, makes it hard to forget that older days are open.
- R23: **The grid is a card.** Month's grid sits on a paper card with a 1 dp line border and 20 dp corners, 16 dp
  from the screen's edges, ending above the tabs (and above the bar while unlocked). Its days scroll inside it.
  - **The header is part of the card:** the lock and "Day", each habit's name with its percentage, and the +,
    divided from the days by a line.
  - **Days** are 50 dp rows divided by a faint line (#EFE8DA, dark #22342B); days still to come are 44 dp. Today's
    row is sage from edge to edge of the card. Boxes are 22 dp with 7 dp corners.
  - Before, the grid floated on the background with its header apart; the card gives the month a clear shape,
    like the widget's card, and puts every control for the month inside it.

## Acceptance criteria
Tests go in `app/src/test/java/com/example/habittracker/`, named `008 ACn - …`.

- AC1 (R5): Every pair of text and background colour in the palette and the widget, in the light and
  dark theme, has a contrast of at least 4.5:1; checkmarks, icons and outlines at least 3:1.
- AC2 (R1): A search of the app's resources and code finds none of the old identity's colours (#2F6B4F, #C69941,
  #DCEBE1, #F7F5F0, #1A1917 and the others in the old table) unless the new palette keeps them on purpose
  (#1F4A36, #8CC5A6 and the widget's colours are kept).
- AC3 (R7): All tests of 001 to 007 pass without changes, except where they name a colour.
- AC4 (R1 to R3, R8, R9, R14, R15): Manual check on a device, against the canvas: the icon with a round and a
  square mask, at the smallest size and as a themed icon; the name under the icon and in recent apps; the start
  screen; Month before the first habit; the widget and its preview in the widget list; all in the light and dark
  theme.
- AC5 (R4 to R6, R10 to R13): Manual check on a device: every screen in both themes, with a grey-scale display
  (Android's colour correction), and with the largest font size. Gold shows only on what is done.
- AC6 (R7, R8): Manual check: updating from the previous version keeps every habit and checkmark, replaces the
  installed app, and changes a widget that is already on the home screen.
- AC7 (R18): Given December 15 and older days locked, when a box of December 10 is tapped, then nothing is
  ticked and "Older days are locked" shows with Unlock. When Unlock is tapped, then the box of December 10 can be
  ticked and "Editing older days" shows with Done. When Done is tapped, then December 10 is locked again. The
  boxes of December 13 to 15 can be ticked while locked; December 16 never.
- AC8 (R19): The widget's name is "Today's habits" and its description "Tick off your habits in one tap".
- AC9 (R20): Given December, when + is tapped, then December habits opens; when the name "Read" is tapped, then
  December habits opens with Read in view. Given November and older days locked, when + is tapped, then November
  habits doesn't open and the snackbar of AC7 shows. Month's top bar has no button besides the arrows.
- AC10 (R20, R21, R23): Month shows no Today banner, and today's row is in view when Month opens. Manual check on
  a 360 dp phone at the largest font, with 6 habits: the habit columns scroll sideways, the date column and the +
  stay in place, and boxes keep a 48 dp tap area. Given October has no habits, then its card says "October had no
  habits".
- AC11 (R22): Given December and older days unlocked, when November is opened, then November's older days can be
  ticked and the bar shows. When the app is closed and opened again, then older days are locked.
- AC12 (R24, R16): Manual check on a device: the mark at the end of the top bar of Month, Habits and a month's
  habits, in both themes and in Arabic; not on Month before the first habit; TalkBack doesn't stop on it. The
  widget's mark at the end of its title, its "not yet" blocks tinted, not dark.

Contrast of the palette, for AC1 (designer's check):

| Pair | Light | Dark |
|------|-------|------|
| Ink on parchment / on paper | 14.4 / 15.8 | 14.1 / 12.8 |
| Moss on paper / on a quiet tile | 6.1 / 5.1 | 7.3 / 6.6 |
| Paper on emerald (button text) | 9.9 | 8.3 (dark text on mint) |
| Emerald on paper (open box, link) | 9.9 | 8.2 |
| Dark check on gold | 5.6 to 8.3 | 9.3 |
| Gold box's edge on paper / on sage | 5.0 / 4.0 | 8.6 / 6.3 |
| Terracotta on parchment | 5.7 | 7.3 |
| Outline on parchment | 3.7 | 5.0 |
| Locked box outline on paper | 3.3 | 3.2 |
| Snackbar text / Unlock on its bar | 14.4 / 8.4 | 12.8 / 8.0 |

## Edge cases
- **A launcher that caches icons:** the new icon may show only after the launcher refreshes. Nothing to do in the app.
- **A widget already on the home screen:** it is redrawn with the new emblem when the update is installed (R8).
- **Themed icons (Android 13 and later):** they use the one-colour mark, tinted by the phone.
- **Arabic:** the logo isn't mirrored, as before (006 R15). The name بناء reads the same in every language.
- **Phones before Android 12:** they use the start screen and the widget picture of their own (006 R14, 007 R12),
  which must change too.
- **A month without habits:** the current month shows the first-habit screen (006 R10), with no card. A past
  month without habits shows the card's header with only the lock, "Day" and the +, and in the card a quiet lock
  with "October had no habits" and "To add some, unlock older days with the lock, then tap +." Once unlocked, the
  second line is "Tap + to add some."
- **Unlocked, then a new day starts** (past midnight): nothing changes; it stays unlocked until Done or the app is
  closed.
- **A day with everything ticked:** the row is all gold. It is meant to feel like a small reward, not like a warning.

## Out of scope
- Changing layouts, texts or behaviour beyond Month (R18, R20 to R23) and the two texts of R19.
- Translating the app.
- The app's technical id (`com.example.habittracker`); see 006, Out of scope.
- Taking colours from the wallpaper (Material You).
- Animated icons or start screens.
- A typeface of our own (R17).

## Open questions
- Q1: **What is the new logo, and who makes it?** Designer: the arch of blocks with بناء, chosen by the PM from
  four drafts and redrawn by the designer in the new palette, with the "not yet" blocks tinted instead of white.
  Vectors in `design/logo-bina/`; the lettering is traced from the chosen draft (R2).
- Q2: **Does the name change too?** Designer: yes, to **بناء**, the name in the chosen logo (R9). Four letters, so it
  fits under an icon easily.
- Q3: **What are the new colours?** Designer: the logo's green and gold, as in the widget the PM liked, made into
  one palette for the whole app (The identity, R10 to R13).
- Q4: **Does the widget keep its own colours?** Designer: yes. It already is this palette at full strength; the
  screens take the same colours, quieter (R16).
- Q5: **Does the typeface change?** Designer: no (R17).
- Q6: Which release? **v1.3.**

## Decisions
- **Green builds, gold marks what is built** (R10, R11). Two colours with two jobs are easy to learn and give the
  app its look: emerald says "you can do this", gold says "you did it".
- **Gold only for done** (R11). If gold showed anywhere else, it would stop meaning "done".
- **A gold box with a darker edge** (R11). Plain gold on paper is too light to see its edge (2.5:1); the thin edge
  keeps the bright gold of the logo and the widget and still passes 3:1 everywhere.
- **Green-black at night** (R12). A neutral grey made the dark theme feel like any other app; the deep green ties
  it to the widget and the icon.
- **Put each action on what it changes** (R18, R20, senior designer's proposal). "Manage" in the top bar and
  "Full edit" in a row of its own were two controls for one idea, in two styles, with verbs that didn't say what
  they changed. Habits are the columns, so they are managed from the header; days are the rows, so they are
  unlocked from the "Day" header and from the boxes themselves. An earlier draft made Manage a sage pill; it fixed
  the look, not the split.
- **+, not ± or a second "−"** (R20). Removing is about one habit, so it belongs on that habit: its name opens the
  page with its "−". A "−" in the header would need a second step to choose which habit, and "±" reads as a maths
  sign. One + leads to the one page that does both.
- **Reuse <Month> habits, no new sheet** (R20). The page already has rename, remove, create and 004 R12's rule for
  ticked habits; a small sheet would repeat part of it with fewer rules.
- **One unlock for all months** (R22, PM). Fixing history isn't limited to one month; the persistent bar keeps it
  safe.
- **A lock, not a mode name** (R18). "Edit" and "Full edit" named a mode; a lock shows a state, the same in every
  month, and explains itself when a box doesn't respond.
- **The banner goes** (R21). Two places for one piece of information made Month heavier; the grid's today row and
  the widget each do the job better.
- **Deep green icon and start screen** (R14, R15). The logo's arch on cream was too pale among other icons; on deep
  green it is bold and matches the widget, so the app is recognised before it opens.

## Notes for the engineer
- The palette is in `ui/theme/Theme.kt` (light and dark schemes). Colours used outside Compose (start screen,
  icon background, logo, widget) are in `res/values/colors.xml` and `res/values-night/colors.xml`.
- The scheme's roles, so every screen picks the palette up without changes to its layout:

  | Role | Light | Dark |
  |------|-------|------|
  | primary / onPrimary | #1F4A36 / #FFFDF8 | #8CC5A6 / #0E2419 |
  | primaryContainer / on | #DCE9DF / #1F4A36 | #1F3D2F / #CDE8D7 |
  | secondary / onSecondary | #33735A / #FFFDF8 | #6FA98A / #0E2419 |
  | tertiary / onTertiary (gold, done) | #C0913A / #2B1F07 | #E0B85E / #22180A |
  | background, surface / on | #F6F2E9 / #18241E | #0F1B16 / #ECE5D3 |
  | surfaceVariant / on | #E7E0D0 / #59645D | #25382F / #A7B1A9 |
  | surfaceContainerLowest, surfaceContainer | #FFFDF8 | #15241D |
  | surfaceContainerLow | #FBF8F1 | #13201A |
  | surfaceContainerHigh | #EFE9DC | #1C2D25 |
  | surfaceContainerHighest | #E7E0D0 | #25382F |
  | outline / outlineVariant | #857D6C / #E3DAC7 | #7F8C84 / #2A3D33 |
  | inverseSurface / inverseOnSurface / inversePrimary | #1F2B25 / #F1EBDD / #E4BF6A | #ECE5D3 / #1C2A23 / #1F4A36 |
  | error / onError | #A63D2A / #FFFDF8 | #E8907A / #3D0F06 |
  | errorContainer / on | #F6DED6 / #5A1A0E | #6B2414 / #F8D9CF |

- The grid's ticked box moves from `primary` to the gold: a vertical gradient #DDB45A → #C0913A with a 1 dp edge
  #8F6822 and the check in `onTertiary` (dark: flat #E0B85E).
- The vector drawables `ic_launcher_foreground`, `ic_launcher_monochrome`, `emblem`, `logo` and `widget_emblem` were
  generated from `design/logo/*.svg` by a script. Generate the new ones the same way, from `design/logo-bina/`:
  `logo-light.svg`, `logo-dark.svg`, `mark-light.svg`, `mark-dark.svg`, `icon-foreground.svg` and
  `icon-foreground-dark.svg` (the icon uses the dark one, on deep green). The one-colour icon is the dark mark in
  a single colour.
- The top bar's mark (R24) is a new drawable `mark`, from `mark-light.svg`, with a `drawable-night` version from
  `mark-dark.svg`; `contentDescription = null`. The widget's emblem (R16) is `mark-dark.svg` with its two "not yet"
  colours #3A3A24 and #21402F (fill and stroke) replaced by #50704C and #3D7159.
- The icon's background is the gradient #2A5E47 → #1A3D2D; the start screen's background is #1F4A36 in both
  themes, with `icon-foreground-dark` as its icon.
- The widget-list picture `drawable-nodpi/widget_preview_image.png` was drawn by a script too, and has to be redrawn.
- Texts (R18 to R20): remove `last_days_editable`, the Edit / Full edit / "Editing <month>" texts and the
  icon's "Track habits for %1$s". Add "Older days are locked", "Unlock", "Editing older days", "Unlock older days",
  "Lock older days", "Add or remove %1$s habits", "%1$s, habit. Opens %2$s habits", "%1$s had no habits",
  "To add some, unlock older days with the lock, then tap +." and "Tap + to add some." `widget_name` becomes
  "Today's habits" and `widget_description` "Tick off your habits in one tap".
- R22's unlock is app-wide state that isn't saved: it lives as long as the process, like 004 R10's editing did,
  but no longer resets when the month changes. The domain rule of 004 (only open days can be ticked) now asks
  "is it unlocked" instead of "is this month being edited".
- A widget picks up new colours by itself on the next redraw, which happens when the app starts after the update.

## Review
Build of 19 December 2026, on `feat/008-new-identity`, from this spec, the canvas's 008 page and `design/logo-bina/`.
Nothing has been seen on a device yet.

- **Unit tested:** AC1, AC2, AC7, AC8, AC9 and AC11, the name (R9), and that the logo's colours are the designer's.
  AC10 only in part: what Month shows for a past month without habits. For R24 and R16: the top bar's mark is the
  light arch and the dark one at night, 38 × 24 dp; it shows on Month except before the first habit; the widget's
  mark is the dark arch with the two soft tints, 41 × 26 dp, at the end of every widget title, 2 dp in. All 187 tests
  pass. They cover colours,
  texts and what the lock and the + allow, **not how the screens look**.
- **Do the tests notice mistakes?** 11 deliberate mistakes in the lock, the +, the unlock for every month and when
  Month shows the mark were tried one at a time. Each made at least one test fail.
- **Android lint:** no errors, and no new warning except one: Android's own start screen needs its 288 dp arch,
  which lint finds large.
- **Not checked yet:** AC4, AC5, AC6, AC12 and the manual part of AC10, which need a device. Look first at the icon in
  a round and a square mask and as a themed icon, the start screen, the grid's card on a 360 dp phone with 6
  habits, and the bar and the snackbar in the dark theme.
- **AC3:** the tests of 001 to 007 pass. Some had to change, only where 008 changes what they check: 004 AC14
  (opening another month now keeps older days unlocked, R22), "a month being edited stays on screen when the next
  one starts" (unlocking isn't for one month any more), the Today banner's tests, which now read today's row
  (R21), and the names of the calls that unlock and lock.

**For the designer:**
- **One contrast below R5, in the widget:** in the light theme, the name on a tile that isn't ticked is 3.8:1 at
  the light corner of the widget's green (#33735A), and 6.2:1 at its dark end. These are 007's colours, which R16
  keeps, so they are unchanged. Even full cream there would be 4.4:1. Every other pair passes in both themes. The
  AC1 test lists this one pair as known, and will say so when it is fixed.

Where the build differs from the spec and the canvas:

- **Start screen on Android 12 and later:** the arch is drawn at 90 %, because Android shows that start screen's
  icon in a circle that would just touch the corners of the arch's outer blocks.
- **Themed icon:** every block is filled in the one colour, as on the canvas, so the "not yet" blocks aren't
  outlined there.
- **The widget-list picture** for phones before Android 12 isn't redrawn: it shows "Today" and three tiles, and
  none of that changes. The widget list's name and line come from the new texts.
- **The line before the +** shows in the header only, and only when the habits scroll sideways.
- **The bar "Editing older days"** shows on Month only, not on a month's habits page, which has its own Create
  button there.
- **A day still to come** has its date in #7A7566 (dark: #7F8C84), as on the canvas, not in the outline colour,
  which would be below 4.5:1 for text.
- **TalkBack** reads a habit's name as "Read, habit. Opens December habits", with its percentage as its state.
- **The current month with habits but none tracked** keeps 003 R13's message and its button "Track habits for
  December", without the card: the spec doesn't change it.
- **`design/logo/`** is removed: `design/logo-bina/` replaces it.
- **The mark's 16 dp from the edge (R24)** is measured from the screen's edge to the arch: Habits and a month's
  habits get 12 dp on top of the 4 dp their top bar keeps, Month 8 dp on top of the 8 dp of its row. On Month, the
  month and its arrows keep to the start, and a long month in a large font wraps before it reaches the mark.
- **The widget's title** now ends 2 dp in from the tiles' edge instead of 4 dp, so the mark lines up with them (R16).

