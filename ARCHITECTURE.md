# Architecture

The map of the code: where things are, how they fit together, and the patterns to follow. Read it once before
changing or reviewing code, then go straight to the files it names.

Keep it true. When you add, move or rename a main piece (a screen, a rule, the data format, a pattern), update this
file in the same commit. A wrong map costs more than none.

All code is in `app/src/main/java/com/example/habittracker/`, tests in `app/src/test/java/com/example/habittracker/`.

## How a change flows

```
 Screen (ui/XScreen.kt)                     draws XUiState, calls ViewModel functions
   │  tap                                   ▲
   ▼                                        │ StateFlow<XUiState>
 ViewModel (ui/XViewModel.kt) ── combine(repository.state, today, …) ── builds XUiState.Ready
   │  repository.apply { HabitRules.x(it, …) }
   ▼
 HabitRepository (data/)  holds TrackerData in a StateFlow ── saves every change ──▶ FileHabitStore
   ▲                                                                                 filesDir/habits.json
   └── the Today widget (widget/) reads and changes the same repository
```

One direction only: screens never change data themselves, and rules never know about screens.

## domain/: the rules, pure Kotlin
No Android imports, all tested on the JVM.

- `Models.kt`: `Habit(id, name, goals)`, `Goal(id, target)` with `GoalTarget.Words` or `GoalTarget.Time` (012),
  `Completion(date, habitId)` and `TrackerData(habits, links, completions, monthGoals)`, the whole saved state,
  immutable. Its queries:
  - `linkedIds(month)` / `habitsFor(month)`: a month's habits, in column order. A month without its own entry
    inherits the nearest earlier month's (`entryMonth`); an empty list means "no habits this month" and isn't
    inherited over.
  - `monthGoalIds(month)` / `goalOf(month, id)`: a month's goals, habit id to goal id. They live in the same month
    entries as the links and are inherited with them, so a new month keeps the goals of the month before (012 R6).
    `monthsUsing(id, goalId, through)`.
  - `isArchived(id)` (no month links it) and `isUsed(id)` (ticked once) are worked out, never stored.
  - `completedOn(date)`, `checkmarks(id, month, until)`, `history(id, from, to)`, `lastTrackedBefore(month, id)`.
- `HabitRules.kt`: every change to the data. Each function takes `TrackerData` (and today, the month, and the month
  being edited while older days are unlocked) and returns `Outcome.Ok(newData)` or `Outcome.Failed(HabitError)`.
  `Outcome.then` joins two rules into one change.
  - Ticking: `isEditable` (the last three days, or any day up to today while unlocked), `setCompleted`.
  - Habits: `createHabit`, `nameProblem` (blank, over 40 characters, a name in use),
    `deleteHabit` / `locate` / `undoDelete` (only habits never ticked).
  - Renaming (014): `renameInMonth` renames a habit in one month only: that month, its checkmarks and its goal go to
    the habit of the new name (a new one, or one the month doesn't track), in the same place; a habit left with no
    month and no checkmarks goes. `undoRename(Renamed)` puts the before back. `renameHabit` (every month) is only for
    older data's "Track with a new name".
  - A month's habits: `link` (with the habit's last goal), `unlink` / `undoUnlink` (checkmarks are kept), `moveHabit`.
  - Goals (012): `setGoal(…, GoalChoice)` for one month, `editGoal` (every month), `removeGoal` / `undoRemoveGoal`
    (only a goal no month uses), and `createHabit(…, goal)`.
  - Changing a past month first gives the next month its own entry (links and goals), so the change doesn't leak
    into it (004 R11). All of that is `withMonth`.
  - `linkTickedColumns`: used by the data migration.
