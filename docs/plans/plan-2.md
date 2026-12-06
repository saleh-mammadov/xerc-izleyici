# Plan 2 — Full app

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the Plan 1 capture tool into the complete "Xərc izləyici" app described in the spec: monthly budget, manual and Wallet-recorded expenses, categories with learning, home screen with thin donut, subscriptions, debts, tags, review list, reminders/alerts, backup, lock, widget, Quick Settings tile and quick cash entry.

**Architecture:** Single `:app` module, manual DI (`AppGraph` on `XercApp`). Layers: `domain/` pure Kotlin (money, periods, parsing, matching — JVM-tested), `data/` Room v2 + repositories, `settings/` DataStore, `ui/` Compose screens (one package per screen, ViewModel + Screen), `work/` WorkManager workers, `notify/` notifications + receivers, `system/` tile, widget, lock. Screens follow the Stitch exports in `docs/stitch/` (see `docs/stitch/README.md`); where Stitch and the spec disagree, the spec wins.

**Tech Stack:** Kotlin, Compose Material 3, Navigation Compose, Room 2.8 (KSP), DataStore Preferences, WorkManager, Jetpack Glance, androidx.biometric, kotlinx.serialization (JSON), JUnit4 + Robolectric + coroutines-test.

**Spec:** `docs/design.md` (Azerbaijani; section numbers below refer to it). Plan 1: `docs/plans/plan-1.md`.

## Global Constraints
- Package `app.xercizleyici`; minSdk 26, compileSdk 36, targetSdk 36. Do NOT upgrade existing pinned versions (androidx is capped for compileSdk 36). New libraries: pick the newest version that compiles with compileSdk 36 / AGP 9.5.3 / Kotlin 2.5.0.
- NEVER `android.permission.INTERNET` (spec §4). Allowed permissions: `POST_NOTIFICATIONS`, `USE_BIOMETRIC`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `VIBRATE`, `RECEIVE_BOOT_COMPLETED`.
- Money is `Long` minor units (qəpik). Display format `1 234,56 ₼` (space thousands separator, comma decimal, space + `₼`). Never Float/Double for money.
- All UI text Azerbaijani, sentence case, strings in `res/values/strings.xml`.
- Colors: background `#000000`; card surface `#121212`; primary text `#FFFFFF`; secondary `#9C9C9C`; spent/negative red `#FF5C5C`; remaining/positive green `#3DDC84`; primary buttons green `#3DDC84` with black text; donut "remaining" segment white `#FFFFFF`.
- Category seeds (fixed ids, color fixed per category, never by rank): 1 Ərzaq `#338CED`, 2 Kafe və restoran `#E76624`, 3 Nəqliyyat `#00A888`, 4 Abunəliklər `#D28E05`, 5 Əyləncə `#E24D8B`, 6 Sağlamlıq `#0AAC23`, 7 Geyim `#9887EF`, 8 Digər `#EB6263`, 9 Kateqoriyasız `#8A8A8A`. Max 9 categories; names editable; no adding.
- Budget is MONTHLY. Period start day default 1, setting 1–28; a change applies from the next period; past periods keep their bounds and amounts; no carry-over (spec §7.1).
- Database: Room version 2 with `AutoMigration(from = 1, to = 2)`; never `fallbackToDestructiveMigration`. Plan 1 tables/columns unchanged.
- No DB/disk work on the main thread. Services/receivers/workers never crash (catch + `Log.w`).
- Wallet: `ExpenseRepository` never double-counts (spec §4, §7.2, §7.5). Expenses with status `NEEDS_AZN` are excluded from all totals until an AZN amount is set.
- Cash entry (`QuickEntryActivity`) never asks for the biometric lock (spec §7.4, §7.11).
- Commit messages end with a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus
1. Amount input `12+3,5`, `1 234,5`, `10.25`, trailing operator, 3 decimals → correct minor value or `null` (Task 1 tests).
2. Period bounds at month ends and start days 1/10/28, Feb, year change (Task 1 tests).
3. A Wallet payment for a subscription is counted once whether it arrives before or after the scheduled subscription charge (Task 11 tests).
4. Delete → "Geri al" restores the expense with its tags (Task 4 test `delete_thenRestore_keepsTags`).
5. Upgrade from the Plan 1 database (v1 with raw notifications) keeps rows and seeds categories (Task 2 migration test).

