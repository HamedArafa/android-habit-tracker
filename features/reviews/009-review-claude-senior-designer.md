# Review: 008 — New identity, Month's new controls (designs), input for 009

Reviewer: Claude (senior designer)
Date: 2026-12-19
For: feature 009 (not started yet); this review is its starting input
Feature reviewed: [008 — New identity](../008-new-identity.md), R18 to R24 (the lock, the +, the grid card, the
mark in the top bar)
Reviewed version: design canvas version `1797677457-b39e`; spec and build at commit `ef773cc` on
`feat/008-new-identity`
Designs: [design canvas](https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj), page "008 · New identity",
screens 1 to 13 and their notes

**Verdict:** keep the direction. Month's controls now sit on what they change: the habits are the columns,
so the + and the names manage them; the days are the rows, so the lock opens them. Four findings should be
fixed in 009 (D1 to D4); two are things to watch (D5, D6).

**Background:** product wasn't happy with Month's **Manage** pill and **Full edit** row. They were two controls for
"change this month", in two places and two styles, with labels that didn't say what they changed, and the Full edit
row took a 48 dp row for a rare action. The proposal was to manage habits from the grid's header and to open older
days with a lock. The designer drew it as R18, R20, R22, R23 and R24.

When you work on a finding, update its Status here: `Open`, `Fixed (commit)`, `Accepted (why)` or
`Deferred (to where)`.

| #  | Finding                                                         | About         | Priority     | Status |
|----|-----------------------------------------------------------------|---------------|--------------|--------|
| D1 | Month's percentages count today, against 005 R6                 | Designs/build | Before release | Fixed (the build already followed 005 R6; 009 AC8 tests it) |
| D2 | The snackbar's Unlock is gold in the light theme                | Designs/spec  | Before release | Fixed (009 R19, branch `feat/009-design-changes`) |
| D3 | Tapping + in a locked past month says "Older days are locked"   | Designs/spec  | Before release | Fixed (009 R18, branch `feat/009-design-changes`) |
| D4 | Note 3 says Unlock is emerald; screen 2 draws it gold           | Designs       | Small        | Open |
| D5 | The mark puts gold on every screen                              | Spec (R24)    | Watch        | Open |
| D6 | Tapping a habit's name has no visual hint                       | Spec (R20)    | Watch        | Open |

## What works
- **The grid as a card (R23).** The lock, the names and the + sit inside one shape, like the widget's card. The
  month has a clear frame, and every control for it is inside.
- **A name opens December habits at that habit (R20).** Better than the sheet the proposal had: no new screen, and
  "−" and ⋯ are at hand.
- **The + stays pinned while the columns scroll (screen 7).** Six habits on a 360 dp phone work, which was the
  proposal's main risk.
- **The empty past month says what to do (screen 6).** "Unlock older days with the lock, then tap +" means no one
  gets stuck.
- **One unlock for every month (R22).** It fits the real case, a forgotten week from the 28th to the 3rd, and the bar
  that stays on screen keeps it from being forgotten.
- **The top bar holds only the month (R20).** The title no longer has to shorten.

## D1: Month's percentages count today, against 005 R6
**What happens:** on screens 2 and 3 (December, today the 15th), each habit's percentage is ticks from the 1st to
the 15th divided by 15. Ticking today changes it.
**Expected:** 005 R6 counts only finished days: the 1st to the 14th, divided by 14. "Ticking today doesn't change
it" (canvas page 005, note 6).
**Why it matters:** the engineer builds from the canvas. Check that the build at `ef773cc` still follows 005 R6, and
redraw both screens.

## D2: The snackbar's Unlock is gold in the light theme
**What happens:** in the light theme, the snackbar "Older days are locked" draws **Unlock** in light gold (#E4BF6A,
the scheme's `inversePrimary`). In the dark theme it is emerald.
**Expected:** the identity's one rule is "gold is only for what is done" (R11). Unlock is an action, the opposite of
done. R11 makes an exception for the snackbar because it sits on a dark bar; mint, the dark theme's emerald,
reads just as well there.
**Proposal:** `inversePrimary` becomes mint #8CC5A6 in the light theme, the R11 exception is removed, and
"Undo" in every snackbar follows. Check the contrast of mint on #1F2B25 (at least 4.5:1).

## D3: Tapping + in a locked past month says "Older days are locked"
**What happens:** R20 shows the same snackbar for a locked box and for the + or a name in a locked past month.
**Expected:** whoever taps + wants to change the month's habits, not its days, so "Older days" doesn't answer them.
**Proposal:** one text for both, naming the month: "November is locked" with **Unlock**. In the current month,
where the + always works, a locked box keeps "Older days are locked".

## D4: Note 3 says Unlock is emerald; screen 2 draws it gold
Note 3 ("The same, at night") describes Unlock in emerald, which is right for the dark screen it sits under, but
screen 2 in the light theme draws it gold. Fixing D2 makes them agree; update the note's wording with it.

## D5: The mark puts gold on every screen
R24 puts the arch, with its gold keystone, at the end of every top bar. At 24 dp it is quiet and tasteful, but it is
the only gold on screens where nothing is done, and it is always on screen. Over time this can soften what gold
means. Keep it if product likes it; if the colour rule starts to blur, this is the first thing to remove or to
draw in one colour.

## D6: Tapping a habit's name has no visual hint
R20 leaves the names without an underline on purpose, because the + reaches the same page. That is acceptable, but
it hasn't been tried with people. Check it in the first usability test: do people tap a name to rename or remove a
habit? If not, a one-time hint the first time a month has two habits is enough.

## For 009
- Fix D1 to D4 on the canvas and in the spec of 009; D1, D2 and D3 also need small changes in the build.
- Decide D5 with product.
- Plan the usability check of D6.
