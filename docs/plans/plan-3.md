# Plan 3: Bank bildirişləri, öz köçürmələr, ödənişi bölmə — icra planı

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tətbiq bank tətbiqlərinin (Birbank, Leobank, m10 və tanınan yenilərinin) bildirişlərindən xərcləri yazsın. Öz köçürmələri, nağdlaşdırmanı və bölünmüş ödənişdə başqalarının payını xərcə saymasın. Dinləyici qopanda özü bərpa olunsun.

**Architecture:** Dinləyici hər bildirişi `CaptureGate` ilə yoxlayır: oxu / soruş / at. Oxunan bildiriş xam halda yazılır və `AutoIngest`-ə gedir. Wallet/GMS indiki `WalletIngest` yolu ilə gedir. Bank paketləri `BankClassifier` ilə növə ayrılır (alış, öz köçürmə, başqasına köçürmə, nağdlaşdırma, gələn pul) və `BankIngest` ilə yazılır. Xərcə daxil olmayan hər şey `expense` cədvəlində qalır, amma `kind != 'EXPENSE'` olduğu üçün cəmlərə düşmür. Bölünmüş xərc `myShareMinor` ilə sayılır.

**Tech Stack:** Kotlin 2.5, Jetpack Compose M3, Room (v2 → v3 AutoMigration), DataStore, WorkManager, Robolectric unit testləri. AGP 9.5.3, compileSdk/targetSdk 36, minSdk 26.

**Spec:** `docs/design-banks.md` (təsdiqli). Real nümunələr: `docs/bank-notification-samples.md`. Əsas dizayn: `docs/design.md`.

**Repo:** `C:\Users\USER\AndroidStudioProjects\XercIzleyici`. Branch: `plan-3-banks` (`main`-dən). Testlər: `./gradlew testDebugUnitTest` (Git Bash). Paralel worktree-lərdə `res/values/strings.xml` toqquşması olur. Birləşdirmə baza fayl + hər budağın əlavə etdiyi sətirlərlə edilir, toqquşma işarələrini silməklə yox.

## Global Constraints