## Shared contracts (names every task uses)
- `app.xercizleyici.XercApp : Application` with `lateinit var graph: AppGraph`; `val Context.graph: AppGraph get() = (applicationContext as XercApp).graph` (in `XercApp.kt`).
- `app.xercizleyici.AppGraph(context: Context)` exposes `db: AppDatabase`, `settings: SettingsStore`, and (from Task 4 on) `categories`, `budget`, `expenses`, `tags`, `debts`; Task 10 adds `subscriptions`; Task 11 adds `review`; Task 12 adds `backup`. Repositories are `by lazy`.
- Routes (`ui/nav/Routes.kt`, `object Routes`): `ONBOARDING = "onboarding"`, `SETUP = "setup/{step}"`, `HOME = "home"`, `CATEGORY = "category/{id}"`, `REVIEW = "review"`, `DEBTS = "debts"`, `TAG = "tag/{name}"`, `SUBSCRIPTIONS = "subscriptions"`, `SUBSCRIPTION_EDIT = "subscription/{id}"` (id 0 = new), `CATEGORIES = "categories"`, `SETTINGS = "settings"`, `RAW = "raw"`. Bottom bar: Ana səhifə (HOME) / Abunəliklər (SUBSCRIPTIONS) / Ayarlar (SETTINGS).
- Each screen task registers its routes in its own `ui/<feature>/<Feature>Nav.kt` as `fun NavGraphBuilder.<feature>Graph(nav: NavController)`; Task 3 calls all of them from `AppNavHost` (stubs exist from Task 3, tasks replace the stub bodies).
- Quick cash entry: `app.xercizleyici.ui.entry.QuickEntryActivity` (exported=false except via the alias), extras `EXTRA_EXPENSE_ID: Long` (edit) absent for new.

---

## Wave 1 (parallel)

### Task 1: Domain logic (pure Kotlin)

**Files:** Create `app/src/main/java/app/xercizleyici/domain/{MoneyFormat,AmountExpression,PeriodMath,MerchantKey,WalletParser,SubscriptionMatch,BudgetMath,QuickPicks}.kt`; tests `app/src/test/java/app/xercizleyici/domain/*Test.kt` (plain JUnit, no Robolectric except WalletParser which builds `RawNotification`).

**Interfaces (Produces):**
- `object MoneyFormat { fun format(minor: Long): String }` — `0→"0,00 ₼"`, `123456→"1 234,56 ₼"`, `-1200→"-12,00 ₼"`, `100000000→"1 000 000,00 ₼"`. Also `fun formatPlain(minor: Long): String` (same without ` ₼`).
- `object AmountExpression { fun evaluate(input: String): Long? }` — operands separated by `+`, `-`, `−`; decimal `,` or `.`; spaces ignored; ≤2 decimals per operand; result may be ≤0 (caller validates). `"12+3,5"→1550`, `"10-2.25"→775`, `"7−2"→500`, `"1 234,5"→123450`, `"0,5"→50`, `""→null`, `"+"→null`, `"5+"→null`, `"5,123"→null`, `"abc"→null`.
- `data class DateRange(val start: LocalDate, val endExclusive: LocalDate) { operator fun contains(d: LocalDate): Boolean }`; `object PeriodMath { fun periodContaining(date: LocalDate, startDay: Int): DateRange; fun next(r: DateRange, startDay: Int): DateRange; fun previous(r: DateRange, startDay: Int): DateRange; fun daysLeft(r: DateRange, today: LocalDate): Int }` — startDay coerced to 1..28. `(2026-12-06,1)→[2026-12-01,2027-01-01)`, `(2026-12-06,10)→[2026-11-10,2026-12-10)`, `(2026-12-10,10)→[2026-12-10,2027-01-10)`, `(2027-02-27,28)→[2027-01-28,2027-02-28)`, `(2027-02-28,28)→[2027-02-28,2027-03-28)`.
- `object MerchantKey { fun normalize(name: String): String }` — lowercase (`İ→i`, `I→ı` not applied: use `lowercase(Locale.ROOT)` then replace `i̇`→`i`), keep Unicode letters/digits only. `"Bravo-Market  #12"→"bravomarket12"`, `"ARAZ"→"araz"`, `"Şəki Çay"→"şəkiçay"`, `"  "→""`.
- `data class ParsedPayment(val amountMinor: Long, val currency: String, val merchant: String?)`; `object WalletParser { fun parse(raw: RawNotification): ParsedPayment?; fun isRefund(raw: RawNotification): Boolean }`. Search fields in order title, titleBig, text, bigText, subText, summaryText, infoText, textLines. Currency tokens (case-insensitive) before or after the number: `₼|AZN|man|manat→AZN`, `$|USD→USD`, `€|EUR→EUR`, `₺|TL|TRY→TRY`, `₽|RUB→RUB`, `£|GBP→GBP`. Number: digits with optional thousands groups (space, NBSP, `.` or `,`) and optional decimal part of 1–2 digits after the LAST `.`/`,`. A number without a currency token is not an amount. Refund keywords (case-insensitive): `refund`, `geri qaytar`, `qaytarıldı`, `возврат`, `iade` → `parse` returns null, `isRefund` true. Merchant: first of title/text that does not contain the amount and is not `Google Wallet`/`Google Pay`/`Wallet`; otherwise the amount-bearing text with the amount, currency, and leading `at `/`·`/`-`/`–` removed and trimmed; blank → null. Tests: `("Bravo","23,40 ₼")→(2340,AZN,"Bravo")`; `("Google Wallet","AZN 16.50 at Araz Market")→(1650,AZN,"Araz Market")`; `("Netflix","$9.99")→(999,USD,"Netflix")`; `("Bravo","1 234,56 ₼")→123456`; `("Refund from Bravo","23,40 ₼")→null & isRefund`; `("Find Hub network","This device is now part of the network")→null`; `("Google Wallet","Ödəniş: 5 manat, Metro")→(500,AZN,...)` merchant non-null.
- `object SubscriptionMatch { fun nameMatches(subName: String, merchant: String?): Boolean; fun dueDate(month: YearMonth, dayOfMonth: Int): LocalDate; fun isNear(a: LocalDate, b: LocalDate, days: Int = 3): Boolean }` — nameMatches: both keys ≥3 chars and one contains the other. dueDate clamps to month length (`(2027-02, 31)→2027-02-28`).
- `object BudgetMath { fun remaining(budget: Long, spent: Long): Long; fun percentUsed(budget: Long, spent: Long): Int; fun changePercent(current: Long, previous: Long): Int? }` — percentUsed 0 when budget ≤0, rounded half-up; changePercent null when previous == 0, rounded half-up (`(115,100)→15`, `(92,100)→-8`).
- `data class QuickPickSource(val label: String, val amountMinor: Long, val categoryId: Long, val occurredAt: Long)`; `data class QuickPick(val label: String, val amountMinor: Long, val categoryId: Long)`; `object QuickPicks { fun top(sources: List<QuickPickSource>, now: Long, limit: Int = 4): List<QuickPick> }` — only last 30 days, blank labels skipped, group by (label lowercase-trimmed, amount, category), sort count desc then most recent desc; label shown as most recent spelling.

