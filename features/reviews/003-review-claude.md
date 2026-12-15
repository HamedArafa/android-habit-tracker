# Review notes: 003 — Habits management screen

Reviewer: Claude (senior engineer)
Date: 2026-12-15
Feature: [003 — Habits management screen](../003-habits-management.md)
Reviewed version: status `proposed`, file blob `1225f43` (not committed at the time)
Checked against: code at `2fb158a`, and four of the eight 003 design screens (2, 3, 6 and 7) plus the
canvas notes (screens 1, 4, 5 and 8 were not opened)

**Verdict:** buildable, with no data format change. Settle N1–N3 before building.

The notes below describe the spec as it was when reviewed. Update, 2026-12-15: the spec and the code now
cover N1 to N6 as proposed. N7 is done too, except two checks on a phone, listed in `v1.1.md`.

| #   | Note                                                       | About         | Priority      | Status |
|-----|------------------------------------------------------------|---------------|---------------|--------|
| N1  | "Never tracked" shown for a habit that has checkmarks      | R5, R9, R19   | Settle first  | Done   |
| N2  | "+" and "−" can put another habit under the finger         | R8, R9        | Settle first  | Done   |
| N3  | A mistaken tick can become permanent                       | R19           | Settle first  | Done   |
| N4  | Back can land on the wrong month                           | R2, R12       | Small gap     | Done   |
| N5  | Name rules for duplicates from older data are incomplete   | R3, R6, R17   | Small gap     | Done   |
| N6  | The v1 upgrade note is incorrect                           | Edge cases    | Text fix      | Done   |
| N7  | Status, file name and release checks                       | Process       | Before build  | Done   |

## N1: "Never tracked" shown for a habit that has checkmarks
Read is started in December, ticked 10 times, then removed. R5 counts a month as tracked only if it
shows the column, and R19 hides removed habits while the month is current. Until January, Habits
says "Never tracked" while December habits says "10 checkmarks kept".

Proposal: on Habits, a removed habit with checkmarks this month says "10 checkmarks kept in
December". Add an acceptance criterion; AC24 only covers the time after the month ends.

## N2: "+" and "−" can put another habit under the finger
The edge case keeps the rows *below* the tapped one still. The rows *above* it in Library move down
one place, so a double tap on Walk could also add the habit above it. "−" has a similar problem, and
the spec doesn't say whether Undo covers more than the last removal.

Proposal: ignore further +/− taps for a moment while the rows move.

## N3: A mistaken tick can become permanent
A habit ticked by accident and removed without unticking gets its column back once the month ends.
Past months are read-only and there is no permanent delete, so it can't be taken out again.

Proposal: accept it and list it under Edge cases.

## N4: Back can land on the wrong month
While November is being viewed, the Habits card opens December habits. Back then goes to Month, which
still shows November (R2), not the month that was just set up.

Proposal: show the current month after leaving <Month> habits.

## N5: Name rules for duplicates from older data are incomplete
Older data can hold a library habit and an archived habit with the same name.
- Changing "read" to "Read" would be refused because of the archived "Read". Proposal: a habit can
  always keep its own name, ignoring case.
- If a typed name matches both, the spec doesn't say which message shows. Proposal: the library one.
- Restoring with a rename has no acceptance criterion. Proposal: add one.

## N6: The v1 upgrade note is incorrect
The spec says habits deleted in v1 are already stored as archived. v1 could only remove a habit from
a month. If an earlier month still has it, the upgrade puts it in the **library**, unless a more
recently tracked habit has the same name; only then is it archived (`HabitJsonCodec.migrateV1`).

Proposal: correct the text; the behaviour is fine.

## N7: Status, file name and release checks
- `features/README.md` requires `accepted` before building; 003 is `proposed`.
- The file name has a space and doesn't match the title. Proposal: `003-habits-management.md`, and
  update the links in `v1.1.md` and in this file.
- `v1.1.md`, "Before release", doesn't include testing the v1 upgrade and its `habits.v1.json` backup
  (002 R19, AC16) on a device. This hasn't been done yet.
- 003 replaces much of 002's interface, including the first-launch list. Proposal: no more polish on
  those screens.