- UI mətnləri yalnız Azərbaycan dilində, `strings.xml`-də. Qara fon, mövcud `ui/kit` komponentləri və `XercColors` işlənir. Pul formatı `MoneyFormat` ilə (`1 234,56 ₼`).
- İnternet icazəsi əlavə olunmur. `QUERY_ALL_PACKAGES` əlavə olunmur. Tətbiq siyahısı üçün manifestdə `<queries>` + MAIN/LAUNCHER intent işlənir.
- Başlanğıcda ALLOWED paketlər: `az.kapitalbank.mbanking` (Birbank), `com.ftfarm.leo` (Leobank), `com.m10` (m10), `com.google.android.apps.walletnfcrel` (Google Wallet), `com.google.android.gms` (ongoing olanlar xaric).
- Başlanğıc "Kartlarım": boş (2026-12-09 dəyişdi: real kart nömrələri koda yazılmır; kartlar bildirişlərdən öyrənilir). Testlərdəki nömrələr uydurmadır.
- B ("Yeni bankları avtomatik tanı") və C ("Bankları əllə seç") başlanğıcda açıqdır.
- Cüt qaydası pəncərəsi: 5 dəqiqə (300 000 ms). Fərqli paket arası dublikat pəncərəsi: 2 dəqiqə (120 000 ms).
- Xərc sayılır ⇔ `kind = 'EXPENSE' AND currency = 'AZN' AND status != 'NEEDS_AZN'`. Məbləğ `COALESCE(myShareMinor, amountMinor)`.
- Hər yeni məntiq unit testlə gəlir. Sonda bütün testlər keçir (indi 203+).
- Versiya: `versionCode 4`, `versionName "0.3.0"`.
- Commit müəllifi repo konfiqurasiyasındakıdır. Mesajın sonunda `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

Sabit UI mətnləri (spec-dən):

| Açar | Mətn |
|---|---|
| `bank_new_found` | Yeni bank tapıldı: %1$s. Bildirişləri oxunsun? |
| `bank_yes` / `bank_no` | Bəli / Yox |
| `settings_banks` | Bank tətbiqləri |
| `banks_auto_detect` | Yeni bankları avtomatik tanı |
| `banks_manual_pick` | Bankları əllə seç |
| `banks_reading` | Oxunan tətbiqlər |
| `banks_other_apps` | Telefondakı digər tətbiqlər |
| `banks_my_cards` | Kartlarım |
| `excluded_title` | Xərcə daxil deyil |
| `excluded_note` | Öz kartların arasında köçürmə və nağdlaşdırma xərc sayılmır. |
| `excluded_transfer` / `excluded_cash` / `excluded_split` / `excluded_not_expense` | Köçürmə / Nağdlaşdırma / Bölünmüş: başqalarının payı / Xərc deyil |
| `excluded_is_expense` | Bu xərcdir |
| `split_title` | Ödənişi böl |
| `split_my_share` | Sənin payın neçədir? |
| `split_person` | Kim qaytaracaq? (istəyə bağlı) |
| `split_cancel` | Bölməni ləğv et |
| `split_amount_of_total` | %1$s · ümumi %2$s |
| `split_action` | Böl |
| `review_transfer_expense` / `review_transfer_debt` / `review_not_expense` | Xərc / Borc / Xərc deyil |

## Review Focus

1. **Balans sətri məbləğ kimi götürülür.** "Balans: 150.0 AZN" və "Balans 50.00 ₼" heç vaxt məbləğ deyil. → Task 2: `amount_ignoresBalanceLine`.
2. **Şəxsi mesajda pul məbləği var** (WhatsApp: "50 ₼ göndər, kart ****1234"). Heç bir mətn bazaya yazılmamalıdır. Ən çoxu bir sual verilir, "Yox"dan sonra bir daha soruşulmur. → Task 3: `gate_deniedNeverAsks`, `listener_askWritesNothing`.
3. **Öz köçürmənin gələn tərəfi əvvəl gəlir** (Leobank 11 san. əvvəl). Çıxan tərəf yenə də xərc olmamalıdır. → Task 4: `pair_incomingFirst`, `pair_outgoingFirst`.
4. **Pay sərhəddə** (pay = ümumi; pay = 0; pay > ümumi; vergüllü giriş "8,5"). → Task 9: `split_fullShareClears`, `split_zeroRejected`, `split_overTotalRejected`, `split_twentyEight`.
5. **Köhnə (format 1) ehtiyat nüsxənin bərpası** yeniləmədən sonra. Bütün xərclər `EXPENSE` kimi gəlməli, banklar və kartlar başlanğıc dəyərdə qalmalıdır. → Task 6: `restore_format1_defaults`.

---

## Fayl xəritəsi

| Fayl | Məsuliyyət | Task |
|---|---|---|
| `data/Expense.kt`, `data/Constants.kt` | yeni sütunlar, `ExpenseKind`, `ExpenseSource.BANK`, yeni `ReviewReason`-lar | 1 |
| `data/SourceApp.kt`, `data/SourceAppDao.kt` (yeni) | paket vəziyyəti | 1 |
| `data/OwnCard.kt`, `data/OwnCardDao.kt` (yeni) | Kartlarım | 1 |
| `data/AppDatabase.kt`, `data/ExpenseDao.kt` | v3, seed, cəm sorğuları | 1 |
| `domain/BankText.kt`, `domain/BankClassifier.kt` (yeni), `domain/WalletParser.kt` | mətn təmizləmə, növ ayırma | 2 |
| `capture/CaptureGate.kt` (yeni), `capture/CapturedPackages.kt` (silinir), `capture/WalletListenerService.kt`, `capture/PendingBankQuestions.kt` (yeni), `notify/NewBankNotifier.kt` + `notify/NewBankReceiver.kt` (yeni), `data/repo/SourceRepository.kt` (yeni), `settings/*` | mənbə qərarı, sual | 3 |
| `data/repo/AutoIngest.kt`, `data/repo/BankIngest.kt` (yeni), `data/repo/WalletIngest.kt`, `data/repo/ReviewRepository.kt` | yazma qaydaları | 4 |
| `capture/ListenerStatus.kt`, `notify/BootReceiver.kt`, `notify/PackageReplacedReceiver.kt` (yeni), `work/ListenerWatchdogWorker.kt` (yeni), `work/Scheduler.kt` | özünü bərpa | 5 |
| `data/backup/*` | format 2 | 6 |
| `ui/banks/*` (yeni), `ui/settings/SettingsScreen.kt`, `ui/nav/*`, manifest `<queries>` | Bank tətbiqləri ekranı | 7 |
| `ui/home/*`, `ui/review/*`, `ui/category/CategoryScreen.kt` | Xərcə daxil deyil, review düymələri, bölünmüş sətir, qopuq dinləyici | 8 |
| `data/repo/ExpenseRepository.kt`, `ui/split/*` (yeni), `ui/category/EditExpenseSheet.kt`, `notify/WalletNotifier.kt`, `MainActivity.kt` | ödənişi böl | 9 |

Dalğalar (paralel ~3, fayllar kəsişmir): **0** → **1, 2, 5** → **3, 4, 6, 9** → **7, 8** → **10**.

---

### Task 0: Stitch dizaynı (orkestrator özü, daxili brauzer)

- [ ] **Step 1:** Stitch layihəsində (17174524538426966638), mövcud qara üslubda 4 ekran: "Bank tətbiqləri" (spec 4.2 eskizi), Ana ekranın altında "Xərcə daxil deyil" bloku (spec 4.4), "Ödənişi böl" pəncərəsi (spec 4.6), "Yoxlanmalı"da başqasına köçürmə kartı (Xərc / Borc / Xərc deyil).
- [ ] **Step 2:** PNG və HTML-i `docs/stitch/plan3/`-ə yaz. Spec-i `docs/design-banks.md`-ə, bu planı `docs/plans/plan-3.md`-ə kopyala.
- [ ] **Step 3:** Branch `plan-3-banks` aç. Commit: `docs: plan 3 design, plan and Stitch screens`.

### Task 1: Sxem v3 (yeni sütunlar, mənbə və kart cədvəlləri, cəmlər)

**Files:** Modify `data/Expense.kt`, `data/Constants.kt`, `data/AppDatabase.kt`, `data/ExpenseDao.kt`. Create `data/SourceApp.kt`, `data/SourceAppDao.kt`, `data/OwnCard.kt`, `data/OwnCardDao.kt`. Test `data/MigrationTest.kt`, `data/ExpenseDaoTest.kt`, new `data/SourceAppDaoTest.kt`. Schema JSON `app/schemas/.../3.json`.

**Interfaces — Produces:**
- `Expense` yeni sahələri: `kind: String = ExpenseKind.EXPENSE`, `fromAccount: String? = null`, `toAccount: String? = null`, `myShareMinor: Long? = null`.
- `object ExpenseKind { EXPENSE, OWN_TRANSFER, CASH_WITHDRAWAL, OTHER_TRANSFER, NOT_EXPENSE, INCOMING }` (string sabitləri, adla eyni).
- `ExpenseSource.BANK = "BANK"`. `ReviewReason.UNCONFIRMED_BANK`, `ReviewReason.OTHER_TRANSFER`.
- `@Entity("source_app") data class SourceApp(@PrimaryKey val packageName: String, val state: String, val label: String?, val decidedAt: Long)`; `object SourceState { ALLOWED, DENIED }`.
- `SourceAppDao`: `observeAll(): Flow<List<SourceApp>>`, `suspend get(pkg): SourceApp?`, `suspend upsert(app)`, `suspend allowedPackages(): List<String>`.
- `@Entity("own_card") data class OwnCard(@PrimaryKey val last4: String, val bankLabel: String?, val auto: Boolean, val addedAt: Long)`.
- `OwnCardDao`: `observeAll(): Flow<List<OwnCard>>`, `suspend all(): List<OwnCard>`, `suspend insertIgnore(card): Long`, `suspend delete(last4)`.
- `ExpenseDao`:
  - `observeCategoryTotals` və `observeTotal`: `kind = 'EXPENSE'` şərti, məbləğ `COALESCE(myShareMinor, amountMinor)`.
  - `walletBetween` adı `autoBetween` olur və `source IN ('WALLET','BANK')` şərti alır.
  - Yeni sorğular:
    - `observeExcluded(from, to): Flow<List<Expense>>`: `kind IN ('OWN_TRANSFER','CASH_WITHDRAWAL','NOT_EXPENSE')` və ya `myShareMinor IS NOT NULL`, `occurredAt DESC`.
    - `suspend bankKindBetween(kinds: List<String>, from, to): List<ExpenseWithPackage>`.
  - `data class ExpenseWithPackage(@Embedded val expense: Expense, val packageName: String?)`: `raw_notification` ilə LEFT JOIN.
- `AppDatabase` versiya 3:
  - `AutoMigration(2, 3, spec = SeedBanksSpec)`.
  - Seed (Global Constraints-dəki paketlər və kartlar) həm `SeedBanksSpec.onPostMigrate`-də, həm yeni baza üçün `onCreate` callback-ində yazılır. `label`: Birbank, Leobank, m10, Google Wallet, Google Play xidmətləri.

- [ ] **Step 1: Testləri yaz.**
  - `migrate2to3_keepsExpensesAsExpense`: v2-də 1 xərc → v3-də `kind == "EXPENSE"`, `myShareMinor == null`. 5 `source_app` ALLOWED, 4 `own_card` var.
  - `total_excludesNonExpenseKinds`: EXPENSE 1000 + OWN_TRANSFER 500 + CASH_WITHDRAWAL 300 + NOT_EXPENSE 200 + INCOMING 100 + OTHER_TRANSFER 700 → total 1000.
  - `total_usesMyShare`: amount 3600, myShare 1200 → total 1200, kateqoriya cəmi 1200.
  - `excluded_listsTransfersCashNotExpenseAndSplit`: yuxarıdakı + bölünmüş xərc → 4 sətir (INCOMING və OTHER_TRANSFER yox).
  - `sourceApp_upsertAndAllowed`: DENIED-ə dəyişən paket `allowedPackages()`-dən çıxır.
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*MigrationTest*" --tests "*ExpenseDaoTest*" --tests "*SourceAppDaoTest*"` → FAIL.
- [ ] **Step 3:** Yuxarıdakı interfeysləri yaz. `walletBetween` çağıranlarını (`WalletIngest`) `autoBetween`-ə keçir.
- [ ] **Step 4:** Eyni əmr → PASS. Sonra bütün `testDebugUnitTest` → PASS.
- [ ] **Step 5:** Commit `feat(data): schema v3 with expense kinds, split share, source apps and own cards`.

### Task 2: Bank mətnini təmizləmə və növ ayırma (saf Kotlin)

**Files:** Create `domain/BankText.kt`, `domain/BankClassifier.kt`. Modify `domain/WalletParser.kt`. Test new `domain/BankClassifierTest.kt`, `domain/WalletParserTest.kt`.

**Interfaces — Produces:**
- `object BankText { fun clean(s: String): String }`: U+200E, U+200F, U+202A–U+202E, U+2066–U+2069 simvollarını silir.
- `enum class BankKind { PURCHASE, OWN_TRANSFER, OTHER_TRANSFER, CASH_WITHDRAWAL, INCOMING }`.
- `data class Classified(val kind: BankKind, val amountMinor: Long, val currency: String, val merchant: String?, val sourceCard: String?, val targetCard: String?, val targetBank: String?)`. Kartlar son 4 rəqəmdir.
- `object BankClassifier`:
  - `fun classify(raw: RawNotification, ownCards: Set<String>): Classified?`: məbləğ yoxdursa `null`.
  - `fun looksLikeBankMessage(text: String): Boolean`.
  - `fun account(appLabel: String, card: String?): String`: `"Birbank ••5503"`, kart yoxdursa `"Birbank"`.
- `WalletParser.fields()` sahələri `BankText.clean` ilə təmizləyir. Məbləğ axtarışı `Balans|Balance|Qalıq|Bakiye` ilə başlayan sətirləri keçir (açar söz sətrin əvvəlindədir, `:` olub-olmaması fərq etmir).

Növ qaydaları (yuxarıdan aşağı ilk uyğun gələn):
1. **INCOMING:** title/text-də `🤑` və ya `mədaxil|daxil oldu|received|credited`, və ya məbləğ `+` ilə başlayır.
2. **CASH_WITHDRAWAL:** `nağdlaşdırma|nağd pul|ATM|cash withdrawal`.
3. **Köçürmə:** `köçürmə|transfer|köçürməni alan`.
   - Hədəf kart `ownCards` içindədirsə **OWN_TRANSFER**, yoxsa **OTHER_TRANSFER**.
   - Hədəf: `alan\s+(\S+)[・•*\s]*(\d{4})` → `targetBank`, `targetCard`.
4. Qalan hər şey **PURCHASE**.

Göndərən kart: `(?:Kart|Card)\s*:?\s*[\d*•]*?(\d{4})(?!\d)` → `sourceCard`.

- [ ] **Step 1: Testləri yaz** (nümunələr `docs/bank-notification-samples.md`-dən, balans dəyərləri real rəqəmlə):
  - `birbank_ownTransfer`: title `Köçürmə`, text `"Kart: 411111******5503\nMəbləğ: 1.0 AZN\nKöçürməni alan Leobank・5504\nBalans: 150.0 AZN"`, ownCards `{5501,5502,5503,5504}` → `OWN_TRANSFER`, 100, `AZN`, sourceCard `5503`, targetCard `5504`, targetBank `Leobank`.
  - `birbank_otherTransfer`: eyni mətn, ownCards `{}` → `OTHER_TRANSFER`.
  - `leobank_incoming`: title `"\u200E🤑 1 ₼"`, text `"\u200EGoogle Pay \nBalans 50.00 ₼"` → `INCOMING`, 100, `AZN`.
  - `amount_ignoresBalanceLine`: text `"Balans: 150.0 AZN\nMəbləğ: 5.0 AZN"` → 500.
  - `cash_withdrawal`: title `Nağdlaşdırma`, text `"Kart: ****5501\nMəbləğ: 50.0 AZN"` → `CASH_WITHDRAWAL`, 5000, sourceCard `5501`.
  - `purchase_default`: title `Alış`, text `"Kart: ****5501\nMəbləğ: 11.51 AZN\nARAZ MARKET"` → `PURCHASE`, 1151.
  - `noAmount_null`: title `Xoş gəldiniz` → `null`.
  - `looksLike_bankYes_chatNo`: `"Məbləğ: 1.0 AZN\nBalans: 5 AZN"` → true. `"Salam necəsən"` → false. `"50 ₼ göndər"` → false (kart maskası və açar söz yoxdur).
  - `clean_removesBidi`: `"\u200E\u2066x\u2069"` → `"x"`.
  - `WalletParserTest` mövcud testləri dəyişmədən keçir.
- [ ] **Step 2:** `--tests "*BankClassifierTest*" --tests "*WalletParserTest*"` → FAIL.
- [ ] **Step 3:** Yaz.
- [ ] **Step 4:** → PASS. Bütün testlər → PASS.
- [ ] **Step 5:** Commit `feat(domain): bank notification classifier`.

### Task 3: Mənbə qərarı, "Yeni bank tapıldı" sualı, dinləyici

**Consumes:** Task 1 (`SourceApp`, `SourceAppDao`, `SourceState`), Task 2 (`BankClassifier.looksLikeBankMessage`).

**Files:**
- Create `capture/CaptureGate.kt`, `capture/PendingBankQuestions.kt`, `data/repo/SourceRepository.kt`, `notify/NewBankNotifier.kt`, `notify/NewBankReceiver.kt`.
- Delete `capture/CapturedPackages.kt`.
- Modify `capture/WalletListenerService.kt`, `settings/AppSettings.kt`, `settings/SettingsStore.kt`, `notify/Channels.kt`, `AppGraph.kt`, manifest (receiver).
- Test new `capture/CaptureGateTest.kt`, `capture/WalletListenerServiceTest.kt`, `settings/SettingsStoreTest.kt`.

**Interfaces — Produces:**
- `AppSettings.autoDetectBanks: Boolean = true`, `AppSettings.manualBankPick: Boolean = true` (DataStore açarları `auto_detect_banks`, `manual_bank_pick`).
- `enum class Gate { CAPTURE, ASK, DROP }`.
- `object CaptureGate`:
  - `fun decide(pkg: String, selfPkg: String, isOngoing: Boolean, state: String?, autoDetect: Boolean, looksLikeBank: () -> Boolean): Gate`.
  - Qayda, ardıcıllıqla:
    1. `pkg == selfPkg` və ya `pkg == "android"` və ya `pkg.startsWith("com.android.")` → DROP.
    2. GMS və ongoing → DROP.
    3. ALLOWED → CAPTURE.
    4. DENIED → DROP.
    5. Vəziyyət yoxdur, `autoDetect` açıqdır və `looksLikeBank()` true → ASK.
    6. Qalan hər şey → DROP.
- `class SourceRepository(db, now)`:
  - `observeApps()`
  - `suspend state(pkg): String?`
  - `suspend setState(pkg, state, label)`
  - `suspend ownCards(): Set<String>`
  - `suspend addOwnCard(last4, bankLabel, auto)`
  - `suspend removeOwnCard(last4)`
  - `AppGraph.sources` kimi açılır.
- `object PendingBankQuestions`, yalnız yaddaşda:
  - `fun hold(pkg, raw: RawNotification): Boolean`: paket üçün ilk dəfədirsə `true` qaytarır, yəni sual göstərilməlidir. Hər paket üçün ən çox 10 bildiriş saxlanır.
  - `fun take(pkg): List<RawNotification>`
  - `fun drop(pkg)`
- `NewBankNotifier.ask(context, pkg, label)`:
  - Kanal `Channels.NEW_BANK = "new_bank"`, IMPORTANCE_DEFAULT.
  - Mətn `bank_new_found`, düymələr `bank_yes` / `bank_no`, `NewBankReceiver`-ə yönəlir (extra `pkg`, `allow: Boolean`).
- `NewBankReceiver`:
  - "Bəli": `setState(ALLOWED)`. `take(pkg)` ilə saxlanan bildirişlər xam qeyd kimi yazılır və `graph.expenses.addFromWallet` ilə emal olunur (Task 4-də `AutoIngest` olur).
  - "Yox": `setState(DENIED)` və `drop(pkg)`.
  - Hər iki halda bildiriş bağlanır.
- `WalletListenerService.capture`:
  - Gate, ardıcıllıqla:
    1. Mətn çıxarılır (`NotificationExtractor`).
    2. Paketin vəziyyəti oxunur. Bu, IO scope-da, `sources.state` ilə edilir.
    3. `CaptureGate.decide` çağırılır.
  - CAPTURE: indiki yol (insert + ingest).
  - ASK: `PendingBankQuestions.hold`. `true` olarsa, tətbiq adı ilə `NewBankNotifier.ask`. **Bazaya heç nə yazılmır.**
  - DROP: heç nə yazılmır.

- [ ] **Step 1: Testləri yaz.**
  - `gate_allowedCaptures`, `gate_gmsOngoingDropped`, `gate_selfAndSystemDropped`.
  - `gate_deniedNeverAsks`: DENIED, looksLikeBank=true → DROP.
  - `gate_unknownBankAsks`.
  - `gate_unknownChatDrops`: looksLikeBank=false → DROP.
  - `gate_autoDetectOffDrops`.
  - `pending_secondNotificationDoesNotAskAgain`: eyni paketə iki `hold` → `true`, sonra `false`. `take` 2 element qaytarır.
  - `listener_askWritesNothing` (Robolectric, `WalletListenerServiceTest` üslubunda): naməlum paket `com.whatsapp`, mətn `"Kart ****1234 Məbləğ: 50 ₼"` → `raw_notification` boş qalır, `new_bank` kanalında 1 bildiriş görünür.
  - `listener_allowedBankStored`: `com.ftfarm.leo` → 1 xam sətir.
  - `settings_bankTogglesDefaultTrueAndPersist`.
- [ ] **Step 2:** `--tests "*CaptureGateTest*" --tests "*WalletListenerServiceTest*" --tests "*SettingsStoreTest*"` → FAIL.
- [ ] **Step 3:** Yaz. `CapturedPackages` istifadələrini (`WalletIngest.isWallet`) `const val WALLET_PKG` ilə əvəz et; o, `CaptureGate`-ə köçür.
- [ ] **Step 4:** → PASS. Bütün testlər → PASS.
- [ ] **Step 5:** Commit `feat(capture): read bank apps, ask once for new banks`.

### Task 4: Bank yazma qaydaları (növ, cüt, dublikat, review)

**Consumes:** Task 1, Task 2 (`BankClassifier`, `Classified`, `BankKind`), `SourceRepository` adı (Task 3; paralel işdə `db.ownCardDao()` və `db.sourceAppDao()` birbaşa işlənə bilər).

**Files:**
- Create `data/repo/AutoIngest.kt`, `data/repo/BankIngest.kt`.
- Modify `data/repo/WalletIngest.kt`, `data/repo/ExpenseRepository.kt` (yalnız `addFromWallet` → `AutoIngest`-ə ötürmə), `data/repo/ReviewRepository.kt`.
- Test new `data/repo/BankIngestTest.kt`, `data/repo/ReviewRepositoryTest.kt` (mövcud qovluqda).

**Interfaces — Produces:**
- `AutoIngest.ingest(rawId: Long, raw: RawNotification): WalletOutcome`:
  - Wallet/GMS paketi → `WalletIngest`.
  - Qalan hər şey → `BankIngest`.
  - `ExpenseRepository.addFromWallet` buna ötürür. Ad dəyişmir, çağıranlar toxunulmur.
- `WalletOutcome`-a yeni hal: `data class Excluded(val expenseId: Long, val kind: String) : WalletOutcome`. `WalletNotifier` bunu səssiz keçir.
- `BankIngest.ingest(rawId, raw)`. Tətbiq adı `source_app.label`-dən, yoxdursa paket adından götürülür.
  1. `BankClassifier.classify(raw, ownCards)` `null` qaytarırsa → `NotPayment`.
  2. `sourceCard` varsa `own_card`-a `insertIgnore(auto = true, bankLabel = label)`.
  3. Növə görə:
     - **INCOMING** → `kind = INCOMING` sətri.
       - Sonra ±5 dəq ərzində başqa paketdən eyni məbləğ və valyutada `EXPENSE` və ya `OTHER_TRANSFER` (`source = BANK`, `myShareMinor IS NULL`) axtarılır.
       - Tapılarsa, o sətir `OWN_TRANSFER` olur, `toAccount` boşdursa bu bankın adı yazılır, açıq review-u həll olunur.
       - Nəticə `Excluded`.
     - **OWN_TRANSFER / CASH_WITHDRAWAL** → həmin `kind`, `fromAccount = account(label, sourceCard)`, `toAccount = account(targetBank, targetCard)` (nağdda `null`). Nəticə `Excluded`.
     - **OTHER_TRANSFER və PURCHASE**, əvvəlcə cüt yoxlaması:
       - ±5 dəq ərzində başqa paketdən eyni məbləğdə `INCOMING` varsa → `OWN_TRANSFER`, `toAccount` = həmin bankın adı. Nəticə `Excluded`.
       - Yoxdursa:
         - **OTHER_TRANSFER** → `kind = OTHER_TRANSFER` və review `OTHER_TRANSFER`. Nəticə `NeedsReview`.
         - **PURCHASE**, ardıcıllıqla:
           - ±2 dəq ərzində başqa paketdən (`autoBetween` + paket) eyni məbləğ və valyuta varsa → yeni sətir yazılmır. Mövcud xərcin mağazası boşdursa, bunun mağazası yazılır. Nəticə `Recorded` (mövcud id).
           - Yoxdursa → `kind = EXPENSE`, `source = BANK`, kateqoriya qaydası (`categoryFor`) ilə xərc yazılır və review `UNCONFIRMED_BANK` açılır. Nəticə `NeedsReview`.
- `WalletIngest` ilə fərqli paket dublikatı:
  - Wallet ödənişi ±2 dəq ərzində fərqli paketdən gələn eyni məbləğə rast gəlirsə, yeni sətir yazılmır.
  - Mövcud xərcin `merchant`-ı Wallet-in mağazası ilə əvəzlənir. Xərc `KATEQORIYASIZ`-dırsa, yeni mağazanın kateqoriya qaydası tətbiq olunur.
- `ReviewRepository` yeni metodlar:
  - `suspend confirm(reviewId)`: xərc qalır, review həll olunur.
  - `suspend markNotExpense(reviewId)`: `kind = NOT_EXPENSE`.
  - `suspend transferAsExpense(reviewId)`: `kind = EXPENSE`.
  - `suspend transferAsDebt(reviewId, person: String)`: `Debt(person, amount, LENT, occurredAt, note = toAccount)` yazılır, `kind = NOT_EXPENSE`.

- [ ] **Step 1: Testləri yaz** (Robolectric in-memory DB, `ExpenseRepository` testləri üslubunda):
  - `ownTransfer_notCounted`: Birbank nümunəsi → `Excluded`, total 0, sətrin `fromAccount = "Birbank ••5503"`, `toAccount = "Leobank ••5504"`.
  - `pair_incomingFirst`: Leobank `🤑 1 ₼` (t), sonra Birbank köçürməsi (t+11 s) hədəf kartı bilinmədən (ownCards boş) → hər ikisi xərcdən kənar, total 0, açıq review yoxdur.
  - `pair_outgoingFirst`: Birbank `Alış 1.0 AZN` (t), sonra Leobank `🤑 1 ₼` (t+30 s) → birinci `OWN_TRANSFER`-ə çevrilir, review həll olunur, total 0.
  - `pair_outsideWindow`: fərq 6 dəq → alış xərc kimi qalır.
  - `purchase_unconfirmed_countedAndFlagged`: Birbank `Alış 11.51 AZN` → total 1151, açıq `UNCONFIRMED_BANK` review.
  - `crossPackage_dedup_walletEnriches`: Birbank alış 1151 (mağaza yox), sonra 60 s sonra Wallet `Araz Supermarket 11,51 ₼` → 1 xərc, mağaza `Araz Supermarket`.
  - `otherTransfer_pendingNotCounted`: total 0, review `OTHER_TRANSFER`. `transferAsDebt(id, "Əli")` → borc LENT 100, kind `NOT_EXPENSE`.
  - `cash_notCounted`.
  - `sourceCard_learned`: yeni kart `1111` görünür → `own_card`-da `auto = true`.
  - `markNotExpense_removesFromTotal`.
- [ ] **Step 2:** `--tests "*BankIngestTest*" --tests "*ReviewRepositoryTest*"` → FAIL.
- [ ] **Step 3:** Yaz.
- [ ] **Step 4:** → PASS. Bütün testlər → PASS.
- [ ] **Step 5:** Commit `feat(ingest): bank expenses, own transfers, pairing and cross-source dedup`.

### Task 5: Dinləyici özü bərpa olunur

**Files:**
- Modify `capture/ListenerStatus.kt`, `capture/WalletListenerService.kt` (yalnız prefs adlarını `ListenerStatus`-a köçür), `notify/BootReceiver.kt`, `work/Scheduler.kt`, manifest.
- Create `notify/PackageReplacedReceiver.kt`, `work/ListenerWatchdogWorker.kt`.
- Test `capture/ListenerStatusTest.kt`, new `work/ListenerWatchdogWorkerTest.kt`.

**Interfaces — Produces:**
- `ListenerStatus.isConnected(context): Boolean`. `listener_state` prefs-də `last_connected` mövcuddursa və `last_disconnected`-dən böyükdürsə `true`.
- `ListenerStatus.healIfNeeded(context): Boolean`. İcazə var, amma qoşulmayıbsa `requestRebind` çağırır və `true` qaytarır.
- `ListenerWatchdogWorker`: periodik, 15 dəq, unikal ad `listener_watchdog`, KEEP. `doWork` → `healIfNeeded`. `Scheduler.scheduleAll` bunu da qurur.
- `PackageReplacedReceiver` (`MY_PACKAGE_REPLACED`, exported=false) və `BootReceiver`: `requestRebind` və `Scheduler.scheduleAll`.

- [ ] **Step 1: Testlər:**
  - `connected_whenConnectAfterDisconnect`
  - `disconnected_whenDisconnectAfterConnect`
  - `neverConnected_false`
  - `watchdog_rebindsWhenEnabledAndDisconnected`: shadow ilə rebind çağırışı sayılır.
  - `watchdog_noopWhenConnected`
- [ ] **Step 2:** `--tests "*ListenerStatusTest*" --tests "*ListenerWatchdogWorkerTest*"` → FAIL.
- [ ] **Step 3:** Yaz.
- [ ] **Step 4:** → PASS. Bütün testlər → PASS.
- [ ] **Step 5:** Commit `fix(capture): rebind listener after update, boot and every 15 minutes`.

### Task 6: Ehtiyat nüsxə formatı 2

**Consumes:** Task 1.

**Files:** Modify `data/backup/BackupFormat.kt`, `data/backup/BackupDao.kt`, `data/backup/BackupRepository.kt`. Test `data/backup/*`.

**Produces:**
- `BackupFormat.FORMAT = 2`.
- `ExpenseDto` yeni sahələri defolt dəyərlərlə: `kind = "EXPENSE"`, `fromAccount = null`, `toAccount = null`, `myShareMinor = null`.
- `BackupFile` yeni sahələri: `sourceApps: List<SourceAppDto> = emptyList()`, `ownCards: List<OwnCardDto> = emptyList()`, `bankSettings: BankSettingsDto? = null` (`autoDetect`, `manualPick`).
- Format 1 faylı oxunur.
- Bərpa zamanı `sourceApps`/`ownCards` boşdursa seed dəyərləri qalır. `bankSettings` varsa DataStore-a yazılır.

- [ ] **Step 1: Testlər:**
  - `roundTrip_v2_keepsKindsShareSourcesCards`.
  - `restore_format1_defaults`: köhnə JSON (fixture, `kind` yoxdur) → bütün xərclər `EXPENSE`, `myShareMinor == null`, 5 ALLOWED mənbə və 4 kart yerində.
- [ ] **Step 2:** FAIL → **Step 3:** yaz → **Step 4:** PASS + bütün testlər.
- [ ] **Step 5:** Commit `feat(backup): format 2 with kinds, split share, banks and cards`.

### Task 7: "Bank tətbiqləri" ekranı

**Consumes:** Task 3 (`SourceRepository`, `AppSettings.autoDetectBanks/manualBankPick`), Stitch `docs/stitch/plan3/`.

**Files:**
- Create `ui/banks/BanksScreen.kt`, `ui/banks/BanksViewModel.kt`, `ui/banks/BanksNav.kt`, `ui/banks/InstalledApps.kt`.
- Modify `ui/settings/SettingsScreen.kt` (yeni `NavRow` → `settings_banks`), `ui/nav/Routes.kt`, `ui/nav/AppNavHost.kt`, manifest `<queries>`, `strings.xml`.
- Test new `ui/banks/BanksViewModelTest.kt`.

**Produces:**
- `Routes.BANKS = "settings/banks"`.
- `InstalledApps.launchable(pm): List<AppEntry(packageName, label)>`: MAIN/LAUNCHER, ada görə sıralı, öz paketimiz xaric.
- `BanksUiState`:
  - `autoDetect`, `manualPick: Boolean`
  - `reading: List<AppRow(pkg, label, allowed)>`: vəziyyəti olan paketlər.
  - `others: List<AppRow>`: yalnız `manualPick` açıqdırsa, vəziyyəti olmayan quraşdırılmış tətbiqlər.
  - `cards: List<OwnCard>`
- Hərəkətlər:
  - `toggleApp(pkg, label, allowed)`: ALLOWED/DENIED.
  - `setAutoDetect(Boolean)`, `setManualPick(Boolean)`.
  - `addCard(last4: String)`: tam 4 rəqəm olmalıdır, yoxsa xəta mətni göstərilir.
  - `removeCard(last4)`.

- [ ] **Step 1: VM testləri:**
  - `manualPickOff_hidesOthers`
  - `toggleOff_movesToDenied_staysInReading`
  - `addCard_rejectsNonFourDigits`
  - `addCard_valid`
- [ ] **Step 2:** FAIL → **Step 3:** ekranı Stitch-ə uyğun yaz → **Step 4:** PASS + bütün testlər + `./gradlew assembleDebug`.
- [ ] **Step 5:** Commit `feat(ui): bank apps settings screen`.

### Task 8: Ana ekran, Yoxlanmalı və siyahı görünüşləri

**Consumes:** Task 1 (`observeExcluded`, `ExpenseKind`), Task 4 (`ReviewRepository` yeni metodları, review səbəbləri), Task 5 (`ListenerStatus.isConnected`), Task 9 (`myShareMinor` yazan `split`, bölmə pəncərəsinin route-u).

**Files:**
- Modify `ui/home/HomeScreen.kt`, `ui/home/HomeViewModel.kt`, `ui/home/HomeSources.kt`, `ui/review/ReviewScreen.kt`, `ui/review/ReviewViewModel.kt`, `ui/category/CategoryScreen.kt`, `data/repo/ExpenseRepository.kt` (`observeExcluded`, `setKind`), `strings.xml`.
- Test `ui/home/*`, new `ui/review/ReviewViewModelTest.kt`.

**Produces:**
- `ExpenseRepository.observeExcluded(range): Flow<List<ExcludedRow>>`.
  - `data class ExcludedRow(val expenseId: Long, val type: ExcludedType, val amountMinor: Long, val title: String, val occurredAt: Long)`.
  - `enum ExcludedType { TRANSFER, CASH, NOT_EXPENSE, SPLIT_OTHERS }`.
  - Bölünmüş xərc üçün `amountMinor = amountMinor - myShareMinor`.
  - `title`: köçürmədə `"$fromAccount → $toAccount"`, qalanlarında mağaza, yoxdursa hesab adı.
- `ExpenseRepository.setKind(expenseId, kind)`.
- `HomeUiState.excluded: List<ExcludedRow>`, `HomeUiState.listenerDisconnected: Boolean`.
- Ana ekran:
  - Kateqoriya siyahısından sonra `excluded_title` bloku, yalnız siyahı boş deyilsə.
  - Sətirlər, sonunda `excluded_note`.
  - Sətrə toxunanda detal açılır, içində `excluded_is_expense` düyməsi var.
  - `SPLIT_OTHERS` sətrinin detalı bölmə pəncərəsini açır (Task 9 route).
- Yoxlanmalı:
  - `UNCONFIRMED_BANK` kartında "Düzdür" (`confirm`) və `review_not_expense` düymələri.
  - `OTHER_TRANSFER` kartında üç düymə. "Borc" ad soruşan dialoq açır.
- Kateqoriya siyahısında bölünmüş xərc `split_amount_of_total` formatında göstərilir.
- Dinləyici sətri: `listenerDisconnected` olanda indiki xəbərdarlıq üslubunda "Avtomatik qeyd dayanıb" göstərilir.

- [ ] **Step 1: Testlər:**
  - `home_excludedListedAndNotInSpent`: OWN_TRANSFER 100 + EXPENSE 500 → spent 500, `excluded` 1 sətir.
  - `home_splitShowsOthersShare`: 3600/1200 → excluded `SPLIT_OTHERS` 2400.
  - `review_otherTransfer_debt`
  - `review_unconfirmed_notExpense`
  - `excluded_isExpense_movesBack`
- [ ] **Step 2:** FAIL → **Step 3:** Stitch-ə uyğun yaz → **Step 4:** PASS + bütün testlər + `assembleDebug`.
- [ ] **Step 5:** Commit `feat(ui): not-counted block, bank review actions, split amounts`.

### Task 9: Ödənişi böl

**Consumes:** Task 1 (`myShareMinor`), mövcud `DebtDao`.

**Files:**
- Modify `data/repo/ExpenseRepository.kt` (`split`, `unsplit`), `ui/category/EditExpenseSheet.kt`, `notify/WalletNotifier.kt`, `MainActivity.kt`, `strings.xml`.
- Create `ui/split/SplitSheet.kt`.
- Test new `data/repo/ExpenseRepositorySplitTest.kt`.

**Produces:**
- `ExpenseRepository.split(expenseId: Long, myShareMinor: Long, person: String?): Boolean`.
  - `myShareMinor !in 1..amountMinor` → `false`.
  - `myShareMinor == amountMinor` → `myShareMinor = null`, yəni bölmə ləğv olunur.
  - `person` boş deyilsə: `Debt(person.trim(), amountMinor - myShareMinor, LENT, occurredAt, note = merchant)`.
- `ExpenseRepository.unsplit(expenseId)`.
- `SplitSheet(totalMinor, initialShare, showPerson: Boolean, onSave(share, person), onCancelSplit?)`:
  - Yalnız "Sənin payın neçədir?" sahəsi var: mövcud `AmountKeypad` / `AmountExpression` ilə.
  - "Neçəyə bölünsün" sualı və ½ ⅓ ¼ düymələri **yoxdur**. [Saleh]
  - Ad sahəsi yalnız xərc hələ bölünməyibsə görünür.
- `EditExpenseSheet`-də `split_title` düyməsi.
- `WalletNotifier`:
  - `Recorded` bildirişinə `split_action` düyməsi əlavə olunur. 3 düymə varsa, sonuncu kateqoriya düyməsinin yerini tutur.
  - Düymə `MainActivity`-ni `EXTRA_SPLIT_EXPENSE_ID` (`"split_expense_id"`) ilə açır. `MainActivity` bu extra ilə `SplitSheet`-i göstərir.

- [ ] **Step 1: Testlər:**
  - `split_twentyEight`: 2000 xərcdə split(id, 800) → `myShareMinor == 800`, total 800, excluded-də başqalarının payı 1200.
  - `split_overTotalRejected`: split(id, 2001) → `false`.
  - `split_fullShareClears`: split(id, 3600) → `myShareMinor == null`.
  - `split_zeroRejected`: split(id, 0) → `false`, dəyişiklik yoxdur.
  - `split_withPerson_createsLentDebt`: 3600/1200 + "Əli" → LENT 2400.
  - `split_withoutPerson_noDebt`.
  - `unsplit_restoresFullAmount`.
- [ ] **Step 2:** FAIL → **Step 3:** yaz → **Step 4:** PASS + bütün testlər + `assembleDebug`.
- [ ] **Step 5:** Commit `feat: split a payment, only my share counts`.

### Task 10: Versiya, tam yoxlama, telefonda sınaq, yekun review

- [ ] **Step 1:** `versionCode 4`, `versionName "0.3.0"`. `./gradlew testDebugUnitTest assembleDebug` → hamısı PASS, APK yaranır.
- [ ] **Step 2:** Emulatorda (AVD `Samsung_S25_Ultra`) yoxla:
  - Ayarlar → Bank tətbiqləri açılır.
  - `adb shell cmd notification post`-a bənzər test bildirişi və ya demo backup ilə: Xərcə daxil deyil bloku, bölmə pəncərəsi.
- [ ] **Step 3:** Telefona (R5GL24SAXNK) `adb install -r`. Sonra `listener_state.xml`-də 1 dəqiqə ərzində yeni `last_connected` görünməlidir (rebind).
- [ ] **Step 4:** Yekun bütöv-branch review (Opus).
- [ ] **Step 5:** Saleh ilə real sınaq:
  - Alış: Birbank və Leobank-dan bir alış.
  - Öz köçürmə: xərcə düşmür, blokda görünür.
  - Bölmə.
  - Alış formatları gələndə nümunələr `docs/bank-notification-samples.md`-yə yazılır.
- [ ] **Step 6:** `main`-ə merge, APK `Xerc-izleyici-0.3.0.apk`.
