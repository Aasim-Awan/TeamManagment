# TeamFund — Project Memory

## Current state
- Android app (Kotlin, Jetpack Compose, Room v10, DataStore). Package `com.teamfund.manager`. Local-only, no backend.
- Preparing for first Play release (`versionCode = 1`).
- Branch `new-ui`. New UI is in the code (2026-12-25): three tabs (Team, Matches, History) and one Add button. Design artifact page "Simple version" is the reference.
- `TeamViewModel` (one instance, created in `MainActivity`) holds `TeamState` for all screens: players, money, matches, seasons, dues, plus every money action and the message bar with Undo. `MatchesViewModel` saves matches and stats; `KitViewModel` handles kit.
- Team: fund, to collect, who owes, one-tap "Mark paid" with Undo; player screen, other amounts, fines, change or remove a payment. No team yet = Welcome, then two-step setup.
- Matches: past match without a result asks to be finished; Finish match = result, who played, match fee, ground fee, saved together.
- History: Entries (filter by type, player, month) and Totals; export sheet. Settings: dues, seasons, kit, currency, theme, export, import, delete everything, help, support, privacy.
- Routes are in `core/navigation/Screen.kt` (`Routes`). Shared parts: `core/designsystem/Parts.kt`, `FormComponents.kt`, `Theme.kt` (Barlow fonts, licence in `assets/licenses`).
- Monthly dues start from the 1st of the current month, so the Team tab asks at once and then every 1st.
- CSV: every export starts with a UTF-8 BOM. Full report = one table, fixed columns `Section,Date,Description,Player,Category,Amount,Currency,Notes` (`CsvExporter.FULL_REPORT_HEADER`); files named `<team>-<kind>-<yyyy-mm-dd>.csv`.
- Tests: `AppFlowTest` walks the whole app through real screens (pictures go to `app/build/ui-check` with the record flag); `StoreScreenshotTest` makes the 8 raw store images.
- Release build: R8 + resource shrinking on. No Firebase/secrets plugins. No notification permission.

## Change log
- 2026-11-11: Full release review done (findings: crash on match edit, money-input and balance bugs, missing transactions, CSV issues, release config).
- 2026-11-11: Batch A fixes + All Expenses screen.
  - Repository save methods return the real id on edit (Room `@Upsert` returns -1 on update). New `saveMatchWithRoster`, `recordPlayerPayment`. Multi-step writes wrapped in `database.withTransaction`. `deleteFine` also deletes its linked settlement. Match fee / ground fee are not charged twice for one match.
  - `MoneyFormatter.toMinorUnits` accepts comma decimals ("12,50").
  - Balance use case counts share payments only up to the share amount (overpay shows as credit). `decrementSharePayment` clamped at 0.
  - Add Expense blocks over-allocated manual splits. `SaveGuard` (`core/common/SaveGuard.kt`) + `isSaving` disable Save buttons during save (match, expense, contribution, player, settle sheet; Create Team uses local flag).
  - `ActivityRow` moved to `core/designsystem/ActivityRow.kt` (shared); added `ActivityItem.FineActivity`.
  - Tests added: MoneyFormatter comma cases, overpay balance, DAO match edit / duplicate match fee / paid fine delete, `AllExpensesLedgerTest`.