- [ ] Write all tests above (RED), implement, GREEN, run full suite, commit `feat: domain logic`.

### Task 2: Database v2

**Files:** Create `data/{Category,Expense,MerchantRule,Subscription,BudgetPeriod,Debt,Tag,ExpenseTag,ReviewItem}.kt` (entities) and matching `*Dao.kt`; `data/Constants.kt`; Modify `data/AppDatabase.kt`; regenerate `app/schemas/.../2.json`; tests `data/*DaoTest.kt`, `data/MigrationTest.kt`.

**Interfaces (Produces):**
- `object CategoryIds { const val ERZAQ = 1L; KAFE = 2L; NEQLIYYAT = 3L; ABUNELIK = 4L; EYLENCE = 5L; SAGLAMLIQ = 6L; GEYIM = 7L; DIGER = 8L; KATEQORIYASIZ = 9L }`; `object ExpenseSource { const val WALLET="WALLET"; CASH="CASH"; SUBSCRIPTION="SUBSCRIPTION" }`; `object ExpenseStatus { const val OK="OK"; NEEDS_AZN="NEEDS_AZN"; POSSIBLE_DUPLICATE="POSSIBLE_DUPLICATE" }`; `object ReviewReason { const val UNPARSED="UNPARSED"; POSSIBLE_DUPLICATE="POSSIBLE_DUPLICATE"; NEEDS_AZN="NEEDS_AZN"; REFUND="REFUND" }`; `object DebtDirection { const val LENT="LENT"; BORROWED="BORROWED" }`; `val CategorySeeds: List<Category>` (the 9 seeds from Global Constraints, `sortOrder` = id).
- Entities (all `data class`, table names snake_case):
  - `Category(@PrimaryKey val id: Long, val name: String, val colorArgb: Long, val sortOrder: Int)`
  - `Expense(@PrimaryKey(autoGenerate=true) id: Long = 0, amountMinor: Long, currency: String = "AZN", categoryId: Long, merchant: String?, note: String?, occurredAt: Long, source: String, status: String = "OK", rawNotificationId: Long? = null, subscriptionId: Long? = null, createdAt: Long)`, indices on `occurredAt`, `categoryId`.
  - `MerchantRule(@PrimaryKey merchantKey: String, categoryId: Long)`
  - `Subscription(id auto, name: String, amountMinor: Long, dayOfMonth: Int, categoryId: Long = 4, active: Boolean = true, lastChargedEpochDay: Long? = null)`
  - `BudgetPeriod(id auto, startEpochDay: Long (unique), endEpochDayExclusive: Long, budgetMinor: Long)`
  - `Debt(id auto, person: String, amountMinor: Long, direction: String, occurredAt: Long, note: String?, settledAt: Long? = null)`
  - `Tag(id auto, name: String (unique; stored lowercase without '#'))`
  - `ExpenseTag(expenseId: Long, tagId: Long)` composite PK, FKs CASCADE on delete, index on tagId.
  - `ReviewItem(id auto, rawNotificationId: Long?, expenseId: Long?, reason: String, createdAt: Long, resolved: Boolean = false)`
