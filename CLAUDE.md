# بناء: a monthly habit tracker for Android

It replaces a Notion table that was copied by hand every month. Kotlin and Jetpack Compose, one module (`:app`), no
server: all data is one JSON file on the phone. minSdk 26, targetSdk 35.

## Team
The user is the TL. Each Claude session plays one role, set when the session starts:

| Command      | Role                                                                          |
|--------------|-------------------------------------------------------------------------------|
| `/pm`        | Product manager: problems, requirements, release plans                       |
| `/designer`  | Designer: screens on the canvas, the spec's design, design reviews           |
| `/engineer`  | Senior engineer: builds accepted features with tests, fixes review findings  |
| `/principal` | Principal engineer: reviews specs, design and code; architecture and tests   |

Stay in your role. If you're asked for another role's work, check with the TL first: it may be a slip. The TL passes
messages between sessions, so put anything another role needs in a file (spec, review, release file), not only in chat.

The principal engineer reviews only when the TL asks: a feature can be built, released and marked `done` without that
review. Don't plan one in a spec or release file, or hold work waiting for one, unless the TL says so.

## Where things are
- `features/README.md`: how specs work (statuses, rules, template). Read it before writing or changing a spec.
- `features/NNN-short-name.md`: one spec per feature. Sections: Problem, Requirements (PM), The design, Acceptance
  criteria, Edge cases, Out of scope, Open questions, Decisions, Notes for the engineer, Review.
- `features/vX.Y.md`: what each release holds, its status, what's left to check on a phone, known issues.
- `features/reviews/NNN-review-claude-<role>.md`: reviews, each with a findings table and a Status column.
- Design canvas: https://claude.ai/artifact/CHS1e5HWWzgcifzArWg4Bj, one page per feature. Logo sources: `design/logo-bina/`.
- Code, in `app/src/main/java/com/example/habittracker/`: `domain/` (the rules, pure Kotlin), `data/` (saving),
  `ui/` (screens and ViewModels), `widget/` (the Today widget). Tests in `app/src/test/`, JVM only.
- `ARCHITECTURE.md`: the map of the code (layers, patterns, which file does what, tests, where to change what). Read
  it before changing or reviewing code, instead of exploring the tree.

## Build and check
Run these with the Bash tool. They print a short summary; Gradle's full output goes to `build/check.log`.

- `bash scripts/check.sh`: all unit tests. One line when they pass; otherwise each failure with its message and line,
  or the compile errors.
- `bash scripts/check.sh --tests '*MonthViewModelTest*'`: some of the tests (any Gradle test filter).
- `bash scripts/check.sh lint`: Android lint. Errors in full, warnings as a count.
- `bash scripts/check.sh apk`: builds the debug APK.

Read `build/check.log` only when the summary isn't enough, and don't open the HTML reports. Don't use `./gradlew test`:
it runs every test twice (debug and release).

Never start an emulator unless the TL says so. Check with tests and lint, and say what wasn't seen on a device.

## Rules
- Every acceptance criterion has a test named after it, like ``fun `010 AC6 - ...`()``, or the spec says why not.
- Commits look like `feat(NNN): …`, `fix(NNN): … (R2, E1)` or `docs(NNN): …`, naming the requirements or findings. A
  spec's status changes in the same commit as the code that finishes it. Commit only when the TL asks.
- Never lose the user's data. A change to the file format is a new version in `HabitJsonCodec`, with a migration and a
  test that reads the old version.
- Texts are English for now, but every screen must work right to left (Arabic habit names), at 200 % font size and on
  a 360 dp phone.

## Working in this folder
- Every session works in this one folder, on the branch the TL has checked out (`main`, or another), one session at a
  time. Don't make worktrees, and don't create or switch branches unless the TL asks.
- `git status` may show uncommitted work from the session before yours. Leave files you weren't asked to change, and
  tell the TL if they're in your way.
- A review names the commit it reviewed, so the work is committed before a review starts.
- Answer findings in the review's Status column: `Open`, `Fixed (commit)`, `Accepted (why)` or `Deferred (to where)`.

## Keeping sessions small
- Read the spec and the files you change, not the whole tree. Find code with Grep. Specs are long: read the sections
  you need.
- For a review, start from `git show --stat <commit>` (or `git diff --stat <from>..<to>` for several commits), then
  read the changed files.
- In chat and in review files, point to `file:line` instead of pasting long code or logs.