- 2026-11-11: All expenses moved to the bottom bar; Players & Balances and All expenses links removed from Home. Fixed stale `StoreScreenshotTest` text ("6 Team Members" became "6 active").
- 2026-11-11: Batch B. Match delete removes auto match-fee fines and the auto ground-fee expense, unlinks other records (one transaction). Dues: charged once per period, next date +1 calendar month, Charge button disabled until due. CSV export: quotes escaped, formula guard (`'` before = + - @), ISO dates. CSV import: shared `ImportCsvUseCase`, skips duplicates/unknown players/bad rows with a result message, reads ISO and old English dates, expenses imported without splits.
- 2026-11-11: Batch C. R8 + `isShrinkResources` on, ProGuard rules cleaned (enum names kept for Room). Removed `secrets` and `google-services` plugins. `org.gradle.java.home` moved to `~/.gradle/gradle.properties`. Removed `POST_NOTIFICATIONS`, `NotificationHelper` and reminder test code; notifications default off. Explicit backup rules (database + datastore). Privacy text updated (2026-11-11).
- 2026-11-11: Deleted `~/.gradle/caches` (disk was full) with owner approval.
- 2026-11-11: Review fixes 1–14. Editing a match keeps its season. Match form records toss (`MatchTossWinner`) and player of the match; shown on match detail. Contributions and payments have a date picker. Expense delete warns about linked payments; expense detail uses team currency. Player remove = safe delete (counts expenses paid by the player; clears POTM). Contributions, payments and charges editable (amount, note, date) via `EditMoneyRecordDialog`; payment edits adjust the linked share, paid-charge edits update their payment. Revoking a team-to-player payment no longer reduces a share. Kit stock floors at 0. Removed unused `ui/theme`; window/splash background matches app (values + values-night). Theme default SYSTEM. Locale-explicit `String.format`. Form text survives rotation. Lazy list keys. 46 unit tests.
- 2026-11-11: Removed back arrows from Players and Matches tabs; Home links to tabs use `navigateToTab` (AppNavigation.kt). `docs/PRIVACY_POLICY.md` updated (no notification permission, backup scope, effective date 2026-11-11). Store screenshots re-recorded.
- 2026-11-11: Reports screen cleanup (single Export/Import menus, removed duplicate export button and back arrow, clearer labels). Full-report CSV replaced the multi-section audit file with one fixed 8-column table; BOM added to all CSV exports; new CSV format test.
- 2026-11-11: Settings screen redesigned (`SettingsScreen.kt`, same ViewModel); removed reminders card; currency change warns that amounts are not converted. All expenses summary made compact. Store assets re-recorded (5-tab bar, new Settings, All expenses replaces expense-splits shot), listing/checklist/manifest/zip updated. StoreScreenshotTest: data dated around today, season + dues seeded, semantic clicks (no ripple in shots).
- 2026-11-26: Log expense screen UI fixes (`AddExpenseScreen.kt`, UI only). "Manual" switch replaced by a segmented control "Split equally / Fixed per person" (test tags `split_equal`, `split_fixed`). Save disabled when Fixed per person has no players selected (it used to do nothing on tap). Player rows toggle on tap, full-size checkbox. Removed "+ Add player" from the Paid By menu (kept "+ Add" in the split card). Payer name looked up in all players, so inactive payers show their name.
- 2026-11-26: Match detail screen (`MatchDetailScreen.kt`, `MatchesViewModel.kt`). `loadMatchDetail` keeps one collector job (cancels the old one; no loading flash when returning to the same match). Runs drafts reset when saved stats or the squad change. Edit/Delete moved to the top bar. Order: match card, Expenses, Playing XI + Runs, CSV/Share. Runs input digits only with number keyboard; "Stats saved" snackbar (`savePlayerStats` has optional `onSaved`). Share text includes score, toss and player of the match.
- 2026-11-26: Fixed per-person split may exceed the expense; the extra goes to the Team Fund as players pay (no schema change). `ExpensesViewModel.saveExpense` blocks overage only for equal split. Add expense shows "Extra to Team Fund"; expense detail shows "Collected from players · Extra to Team Fund". Edit load skips the Team Fund share (player 0L) so it is no longer counted as a selected player. Edits that add or remove players rebuild the shares; paid amounts carry over. New `CalculateTeamBalanceUseCaseTest`.
- 2026-11-26: Dark theme repainted (`Theme.kt` `DarkColorScheme`, `values-night/colors.xml`). Was near-black blue-grey with a blue secondary; now olive-charcoal neutrals matching light mode: background `#181C16`, cards (`surfaceContainerLow`) `#22271F`, secondary olive `#BFCDA0`. Primary, tertiary and error unchanged.
- 2026-11-26: `gradle.properties` jvmargs got `-Djava.awt.headless=true` (owner approved) to stop the harmless KSP `ApplicationManager.getApplication() is null` AWT stack trace in build logs.
- 2026-12-25: Code review (no code changed) and new flow designed, 27 screens, light and dark side by side. Design artifact (the only one, update this link): https://claude.ai/artifact/SVJtMxPvTGFBvcwjGiCjFK
- 2026-12-25: Payment bugs 1–4 fixed in code (built and unit tested). New `AllocatePaymentsUseCase`, applied in `TeamFundRepositoryImpl.getExpensesFlow` / `getAllExpenseSharesFlow`: general payments, contributions and expenses paid by the player cover their oldest charges and shares first; the Team Fund share of a player-paid expense closes only when that player is paid back. Calculated on read, no schema change, player totals unchanged. Fines are now saved unpaid. Settle sheet starts on "General" with the full amount; Confirm is off at 0. "Settle" on the Team Fund share pays the player who paid. Tests: `AllocatePaymentsUseCaseTest`, one new case in `TeamFundDaoTest`.
- 2026-12-25: Bugs 5–9 fixed in code (built and unit tested). "Player owes" in expense detail saves a charge; Add/Edit expense keeps input on rotation; Edit match loads by id (any season), keeps former players, and updates fee charges and the automatic ground expense (`chargeMatchFeeToXi`, `createGroundFeeExpenseForMatch` take the previous fee; hand-changed or removed charges are left alone); past matches without a result show "ADD RESULT" under Played; Home activity lists charges; `loadPlayerDetail` keeps one collector. Two new cases in `TeamFundDaoTest`. No schema change.
- 2026-12-25: Payment rules written in `docs/PAYMENT_RULES.md`. Design artifact updated (same link): new tally-mark icon, splash, welcome, two-step team setup, team switcher, payment detail / change / remove, "How payments work". Design only; app icon and screens unchanged in code.
- 2026-12-25: New UI built from the approved design on branch `new-ui`; 26 old UI files (Home, Players, Funds, Settle, Expenses, Reports screens and their ViewModels) removed. New tally icon, splash, Barlow type. Team and players are saved in one transaction (`createTeamWithPlayers`). Ground fee is shared by who played and follows line-up changes. No schema change, no Gradle change. Debug build and 69 unit tests pass; screens checked in rendered pictures only, not on a phone.
- 2026-12-25: After a check on a phone (Redmi, Android 12) with real data: editing a match whose ground cost was entered or renamed by hand no longer counts that cost in the summary, hides the ground field and keeps the saved fee (`MatchEditData.groundEnteredByHand`). A new expense opens with the amount focused so the keyboard shows. Covered in `AppFlowTest` and checked on the phone (nothing saved).