- DAOs (suspend writes, Flow reads): `CategoryDao(insertAllIgnore, observeAll ORDER BY sortOrder, rename(id,name), getAll)`, `ExpenseDao(insert, update, delete, getById, observeBetween(from,to) ORDER BY occurredAt DESC, observeByCategoryBetween(categoryId,from,to), observeCategoryTotals(from,to): Flow<List<CategoryTotal>>` with `data class CategoryTotal(categoryId: Long, totalMinor: Long)` counting only `currency='AZN' AND status != 'NEEDS_AZN'`, `observeTotal(from,to): Flow<Long>` same filter, `sinceForQuickPicks(since): List<Expense>`, `walletBetween(from,to): List<Expense>`, `bySubscriptionBetween(subId, from, to): List<Expense>`, `countCashBetween(from,to): Int`)`, `MerchantRuleDao(upsert, get(key))`, `SubscriptionDao(upsert, delete, observeAll, activeAll, getById)`, `BudgetPeriodDao(insert, update, containing(epochDay): BudgetPeriod?, observeContaining(epochDay): Flow<BudgetPeriod?>, latest(): BudgetPeriod?, before(startEpochDay): BudgetPeriod?, after(startEpochDay): BudgetPeriod?)`, `DebtDao(insert, update, observeAll, observeOpenTotals(): Flow<List<DirectionTotal>>)`, `TagDao(insertIgnore, getByName, observeAll, tagsForExpense(expenseId), link(ExpenseTag), unlinkAll(expenseId), observeExpensesForTag(name): Flow<List<Expense>>)`, `ReviewItemDao(insert, update, observeOpen ORDER BY createdAt DESC, observeOpenCount(): Flow<Int>, getById)`.
- `AppDatabase` version 2, `autoMigrations = [AutoMigration(from = 1, to = 2)]`, `exportSchema = true`, all DAOs exposed (`categoryDao()`, `expenseDao()`, ...).

- [ ] Tests: `categoryTotals_excludeNeedsAzn`, `observeTotal_onlyRange`, `expenseTag_cascadeOnDelete`, `budgetPeriod_containing`, `migration1To2_keepsRawNotifications` (MigrationTestHelper: create v1 with one raw row from `1.json`, migrate, row present, new tables exist). RED → implement → GREEN → full suite → commit `feat: database v2`.

### Task 3: Foundation (dependencies, app class, theme, settings, navigation shell)

**Files:** Modify `gradle/libs.versions.toml`, `app/build.gradle.kts` (add navigation-compose, datastore-preferences, work-runtime-ktx, glance-appwidget + glance-material3, biometric, kotlinx-serialization-json + plugin, material-icons-extended if needed); Create `XercApp.kt`, `AppGraph.kt`, `settings/{AppSettings,SettingsStore}.kt`, `notify/Channels.kt`, `ui/theme/{Color,Type,Theme}.kt` (replace Plan 1 theme, keep `XercTheme` name), `ui/nav/{Routes,AppNavHost,BottomBar}.kt`, stub `ui/<feature>/<Feature>Nav.kt` for: onboarding, setup, home, category, review, debts, tag, subscriptions, categories, settings, raw; Modify `MainActivity.kt`, `AndroidManifest.xml` (application name, permissions from Global Constraints, no INTERNET); tests `settings/SettingsStoreTest.kt`.

**Interfaces (Produces):**
- `data class AppSettings(val onboardingDone: Boolean = false, val periodStartDay: Int = 1, val pendingPeriodStartDay: Int? = null, val budgetAlertsEnabled: Boolean = true, val subscriptionReminderEnabled: Boolean = true, val monthSummaryEnabled: Boolean = true, val eveningReminderEnabled: Boolean = true, val eveningReminderMinutes: Int = 1260, val walletExpenseNotificationsEnabled: Boolean = true, val biometricLockEnabled: Boolean = false, val backupFolderUri: String? = null, val lastBackupAt: Long? = null, val lastBackupFailed: Boolean = false, val budgetAlert80PeriodStart: Long? = null, val budgetAlert100PeriodStart: Long? = null, val setupStepsSkipped: Set<Int> = emptySet())`
- `class SettingsStore(context: Context) { val settings: Flow<AppSettings>; suspend fun current(): AppSettings; suspend fun update(transform: (AppSettings) -> AppSettings) }` (Preferences DataStore file `settings`).
- `object Channels { const val WALLET = "wallet_expenses"; REMINDERS = "reminders"; ALERTS = "budget_alerts"; SUMMARY = "month_summary"; fun createAll(context: Context) }` — names in Azerbaijani; WALLET low importance (silent) for recognised merchants is handled by a second channel `WALLET_NEW = "wallet_new_merchant"` default importance.
- `XercApp.onCreate`: create `AppGraph`, `Channels.createAll`. `MainActivity`: `XercTheme { AppNavHost(...) }`; start destination `ONBOARDING` when `!onboardingDone` else `HOME`; bottom bar visible on HOME/SUBSCRIPTIONS/SETTINGS.
- Theme tokens in `Color.kt`: `XercColors` object with all Global Constraints colors + `categoryColor(id: Long): Color`.
- Each stub `<feature>Graph` registers its route(s) with a placeholder `Text(<screen name>)`, so the app builds and navigates before screens exist.

- [ ] Test `settingsStore_defaultsAndUpdate` (Robolectric). Build `testDebugUnitTest assembleDebug`, INTERNET count 0, commit `feat: app foundation`.

---

## Wave 2 (parallel; needs Wave 1 merged)

### Task 4: Core repositories

**Files:** Create `data/repo/{CategoryRepository,BudgetRepository,ExpenseRepository,TagRepository,DebtRepository}.kt`; Modify `AppGraph.kt`; tests `data/repo/*Test.kt` (Robolectric, in-memory DB, fake clock via `now: () -> Long` / `today: () -> LocalDate` constructor params).

**Interfaces (Produces):**
- `CategoryRepository(db) { suspend fun ensureSeeded(); fun observeAll(): Flow<List<Category>>; suspend fun rename(id: Long, name: String) }` — `XercApp.onCreate` calls `ensureSeeded()` on IO.
- `BudgetRepository(db, settings, today) { suspend fun currentPeriod(): BudgetPeriod?; suspend fun periodContaining(date: LocalDate): BudgetPeriod?; fun observePeriodContaining(date: LocalDate): Flow<BudgetPeriod?>; suspend fun previousOf(p: BudgetPeriod): BudgetPeriod?; suspend fun nextOf(p: BudgetPeriod): BudgetPeriod?; suspend fun setInitialBudget(minor: Long); suspend fun setCurrentBudget(minor: Long); suspend fun setStartDay(day: Int); suspend fun ensurePeriodsUpTo(date: LocalDate) }` — periods are created lazily from the latest period with the latest budget; `setStartDay` stores `pendingPeriodStartDay`, applied when the next period is created.
- `data class ExpenseWithTags(val expense: Expense, val tags: List<String>)`; `data class DeletedExpense(val expense: Expense, val tags: List<String>)`
- `ExpenseRepository(db, now) { suspend fun addManual(amountMinor: Long, categoryId: Long, note: String?, occurredAt: Long, tags: List<String>, source: String = ExpenseSource.CASH): Long; suspend fun update(expense: Expense, tags: List<String>); suspend fun delete(id: Long): DeletedExpense?; suspend fun restore(d: DeletedExpense): Long; suspend fun setCategory(expenseId: Long, categoryId: Long); fun observeExpenses(range: DateRange, categoryId: Long? = null): Flow<List<ExpenseWithTags>>; fun observeCategoryTotals(range: DateRange): Flow<Map<Long, Long>>; fun observeSpent(range: DateRange): Flow<Long>; suspend fun quickPicks(): List<QuickPick> }` — `setCategory` also upserts `MerchantRule(MerchantKey.normalize(merchant), categoryId)` when merchant is non-blank. Ranges convert with the device zone (`ZoneId.systemDefault()`).
- `TagRepository(db) { fun observeAll(): Flow<List<Tag>>; fun observeExpensesForTag(name: String): Flow<List<Expense>> }` (tag names normalized: trim, drop leading `#`, lowercase).
- `data class DebtTotals(val lentOpen: Long, val borrowedOpen: Long)`; `DebtRepository(db, now) { fun observe(direction: String): Flow<List<Debt>>; fun observeTotals(): Flow<DebtTotals>; suspend fun add(person: String, amountMinor: Long, direction: String, occurredAt: Long, note: String?); suspend fun settle(id: Long) }` — debts never affect budget totals.

- [ ] Tests: `addManual_thenTotalsByCategory`, `delete_thenRestore_keepsTags`, `setCategory_learnsMerchantRule`, `currentPeriod_createsNextPeriodWithSameBudget`, `setStartDay_appliesFromNextPeriod`, `setCurrentBudget_doesNotChangePastPeriods`, `quickPicks_topFour`, `debtTotals_ignoreSettled`. Commit `feat: core repositories`.

### Task 5: UI kit

**Files:** Create `ui/kit/{DonutChart,MoneyText,AmountKeypad,CategoryChip,SectionCard,Banner,SwipeToActionRow,PrimaryButton,MonthSwitcher,PeriodChips}.kt`; tests `ui/kit/DonutGeometryTest.kt`.

**Interfaces (Produces):**
- `data class DonutSlice(val key: Long, val color: Color, val value: Long)`; `@Composable fun DonutChart(slices: List<DonutSlice>, centerTop: String, centerMain: String, centerMainColor: Color, centerBottom: String, selectedKey: Long?, onSliceTap: (Long?) -> Unit, modifier: Modifier = Modifier)` — THIN ring (stroke ≈ 4.5% of diameter, spec "nazik halqa"), 2–3° gap between slices, selected slice drawn ~1.6× thicker; tap on a slice selects, tap elsewhere → `null`. Pure helper `object DonutGeometry { fun sweeps(values: List<Long>, gapDegrees: Float): List<Pair<Float, Float>>; fun sliceAt(angleDegrees: Float, sweeps: List<Pair<Float, Float>>): Int? }` (start angle −90°).
- `@Composable fun MoneyText(minor: Long, color: Color, style: TextStyle)` uses `MoneyFormat`.
- `@Composable fun AmountKeypad(onKey: (Char) -> Unit, onBackspace: () -> Unit)` keys `1-9`, `,`, `0`, `⌫`, `+`, `−` (sends `-`).
- `@Composable fun CategoryChip(name: String, color: Color, selected: Boolean, onClick: () -> Unit)`; `PeriodChips(selected: Period, onSelect: (Period) -> Unit)` with `enum class Period { WEEK, MONTH, ALL }` labels "Bu həftə"/"Bu ay"/"Hamısı"; `MonthSwitcher(label: String, onPrev, onNext, nextEnabled: Boolean)`; `Banner(text, color, onClick)`; `SwipeToActionRow(onSwipeLeft /*delete, red*/, onSwipeRight /*category*/, content)`; `PrimaryButton(text, onClick, enabled)` green/black; `SectionCard(content)` #121212, 16dp radius.
- Match `docs/stitch/` visuals (README).

- [ ] Tests: `sweeps_sumTo360MinusGaps`, `sliceAt_findsSlice`, `sliceAt_gapReturnsNull`. Build, commit `feat: ui kit`.

### Task 6: Quick entry shell + system entry points

**Files:** Create `ui/entry/QuickEntryActivity.kt` (hosts `EntryScreen` from Task 9 via a placeholder composable `EntryHost(expenseId: Long?, onDone: () -> Unit)` in `ui/entry/EntryHost.kt` — Task 9 replaces its body), `system/CashTileService.kt`; Modify manifest: `activity-alias` "Nağd xərc" (`.ui.entry.QuickEntryAlias`, own icon `@drawable/ic_cash_entry`, launcher category, targets QuickEntryActivity, `taskAffinity` separate, `excludeFromRecents=true`), static shortcut `res/xml/shortcuts.xml` (id `cash`, label "Nağd xərc"), QS tile service (label "Nağd xərc", `BIND_QUICK_SETTINGS_TILE`), adaptive app icon (black background, white ₼ glyph) and `ic_cash_entry`.

- [ ] Test `tile_startsQuickEntry` (Robolectric: `onClick` launches an intent for QuickEntryActivity — use `startActivityAndCollapse(PendingIntent)` on API 34+, intent otherwise). Build; `aapt2 dump badging` (or merged manifest) shows two launcher entries. Commit `feat: quick entry points`.

---

## Wave 3 (parallel; needs Wave 2 merged). Every screen: ViewModel exposing `StateFlow<UiState>`, built with `viewModelFactory { initializer { ... context.graph ... } }`; Stitch file named in brief.

### Task 7: Onboarding, setup guide, lock
- `ui/onboarding/`: "Aylıq büdcəni daxil et" (`01-onboarding-budget.png`): amount field with keypad, presets 500/800/1 200 ₼, "Başla" → `budget.setInitialBudget`, then SETUP step 1.
- `ui/setup/`: 3 steps (spec §7.12e.1; Stitch `07..09`): 1 notification access (`ListenerStatus.settingsIntent()`), 2 battery (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with `package:` uri, fallback `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`; text explains Samsung "Sleeping apps"), 3 notifications (`POST_NOTIFICATIONS` runtime request on API 33+). "Sonra" records skipped step; last step → `onboardingDone = true`, HOME.
- `system/AppLock.kt`: when `biometricLockEnabled`, `MainActivity` shows the lock screen ("Xərc izləyici kilidlidir", "Kilidi aç") on start and after >60 s in background; `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` (API 30+; API <30 `setDeviceCredentialAllowed`). `MainActivity` becomes `FragmentActivity`. QuickEntryActivity untouched.
- Tests: `OnboardingViewModelTest.start_savesBudgetAndMarksStep`, `AppLockTest.needsUnlock_afterSixtySeconds`.

### Task 8: Home
- `ui/home/` (Stitch `02-home.png`): header 3 numbers "Aylıq büdcə" white / "Xərclənən" red / "Qalan" green (red if negative); debts line "Sənə borclu: X · Sənin borcun: Y" when any open (→ DEBTS); banners: listener off "Avtomatik qeyd işləmir — düzəlt" (→ SETUP/1 or listener settings), review count "N Wallet bildirişi yoxlanmalıdır" (→ REVIEW; count from Task 11's flow — until then use `flowOf(0)` via an interface `ReviewCountSource` in `ui/home/HomeDeps.kt` that Task 11 implements), backup failure "Ehtiyat nüsxə alınmadı"; MonthSwitcher "‹ Dekabr 2026 ›" (Azerbaijani month names); PeriodChips (default "Bu ay"); DonutChart: on MONTH with remaining slice white (value = max(remaining,0)), center "Qalan / X / büdcənin N%-i"; WEEK/ALL: no white slice, center "Cəmi / X"; selected slice → center shows category name, amount, percent of spent; list of categories with dot, name, amount, change vs previous period ("+15%" red, "−8%" green, hidden when previous 0; MONTH only), tap → CATEGORY/{id}; FAB "+ Xərc" → QuickEntryActivity.
- Tests: `HomeViewModelTest.monthState_hasRemainingSlice`, `weekState_noRemainingSlice`, `negativeRemaining_isRed`, `changePercent_hiddenWhenNoPrevious`.

### Task 9: Cash entry, edit sheet, category detail
- `ui/entry/EntryScreen.kt` (Stitch `04-cash-entry.png`): quick-pick chips (repo `quickPicks()`; tap = save immediately + haptic + finish), amount expression with live "= 15,50 ₼" (AmountExpression), keypad, category chips (last used first), "İndi"/"Dünən" chips + date picker, note, tags field (`#` chips), "Yadda saxla" (disabled when result ≤0 or null; shows error "Məbləğ düzgün deyil"); on save: haptic, finish. Edit mode (`EXTRA_EXPENSE_ID`) prefilled, title "Xərci redaktə et".
- `ui/category/` (Stitch `03-category-detail.png`, edit sheet `10-...`): list for the selected period/category; `SwipeToActionRow`: left → delete + snackbar "Xərc silindi" with "Geri al" (5 s, `restore`), right → category picker bottom sheet (`setCategory`, learns); tap → edit bottom sheet (amount, category, note, date, tags, "Yadda saxla", red "Sil").
- Tests: `EntryViewModelTest.save_validExpression_addsExpense`, `save_invalid_showsError`, `quickPick_savesImmediately`, `CategoryViewModelTest.swipeDelete_thenUndo_restores`.

