# 013 — The last month's percentage, a one-line readout, and no week lines

Status: done
Release: v1.6
Changes: 011 R13 (the percentage beside the name: the last month's, no longer the 12 months' total), 011 R14 (no
percentage beside the current month's dot), 011 R17's
TalkBack sentence, 011 R17 and 012 R43 (the readout when a month is touched), 009 R9 (the
line between weeks).

## Problem
Three things the TL found while using v1.6's build:

1. **The number beside the name isn't the one people look for.** On Insights, "12 months", "قراءة القرآن" shows
   94% beside its name while every month's point, the current month's included, says 100%. The 94% is the habit's
   total over the 12 months (011 R13). People read the number beside the name as how they are doing now, and compare
   it with the last point on the chart; a total over a year moves slowly, disagrees with that point, and looks like
   a mistake. The TL decided (2026-12-20) that it should be the last month's percentage.
2. **The readout hides the points it explains.** Touching or dragging along the year's chart shows a label with the
   month on one line and the percentage under it. The two-line box sits low and covers the points of the months around
   it, which are what the user is comparing.
3. **The lines between weeks on Month confuse.** 009 added a line before every Monday so the month would read in
   weeks. In use it doesn't: the lines look like they mean something (a goal, a break, a new period), and users ask
   what they are.

## Requirements

### The percentage beside the name: the last month's
- R1: **On "12 months", the percentage beside a habit's name is its last month's percentage,** percentage(habit) of
  011 R8 rule 2: the current month's, so far and without today (010 R17), when the habit is tracked this month;
  otherwise the last month that tracked it, all its days. It is the same number as that month's point on the chart
  and its readout, and the number the cards are already sorted by (011 R8). The 12 months' total is no longer shown
  on the card.
- R2: **Examples, on December 19:** Quran at 80% from March to October, 100% in November, and December so far 18 of
  18 days: 100% (its 12 months' total would have been lower). Walk at 90% in October, 60% in November, December so
  far 8 of 18: 44%. Meditate, last tracked in October, 27 of 30 days: 90%.
- R3: **No percentage yet:** a habit tracked this month, on the 1st and 2nd, shows "—" and "Percentage from Dec 3"
  under the name, as 011 R27 and R28 already do on January 1 and 2, even when the month before was 100%.
- R4: **TalkBack names the month the figure is for:** "Quran. December so far, 18 of 18 days, 100 percent." and
  "Meditate. October, 27 of 30 days, 90 percent." Swiping inside the chart still moves month by month (011 R17).
  The 12 months' total is not read.
- R5: **Everywhere the card appears,** the same: on a habit's page on "12 months" (011 R23, 012 R44). A habit with
  goals (012) keeps its line under the name ("4 rubʿ since Nov", 012 R40), which now sits under this month's figure.
  A habit joined from two (012 R12) counts each day of the month once, as its point does.

### The readout on the year's chart
- R6: **One line:** the month and the percentage side by side, in the TL's example "Sep 80%". With a goal (012 R43):
  "Sep · 2 rubʿ 80%"; the current month "Dec so far 44%"; a month not tracked "Jul not tracked". No days (as the TL
  decided for 012 on 2026-12-20); TalkBack still reads the days (R4). The designer sets the separator, weights and
  spacing.
- R7: **Above the plot, never over a point or a line.** The readout sits above the chart's plot, over the band above
  the 100% line (011 R14), so whatever month is touched, every point, dot, marker and goal line stays visible. The
  hairline on the touched month (011 R17) still runs down to its point. When a goal's label (012 R41a) or "100%" is in
  the band, the readout covers it while touching and it comes back on release.
- R8: **It stays inside the card.** Over the first and last months it moves inwards rather than being cut, as today.
  A line too long for the card (a long goal, 200 % font) shortens the goal with "…"; the month and the percentage are
  never cut.

### Month
- R9: **No lines between weeks.** Month draws no line before Mondays; the days are a plain list of 48 dp rows. The
  line under the header stays (009 R9), and so do today's band (009 R10) and everything else on Month.

## The design
*(Designer, 2026-12-20. Boards are numbered as on the canvas page "013 · Insights and Month fixes". Sizes in dp and
sp, colours by their palette name. The PM's R1 to R9 stand; the design continues from R10.)*

### The readout (boards 1 to 4)
- R10: **One pill, one line:** 24 dp tall at 100 % font (12 sp on a 16 sp line, 4 dp above and below), corners half
  its height, 10 dp at the sides; inverseSurface with inverseOnSurface text, as today. In order: the month (or "Dec so
  far"), then " · " and the goal when the month has one, then the percentage 8 dp after. Month and goal medium (500);
  the percentage bold (700) with tabular figures, so the number is what the eye lands on. "Sep 80%", "Sep · 2 rubʿ
  80%", "Dec so far 44%"; a month not tracked is "Jul not tracked", all medium, no number. *(R6)*
- R11: **Where it sits:** its top 2 dp under the top of the chart, its bottom 6 dp above the 100% line, so a 5 dp dot at
  100% (the current month's) stays clear. The space above the 100% line (goal labels and "100%") becomes the readout's
  height plus 8 dp, measured from the text: 32 dp at 100 % font, 48 dp at 200 %. A card with goal labels already has
  32 dp (16 + 16); a card without them grows by 16 dp. Touching never moves the plot. While touching, the readout
  covers "100%" and the goal labels; they come back on release. *(R7)*
- R12: **The hairline** (1 dp, onSurface at 50 %) runs from the readout's bottom to the touched point, or to the
  baseline's dash for a month not tracked. *(R7)*
- R13: **Across:** centred on the month, kept inside the chart's width, so over January and December it slides inwards
  and the hairline stays on the month. Too wide for the chart (a long goal, 200 % font): the goal ellipsizes; the
  month and the percentage are never cut. In Arabic it mirrors with the chart: the month on the right. *(R8)*

### The card's head (board 1)
- R14: **The figure names its month when it isn't this month's** *(Q4)*: a habit not tracked this month shows the
  month its figure is from before it, 13 sp medium, muted, on the figure's baseline: "Oct 90%". A habit tracked this
  month shows the number alone. TalkBack is R4's sentence, unchanged.
- R15: **The figure shows once** *(TL, 2026-12-20)*: the current month's gold dot has no percentage beside it on
  "12 months" (it was "44%", 011 R14), because the head's figure (R1) is the same number. The dot stays, 8 dp gold with
  its paper ring, and so does the month's ink label under the plot. On the 1st and 2nd the current month is still a
  dash (011 R15). Everywhere the card appears, the habit's page included (R5).

### Month
- R9 needs no board: the day rows lose the line before each Monday and nothing else changes.

## Acceptance criteria
- AC1 (R1, R2): Given December 19 and Quran at 80% from March to October, 100% in November and 18 of 18 days in
  December, when "12 months" is shown, then its card shows 100%, the same as December's point.
- AC2 (R1, R2): Given December 19 and Walk at 90% in October, 60% in November and 8 of 18 days in December, then its
  card shows 44%.
- AC3 (R1, R2): Given December 19 and Meditate last tracked in October, 27 of 30 days, then its card shows 90%, the
  same as October's point.
- AC4 (R1): Given December 19 with today not ticked, when today is ticked, then the card's percentage doesn't change
  until midnight; on December 20 it counts the 19th.
- AC5 (R3): Given December 2 and a habit tracked this month that was 100% in November, then its card shows "—" and
  "Percentage from Dec 3".
- AC6 (R1): Given any habit's 12 months, then the card's percentage equals the label of its last point (a test over
  made-up years, with months not tracked, the 1st and 2nd, and habits last tracked months ago).
- AC7 (R1): Given two habits tracked this month at 100% and 44%, then the card at 100% comes first, as 011 R8 sorts
  them, and each card shows the figure it was sorted by.
- AC8 (R4): Given AC1's and AC3's habits, then TalkBack reads "Quran. December so far, 18 of 18 days, 100 percent."
  and "Meditate. October, 27 of 30 days, 90 percent."
- AC9 (R5): Given Quran with "4 rubʿ" since November, when its page is opened on "12 months", then the card shows
  100% and "4 rubʿ since Nov" under the name.
- AC10 (R6): Given September at 80%, when September is touched, then the readout is one line, "Sep 80%"; with the goal
  "2 rubʿ", "Sep · 2 rubʿ 80%"; December on the 19th, "Dec so far" and its percentage; July not tracked,
  "Jul not tracked".
- AC11 (R7, R8): Manual check on a 360 dp phone, light and dark, LTR and Arabic, at 100 % and 200 % font: touching and
  dragging across all 12 months, the readout never covers a point, dot, marker or line, stays inside the card, and
  never cuts the month or the percentage.
- AC12 (R9): Given a month whose days include Mondays, when Month is shown, then no line is drawn between rows; the
  line under the header is still there.

## Edge cases
- **The year's and a month's first days:** on the 1st and 2nd, a habit tracked this month shows "—" (R3); a habit not
  tracked this month still shows its last month's figure.
- **Month boundary:** on the 1st the figure moves from November's to "—", then to December's on the 3rd; a habit
  dropped from December keeps showing November's, all its days.
- **Midnight:** the day that ends joins the current month's figure and its point at the same moment (AC4).
- **Device clock moved back or forward:** the figure follows Month's own figure for the month it falls in.
- **Many goals / a joined habit:** R5; each day counted once.
- **A habit last tracked more than 12 months ago:** "—", as 011 R30.
- **Long goal, 200 % font, Arabic:** R8; the readout mirrors with the chart in Arabic and sits above the plot.
- **Month starting on a Monday, a short February:** no line anywhere between rows (R9).
- **Killed mid-save:** nothing here changes the data file.

## Out of scope
- The "This month" chart's readout (010 R13, "Dec 19 · today"): unchanged unless the TL asks (Q2).
- Changing how a single month's percentage is worked out (010 R17).
- The 12 months' total: not shown anywhere after 013. If people miss it, a new feature can bring it back.

## Open questions
- Q1 (designer): R6 and R7: the readout's exact look (separator, weights, the box's height and how far above the plot),
  on the canvas, before 013 is accepted. R9 and R1 to R5 need no new board.
  Answered (designer, 2026-12-20): boards 1 to 4 on the canvas page "013 · Insights and Month fixes", written down as
  R10 to R13 under The design. Accepted by the TL (2026-12-20), see Decisions.
- Q4 (designer): R1: for a habit not tracked this month, should the head name the month its figure is for
  ("Oct 90%")? Until answered, the number alone, as today; TalkBack names it (R4).
  Answered (designer, 2026-12-20): yes, R14 and board 1. A number that isn't this month's, with nothing to say so, is
  what made the 94% look wrong. It's a small muted "Oct" and only on habits not tracked this month. Confirmed by the
  TL with the design (2026-12-20).
- Q2 (TL): should "This month"'s readout get the same one-line treatment, if it also covers points?
  Answered (TL, 2026-12-20): no. "This month"'s readout stays as it is (Out of scope).
- Q3 (engineer): R1: what made 94%, and does v1.5's build (011, before goals) have it too? Write the cause under
  Decisions so the release file can say whether v1.5 users see wrong figures.
  Answered (engineer, 2026-12-20), see Decisions: one cause found and fixed, present in v1.5 too; it can't make the
  TL's 94% on December 20, which still needs the TL's data to explain.

## Decisions
- Accepted in part (TL, 2026-12-20): R1 to R5, the percentage beside the name, with AC1 to AC9, are agreed and to be
  built now, before the rest: they need no design. Commit them as `feat(013): … (R1 to R5)` with 013 still `proposed`. R6 to
  R9 wait for the designer's board (Q1) and the TL's answer to Q2, then 013 is accepted as a whole.
- Design accepted (TL, 2026-12-20): the boards on the canvas page "013 · Insights and Month fixes" and R10 to R14 under
  The design, as drawn, R14 ("Oct 90%", Q4) included. Q2 is still open, so 013 stays `proposed`.
- 2026-12-20 (TL): the current month's percentage showed twice, in the head and beside the gold dot; the dot's label
  goes (R15).
- 2026-12-20 (TL): the readout shows no days (decided for 012); R6 keeps that.
- 2026-12-20 (TL): **not a bug, a change.** The 94% was the 12 months' total, as 011 R13 asks. The number beside the
  name becomes the last month's percentage (R1 to R5, rewritten). The engineer's findings below were made against
  the earlier R1 to R5 (the total made of the points' figures); they are kept as a record. The 1st-and-2nd mismatch
  they found goes away with the total.
- Accepted as a whole (TL, 2026-12-20), with Q2 answered "no", and built at once.
- 2026-12-20 (engineer), building it:
  - AC3 and AC8 say "October, 27 of 30 days, 90%", but October has 31 days. The tests use 28 of 31, which is 90%,
    and read "Meditate. October, 28 of 31 days, 90 percent."
  - The figure is `YearProgress.figure`, the last month that tracked the habit: the same month Insights already sorts
    by (011 R8). The 12 months' total is gone from the code too. On the 1st and 2nd TalkBack reads "Quran. December so
    far. Percentage from Dec 3." (R3, R4), a sentence the spec doesn't write out.
  - The band above the 100% line is the readout's height plus 8 dp, measured from the font (R11). While a month is
    touched, "100%" and the goal labels aren't drawn, rather than drawn under the pill.
  - The week line's colour is removed from the theme with the lines (R9).
  - Not seen on a phone: AC11, and the "Oct" before the figure sitting on its baseline (R14).
- 2026-12-20 (engineer), the cause, Q3: `YearProgress` added up the ticks and finished days of every month that
  tracked the habit, and the chart has a point only for tracked months with two finished days or more (011 R15). The
  two differ in one case only: **the current month on its 1st and 2nd**, which has no point but added its finished day,
  ticked or not. On December 2 with the 1st unticked, a habit tracked since November (30 of 30) showed 97% beside
  November's 100%. The fix (R1, R2): the head's ticks and days are the sum of the points' and nothing else, so it can't
  fall outside them; TalkBack's sentence (R4) and the habit's page (R5) read the same figures. Goals and joins (R3)
  never changed the sums: every month counts the habit's days once, whatever its goal, and a join keeps one checkmark
  per day.
- **v1.5 has it too**: its `Year.of` and `YearProgress` are the same as v1.6's (8695956), so on the 1st and 2nd of a
  month v1.5's 12 months' percentage can be up to a few points under its points. On the other days of the month v1.5's
  figures are right.
- **The TL's 94% isn't explained by it.** On December 20 the current month has its point, and every other month's point
  and the head use the same ticks and days, so the head can only be 94% if a month's point is under 100%. 94% is
  what 275 of 293 days gives, as if 18 days (December so far) had no ticks, or one tracked month had few. A test over
  10,000 made-up years (AC8) finds no other case. To find it, the engineer needs the TL's data file, or each month's
  readout on that card, with the date. Until then this fix is only proven for the 1st and 2nd.
