# Features

Every change to what the app does starts here as a written spec, and is built and reviewed against it.

## Layout

```
features/
  README.md          this file: how the folder works + the template
  v1.0.md, v1.1.md   one file per release: which features are in it, status, order
  NNN-short-name.md  one file per feature
```

- **Numbering:** take the next free number. Numbers are never reused, even for dropped features.
- **References:** commits and tests name the feature and requirement they implement, e.g.
  `feat(002): allow ticking yesterday until noon (R2)`.
- **Releases:** a feature belongs to a release only when the release file lists it. Unlisted
  files are proposals.

## Lifecycle

| Status        | Meaning                                                                 |
|---------------|-------------------------------------------------------------------------|
| `proposed`    | Written down, not yet agreed.                                           |
| `accepted`    | Requirements and acceptance criteria agreed; ready to build.            |
| `in progress` | Being built on a branch (name it in the file).                          |
| `done`        | Merged. Status records the commit(s), e.g. `done (b692481)`.            |
| `dropped`     | Not doing it. Keep the file and say why.                                |

## Rules

1. **What, not how.** Requirements describe behaviour the user can observe. Design choices made
   while building go under *Decisions*.
2. **Every acceptance criterion becomes a test**, or the file says why it can't (e.g. manual UI check).
3. **Status changes in the same commit as the code** that finishes the feature. If what shipped
   differs from the plan, update the file to match what shipped.
4. **Don't rewrite `done` features** to describe later behaviour. Write a new feature that changes
   it and link back ("Changes 001 R2").
5. **Edge cases are not optional.** For this app, always consider: midnight, month and year
   boundaries, an empty month, many habits, Arabic/RTL text, the app being killed mid-save,
   the device clock changing.

## Template

Copy this into `features/NNN-short-name.md`:

```markdown
# NNN — Title

Status: proposed
Release: vX.Y
Changes: (feature/requirement this modifies, if any)

## Problem
Why this is needed, from the user's point of view.

## Requirements
- R1: …

## Acceptance criteria
- AC1 (R1): Given …, when …, then …

## Edge cases
- …

## Out of scope
- …

## Open questions
- …

## Decisions
- …
```