### Task 10: Subscriptions, debts, tags, categories
- `data/repo/SubscriptionRepository(db, today) { fun observeAll(): Flow<List<Subscription>>; suspend fun upsert(s: Subscription): Long; suspend fun delete(id: Long); suspend fun applyPriceChange(id: Long, newMinor: Long); suspend fun chargeDue(): List<Long>; suspend fun dueTomorrow(): List<Subscription> }` — `chargeDue`: for each active sub with due date (this month, clamped) ≤ today and `lastChargedEpochDay < due`: if a WALLET expense with `nameMatches` and same or any amount exists within ±3 days of due → mark charged, no new expense; else insert SUBSCRIPTION expense (category = sub.categoryId, merchant = name, occurredAt = due at 12:00) and mark charged. Add to `AppGraph`.
- Screens: Subscriptions list + add/edit form (name, amount, day 1–31, category) (Stitch `05`, `14`); Debts with tabs "Sənə borclu"/"Sənin borcun", "Qaytarıldı", add sheet "Borc verdim"/"Borc aldım" (Stitch `12`); Tag screen "#səyahət" with total and list (Stitch `13`); Categories rename list (Stitch `15`).
- Tests: `SubscriptionRepositoryTest.chargeDue_insertsOnce`, `chargeDue_skipsWhenWalletAlreadyPaid`, `dueDate_clampsToMonthEnd`, `DebtsViewModelTest.settle_movesOutOfOpen`.