## Pending / open decisions
- All 9 bugs of the 2026-12-25 review are fixed in code; debug build and all unit tests pass (2026-12-25); still need a check on a phone. Fines saved before the fix stay paid; correct them by hand.
- Phone check (2026-12-25): old data, totals, main screens, keyboard and dark theme are fine; no crash. Still to check on a phone: Mark paid and Undo, Finish match, any save, large text, splash and icon, and first-open speed of History in a release build (about 2 s in debug).
- Before release: rebuild store images. Raw screens are new, but framed screenshots, feature graphic and `play-icon-512.png` still show the old app. `scripts/build-store-assets.cjs` is updated; it needs the `sharp` module, which is no longer on this Mac.
- Repository and DAO methods used only by the old screens (share payments by id, per-player flows) are still there, unused.
- Extra-to-fund reaches the fund balance only when players pay their shares; until then it is in "To collect from players".
- R8 release build not yet run on a device (needs signed build; installing over an existing debug install needs uninstall = data loss).
- Public privacy policy page (Google Sites) must match the updated in-app text: no notification permission, backup of database and preferences.
- New UI (2026-12-25) is committed on `new-ui`, not merged to `main`; the bug fixes are in commit dee37ec.
- `unslop` writing plugin not installed: adding its marketplace (`jlwin/unslop_ai`, unreviewed) was blocked by the permission classifier; owner can install via `/plugin`.
- Google Sites privacy page: paste updated `docs/PRIVACY_POLICY.md`; the page being created showed another app's (Invoice) policy text. Slug should be `teamfund-manager-privacy`.
- Smaller: hardcoded strings (no `strings.xml`), currency change relabels amounts, Room schema `3.json` has the same hash as `4.json`.

## Project rules & gotchas
- Ask before any code change, Gradle file change, or Gradle task.
- Room `@Upsert` returns -1 when it updates; never use its return value as the id on edit.
- Player id `0L` = Team Fund (in expense shares and settlement `fromPlayerId`).
- Paid amounts on shares: `expense_shares.paidAmountMinorUnits` holds only payments linked to that expense. Use `getExpensesFlow` / `getAllExpenseSharesFlow` for what is really open; `getExpenseById` and `getExpensesForMatchFlow` return the stored value.
- Money behaviour follows `docs/PAYMENT_RULES.md`; change the rule there first, then the code.
- Owner's saved data must survive every update: never uninstall, never change the schema without a migration and its test, keep the same applicationId and signing key.
- All money is Long minor units (2 decimals); parse with `MoneyFormatter.toMinorUnits`.
- No schema change in 2026-11-11 work; DB still version 10.
- Ground-fee expenses created from a match are found by title prefix `Ground fee — ` (`GROUND_FEE_TITLE_PREFIX`); do not change it without a migration.
- Roborazzi writes store images only with `-Proborazzi.test.record=true`.
- Machine needs `org.gradle.java.home` (JDK 17) in `~/.gradle/gradle.properties`.