- `Progress.kt`: `Progress.of(data, id, month, today)` gives a `MonthProgress` (running totals per day, days ticked,
  percentage). `Progress.percentage(done, finished)` is the one percentage that Month, Insights and a habit's chart
  all show; it is null before the 3rd of the month.
  - `Year.of(data, id, today, count = 12)` gives a `YearProgress`: the last 12 months (or 6, 014) as `MonthPoint`s (tracked or not, before the
    app's first data or not, ticks among finished days) and `lastTracked`, month(habit) of 011 R8, which is also its
    `figure`: the month whose percentage the card shows beside the name (013 R1). There is no 12 months' total.
  - `YearProgress.lines` is one `GoalLine` per goal over the 12 months, numbered by first appearance (the months with
    no goal are a line too); `goalNow` and `goalSince` are the head's "1 h since Nov" (012 R17, R40).
  - `Ranking.sorted` is Insights' order (011 R8): last month tracked, then its percentage, then the name through
    `Ranking.names()`, a `Collator` for the phone's language.
- `Goals.kt`: how goals are written ("1 h 30 min", in English here so every place writes them alike) and checked
  (`problem`, `sameWriting`).

## data/: saving
- `HabitJsonCodec.kt`: JSON to `TrackerData` and back. The format is `VERSION = 4` (012: habits' `goals` and a
  `goals` object per month). `decode` is strict (anything malformed or newer throws) and migrates versions 1 to 3;
  version 3 is read with no goals, and the migration of 1 and 2 depends on the current month.
- `HabitStore.kt`: the `HabitStore` interface (`load`, `save`) and `FileHabitStore`:
  - writes go to a temp file, are fsynced, then renamed over the real file, so a crash never leaves half a file;
  - a file that can't be parsed is moved aside and the app starts empty; a file that can't be read fails the load;
  - a version 1 file is kept, byte for byte, as `habits.v1.json`; an older format is saved in the new one at once.
- `HabitRepository.kt`: owns the data as `StateFlow<RepositoryState>` (`Loading`, `Loaded`, `LoadFailed`).
  - `apply { rule }` is the only way to change data. It is atomic, refused with `NotReady` until the data has loaded,
    and nothing is ever written after a failed load (until `reload()`).
  - Saves run in order on the app's scope, the latest state wins, and a failure sets `saveFailed`.
  - `awaitSaved()` lets the widget wait for its change to be written.

## ui/: screens
- `MainActivity.kt`: the only activity. It builds the ViewModels with `viewModelFactory` (`MonthHabitsViewModel` gets
  `MonthViewModel`'s `shownMonth` and `unlocked`), keeps the current `Screen` in `rememberSaveable`, and draws the tab
  bar and Back. There is no navigation library.
- `Navigation.kt`: `enum class Screen`. Each screen knows its `tab` (a page keeps its tab selected) and where `back`
  goes.

| Screen         | Files                                                       | What it does                                   |
|----------------|-------------------------------------------------------------|------------------------------------------------|
| Month (home)   | `MonthScreen.kt`, `MonthViewModel.kt`                       | days × habits grid, ticking, other months, the lock for older days, moving columns |
| <Month> habits | `MonthHabitsScreen.kt`, `MonthHabitsViewModel.kt`           | a month's habits: add, remove, reorder; create, rename in this month, delete with Undo; the goal sheet. `Ready.actions(id)` is what a row's ⋯ holds |
| Insights       | `InsightsScreen.kt`, `InsightsChart.kt`, `InsightsYearChart.kt`, `InsightsViewModel.kt` | `InsightsView`: "This month" (a growth chart per habit, best first), "6 months" (`HalfYear`) or "12 months" (a line through the months); the choice is `InsightsViewModel.choose`, kept in memory |
| A habit's chart | `HabitChartScreen` in `InsightsScreen.kt`, `InsightsViewModel.open(id)` | one habit's chart, opened from Habits, on the view chosen; no "This month" for a habit this month doesn't track (`Ready.views`) |
| Habits         | `HabitsScreen.kt`, `HabitsViewModel.kt`                     | every habit as a pill, in sections: tracked this month, not this month, archived |
| Settings       | `SettingsScreen.kt`, `theme/ThemeChoice.kt`                 | theme, version                                 |

- `HabitSheets.kt`: the bottom sheets to create a habit (with an optional goal), rename one in the month (a name is
  taken only by the month's habits, 014), and track one under a new name.
- `GoalSheets.kt`: the goal editor ("Value | Time"), the goal sheet with earlier goals, Edit and Remove, the sage
  note and the emerald button. `GoalDraft.kt`: what the editor holds and its errors (none before something is typed,
  `fieldOutOfRange`), and `showsWholeMonthLine`, pure and tested.
- `HabitStatus.kt`: `statusOf`, a habit's subtitle for a month (tracking, kept checkmarks, last tracked, never).
- `Common.kt`: date formats, the save and load failure messages, `CardItem`, `ActionSnackbar`, `HabitRowLayout`,
  `BrandMark`, `liftAndDrag` (hold and drag to reorder) and `followUntilUp`, the drag's loop that the row handle uses
  too (it ends only when the finger is let go), with `dragStep`, and `BarTitle`, a top bar's title on one line that
  shrinks to fit (`titleScale`).
- `TodayFlow.kt`: `todayFlow(clock, pollMillis)` re-reads the clock, so a screen open at midnight moves to the new day.
- `theme/Theme.kt`: the light and dark colour schemes; `LocalGridColors` for colours Material has no role for (the
  gold box, locked days, the chart, `goalLines` for the year chart's goals); `LocalIsDark`; the logo and the mark.
- `theme/ThemeChoice.kt`: `ThemeChoice`, `ThemeSetting`, and `PreferencesThemeStore`, which keeps the choice in its own
  preference file and reads it before the first frame.
- Resources: texts in `res/values/strings.xml`; colours used by XML (widget, launcher icon, splash) in
  `res/values/colors.xml` and `res/values-night/colors.xml`; sizes in `res/values/dimens.xml`.

## widget/: the Today home-screen widget
- `TodayWidgetModel.kt`: pure. Works out `TodayWidgetContent` (`Loading`, `Tiles`, `Empty`) from the data.
- `TodayWidget.kt`: draws the widgets (RemoteViews), `follow()` redraws them when the data or the day changes while
  the app runs, and sets the alarm for midnight.
- `TodayWidgetProvider.kt`: taps on tiles, the new day, resizing, and restarts (boot, time, time zone, language,
  update). `TodayWidgetService.kt`: the tiles' list.
- Layouts `res/layout/widget_*.xml` (a tile with a goal has its own two layouts, `*_goal.xml`), sizes and preview in
  `res/xml/today_widget_info.xml`.

## App wiring
`HabitTrackerApp.kt` holds the objects that live as long as the process: `repository` (a `FileHabitStore` on
`filesDir/habits.json`, on an application scope so a save outlives the screen that started it), `theme`, and starts
the widget's `follow()`. Dependencies are passed in constructors by hand: no Hilt, no Koin.

## Patterns
- **A screen is two functions.** `XScreen(viewModel, …)` collects the state; `XScreenContent(state, callbacks)` only
  draws. Keep logic out of both.
- **One UI state per screen:** `sealed interface XUiState { Loading; LoadFailed; Ready(…) }`. What the screen needs
  to decide (`canReorder`, `showsPlus`, `completion`) is a property of `Ready`, so a test can check it.
- **ViewModels build state with** `combine(repository.state, …, todayFlow(clock, …))` and
  `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Loading)`.
- **Changes go** `repository.apply { HabitRules.x(it, …) }`. A ViewModel function returns `HabitError?` (null means
  done), or an undo token (`Unlinked`, `DeletedHabit`) that the snackbar's Undo hands back.
- **Rule failures are values** (`Outcome`, `HabitError`), not exceptions.
- **Time is passed in.** Every ViewModel takes a `Clock`. Never call `LocalDate.now()` without one.
- **Work out, don't store.** Archived, used and a month's habits come from the data. Don't add a flag that could
  disagree with it.
- **Layout maths is pure** (`habitColumnWidth`, `widthForHabits`, `ChartGeometry`, `YearGeometry` with its slots,
  labels and readout band, `themeLabel`), so sizes and chart positions are tested without a phone.
- **Code names its requirements** in KDoc, like `(006 R9)`. Keep doing it: it is how a spec leads to its code.

## Tests
- JUnit 4 on the JVM, `kotlinx-coroutines-test`, and the real `org.json`. Android calls throw in tests
  (`isReturnDefaultValues = false`), which is one more reason to keep Android out of logic.
- Fakes in `ui/TestDoubles.kt`: `MemoryStore` (a `HabitStore` in memory) and `MutableClock` (time moved by hand).
- A ViewModel test: `Dispatchers.setMain(StandardTestDispatcher())`, `HabitRepository(MemoryStore(data),
  backgroundScope)`, `uiState.launchIn(backgroundScope)` to keep `WhileSubscribed` alive, `runCurrent()`, then check
  `Ready`. `MonthViewModelTest` shows it.
- `FileHabitStoreTest` uses a `TemporaryFolder`. `IdentityTest` reads `src/main/res` and checks the contrast of every
  text and mark, light and dark; `WidgetLayoutsTest` checks widget layouts use only views widgets allow.
- One test class per area (`domain/HabitRulesTest`, `ui/MonthViewModelTest`, …); flows across screens, wired as in
  `MainActivity`, in `ui/*FlowTest.kt`.
- Names: ``fun `010 AC6 - …`()`` for an acceptance criterion, ``fun `010 R8 - …`()`` for a requirement.
- Run them with `bash scripts/check.sh` (see `CLAUDE.md`).

## Where to change what

| To…                              | Change                                                                          |
|----------------------------------|---------------------------------------------------------------------------------|
| add or change a rule             | `HabitRules` and `HabitRulesTest`; call it from a ViewModel with `repository.apply` |
| show something new on a screen   | the ViewModel's `Ready` state and its test, then `XScreenContent`               |
| add a screen                     | `Screen` (its `tab` and `back`), a branch in `MainActivity`'s `App()`, an initializer in its factory |
| change what is saved             | `Models.kt` and `HabitJsonCodec`: a new `VERSION`, a migration, and a test that reads the old version |
| change colours                   | `theme/Theme.kt`; `res/values*/colors.xml` for the widget and icon; `IdentityTest` checks contrast |
| change the widget                | `TodayWidgetModel` (logic, tested), `TodayWidget` (drawing), `res/layout/widget_*.xml` |
| change a text                    | `res/values/strings.xml`                                                        |

## Things that bite
- **Months inherit their habits.** Change a past month only through `HabitRules`, which first pins the next month.
- **Checkmarks are never removed** by unlinking or archiving. Only a habit that was never ticked can be deleted.
- **Nothing is saved after a failed load.** Every change goes through `repository.apply`.
- **The repository's scope is the app's**, not a ViewModel's, so a save isn't cancelled when a screen closes.
- **Midnight:** take today from `todayFlow`, not from a date remembered on screen.
- **Right to left:** layouts mirror for Arabic names, and Insights' chart is mirrored (tested in `InsightsLookTest`).
- **A lifted row must stay in place in the tree:** if lifting it changes which composable draws it, Compose makes the
  row anew, its gesture is cancelled and the row drops by itself (014 R8). Change looks with modifiers, not branches.
- **A drag reads its move before consuming:** a consumed change's `positionChange()` is zero. Use `dragStep`, which
  reads the positions.
- **Fitting text at large fonts:** Android 14 scales big text less than small text, so shrinking the sp by a width
  ratio isn't enough. Measure again at the new size (`titleScale`). Measure with the style the text is drawn with,
  letter spacing included.
- **Insights' switch is drawn by hand** (`ViewSwitch`), not with Material's segmented buttons, which keep the check's
  room even without it and cut "months" at 200 % on 360 dp.
- **Cost:** `TrackerData`'s queries go through every checkmark. Work things out once per state in the ViewModel, not
  per cell or per recomposition.