---

## Wave 4 (parallel; needs Wave 3 merged)

### Task 11: Wallet integration + review
- `data/repo/ReviewRepository` and `ExpenseRepository.addFromWallet(rawId: Long, raw: RawNotification): WalletOutcome` (put Wallet logic in `data/repo/WalletIngest.kt` used by ExpenseRepository) with `sealed interface WalletOutcome { data class Recorded(val expenseId: Long, val categoryId: Long, val merchant: String?, val amountMinor: Long, val currency: String, val knownMerchant: Boolean, val priceChange: PriceChange?) ; data class NeedsReview(val reviewId: Long); data object NotPayment }`, `data class PriceChange(val subscriptionId: Long, val name: String, val oldMinor: Long, val newMinor: Long)`.
  Rules (spec §7.2, §7.5, §7.12e.3): refund → ReviewItem REFUND; unparsed from Wallet package → UNPARSED; unparsed from gms → NotPayment (nothing stored besides raw); currency ≠ AZN → status NEEDS_AZN + ReviewItem NEEDS_AZN; category = MerchantRule ?: KATEQORIYASIZ; same amount + same merchant key within 120 000 ms of another WALLET expense → status POSSIBLE_DUPLICATE + ReviewItem; subscription match (nameMatches, due within ±3 days): if a SUBSCRIPTION expense for it exists in that window → convert it (source WALLET, raw id, merchant, wallet amount) — no new row; else new expense with subscriptionId + category of sub and mark sub charged; AZN amount differs from sub amount → `priceChange`.
- `WalletListenerService.capture` calls `addFromWallet` after storing raw (only for new raw rows), then `WalletNotifier.show(outcome)` when `walletExpenseNotificationsEnabled`: known merchant → silent notification "Bravo 23,40 ₼ → Ərzaq"; new merchant → "Yeni mağaza: Araz 16,50 ₼" with 3 action buttons = 3 most-used categories (`CategoryActionReceiver` → `setCategory`, updates notification); price change → notification "Spotify 9,99 → 11,99 ₼. Yenilənsin?" action "Yenilə" (`PriceChangeReceiver`).
- `ui/review/` (Stitch `11`): open items; UNPARSED shows raw text + "Xərc kimi əlavə et" (amount + category sheet) / "Sil"; POSSIBLE_DUPLICATE "Saxla"/"Sil"; NEEDS_AZN amount entry "₼ məbləğini daxil et"; REFUND "Sil"/"Xərc kimi saxla". Implement `ReviewCountSource` for Home.
- Tests (`WalletIngestTest`): `aznPayment_recordedWithLearnedCategory`, `unknownMerchant_uncategorized`, `usd_needsAznAndExcludedFromTotals`, `duplicateWithinTwoMinutes_flagged`, `subscriptionChargedFirst_thenWallet_convertsNotDuplicates`, `walletFirst_thenChargeDue_noSecondExpense`, `priceChange_detected`, `refund_goesToReview`, `gmsNonPayment_ignored`.

### Task 12: Settings, backup, raw list
- `ui/settings/` (Stitch `06`/`16`): rows exactly as spec §7.13 + Stitch: Aylıq büdcəni dəyiş (dialog, keypad), Ayın başlanğıc günü (1–28, note "Növbəti aydan tətbiq olunur"), Kateqoriyalar, Borclar, toggles (budget alerts, subscription reminder, month summary, evening reminder + time picker, Wallet expense notifications, fingerprint lock), Bildiriş girişi status (Aktiv/Deaktiv + "Son avtomatik qeyd: …" from `observeLastPostTime`), Son Wallet bildirişləri (xam) → RAW (reuse Plan 1 `CaptureScreen` content, restyled), Avtomatik ehtiyat qovluğu (`OpenDocumentTree`, persist permission) + "Son nüsxə: …", Fayla çıxar (`CreateDocument("application/json")`, name `xerc-izleyici-YYYY-MM-DD.json`), Fayldan yüklə (`OpenDocument`, confirmation dialog "Mövcud məlumat əvəz olunacaq", then replace).
- `data/backup/BackupRepository(db, settings)` with kotlinx.serialization: `suspend fun export(out: OutputStream)`, `suspend fun import(input: InputStream)` (JSON `{ "format": 1, "exportedAt": ..., categories, expenses, merchantRules, subscriptions, budgetPeriods, debts, tags, expenseTags, reviewItems }`; raw notifications excluded; import runs in one transaction replacing all those tables; rejects unknown `format` with `IllegalArgumentException`).
- `work/BackupWorker` weekly (`PeriodicWorkRequest` 7 days, unique `weekly_backup`, scheduled when a folder is chosen): writes `xerc-izleyici-YYYY-MM-DD.json` via `DocumentFile`, keeps newest 4, sets `lastBackupAt` / `lastBackupFailed`.
- Tests: `BackupRepositoryTest.exportImport_roundTrip`, `import_rejectsUnknownFormat`, `BackupWorkerTest.keepsNewestFour` (Robolectric, temp dir via a `BackupTarget` interface with a file implementation for tests).

### Task 13: Reminders, alerts, summary, widget
- `work/Scheduler.kt` `fun scheduleAll(context)` called from `XercApp.onCreate` and a `BOOT_COMPLETED` receiver: `DailyWorker` unique periodic 1 day (runs ~09:00 via initial delay): `subscriptions.chargeDue()`, reminders for `dueTomorrow()` ("Sabah Spotify 9,99 ₼ ödəniləcək"), `budget.ensurePeriodsUpTo(today)` and month summary when a new period started ("Noyabr: 742,00 ₼ xərcləndi, büdcədən 58,00 ₼ qaldı, ən çox Ərzaq"; tap → HOME of previous month); `EveningWorker` unique periodic 1 day at `eveningReminderMinutes`: if `countCashBetween(today)` == 0 → "Bu gün nağd xərcin olub?" with action opening QuickEntryActivity.
- `notify/BudgetAlerts.check(graph)` called after every expense insert/update (ExpenseRepository hook `onExpensesChanged` callback set by AppGraph): 80% and 100% once per period (`budgetAlert80PeriodStart`, `budgetAlert100PeriodStart`), texts "Büdcənin 80%-i xərcləndi" / "Aylıq büdcə bitdi".
- `system/widget/` Glance widget 4x2 (Stitch `18`): "Qalan" amount (green, red if negative), "Bu ay", button "+ Nağd" → QuickEntryActivity; updated on expense changes and daily.
- Tests: `BudgetAlertsTest.firesOncePerPeriodAt80And100`, `EveningWorkerTest.noReminderWhenCashExists`, `MonthSummaryTest.textForPreviousPeriod`.

---

## After all tasks
- Final whole-branch review, one fix wave.
- Controller: create AVD "S25_Ultra" (1440×3120, 505 dpi, android-36 Play image), install, open in Android Studio.
