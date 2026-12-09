# Plan 4: "Fonda işləmə" setup step for every Android brand + listener warning

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** On phones that kill background apps (Xiaomi/POCO HyperOS first of all, but every brand), the user is guided to the exact system screen that keeps the app alive, and is warned when automatic recording has stopped.

**Why (Saleh, 2026-12-09):** A friend's POCO phone turns the app's notifications/listener off by itself. Saleh: "do it for POCO and all other Androids".

**Design (approved by Saleh 2026-12-09):**
1. New setup step 4 "Fonda işləmə", shown on all phones. The app detects the brand, shows short brand-specific instructions and one button that opens the right system screen (first resolvable candidate; fallback: the app's info page, so the button always does something).
2. The 15-minute watchdog posts a warning notification when automatic recording has stopped: notification access off → immediately; listener unbound after a rebind attempt → on the next run if still unbound. Tapping opens the fixing setup step. One notification per state change, cancelled when healthy. Limitation (accepted): if the OS never lets the app run, no warning can fire — that is why step 1 matters.
3. Existing users (onboarding already done) get step 4 marked as skipped once, so the existing home "setup incomplete" banner points them to it.

**Architecture:** pure `BackgroundGuide` (brand → guide + candidate intents) unit-tested; `SetupPermissions`/`SetupScreen` gain step 4; `ListenerWatchdogWorker` gains `ListenerWarning`.
**Tech:** Kotlin, Compose M3, WorkManager, Robolectric. Repo `C:\Users\USER\AndroidStudioProjects\XercIzleyici`, branch `plan-4-background` from `main` (3ff90d9).

## Global Constraints
- UI text Azerbaijani only, in strings.xml; existing setup visual style (OnboardingTokens, KitText, XercColors, black background). No emoji.
- No new permissions except none needed (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS already present). No `QUERY_ALL_PACKAGES`; resolving explicit component intents uses `PackageManager.resolveActivity` — add the needed `<queries>` `<package>` entries for the brand packages listed below so resolution works on Android 11+.
- Starting a candidate intent must never crash: try in order, catch `ActivityNotFoundException`/`SecurityException`, fall back to the app details page.
- Every new logic unit-tested. Version: `versionCode 5`, `versionName "0.3.1"`.
- Commit messages English, ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

### Brand detection (`Build.MANUFACTURER` / `Build.BRAND`, case-insensitive, either matches)
| Group | Matches |
|---|---|
| XIAOMI | xiaomi, redmi, poco |
| SAMSUNG | samsung |
| HUAWEI | huawei, honor |
| OPPO | oppo, realme, oneplus |
| VIVO | vivo, iqoo |
| OTHER | anything else |

### Candidate screens (in order; then app details `ACTION_APPLICATION_DETAILS_SETTINGS package:<pkg>`)
- XIAOMI: `com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity`; `com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsConfigActivity` (action `miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY`, extras `package_name`=pkg, `package_label`=app label).
- SAMSUNG: app details page (battery is under it) — then `com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity`.
- HUAWEI: `com.huawei.systemmanager/com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity`; `com.huawei.systemmanager/com.huawei.systemmanager.optimize.process.ProtectActivity`; `com.hihonor.systemmanager/com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity`.
- OPPO: `com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity`; `com.coloros.safecenter/com.coloros.safecenter.startupapp.StartupAppListActivity`; `com.oppo.safe/com.oppo.safe.permission.startup.StartupAppListActivity`; `com.oneplus.security/com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity`.
- VIVO: `com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity`; `com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgStartUpManager`.
- OTHER: app details only.

### Exact strings
| Key | Text |
|---|---|
| `setup4_title` | Fonda işləmə |
| `setup4_body` | Bəzi telefonlar batareyaya qənaət üçün tətbiqi fonda bağlayır. Belə olanda ödənişlər yazılmır. Aşağıdakı ayarı aç. |
| `setup4_open` | Ayarı aç |
| `setup4_done` | Hazırdır |
| `setup4_xiaomi` | Avtomatik başlatma: aç\nBatareya qənaəti: Məhdudiyyət yoxdur\nSon tətbiqlərdə Xərc izləyici kartını kilidlə |
| `setup4_samsung` | Batareya: Məhdudiyyətsiz\nAyarlar → Batareya → Fon istifadəsi limitləri: Xərc izləyici "Heç vaxt yatmayan tətbiqlər"də olsun |
| `setup4_huawei` | Tətbiq başlatma: Əllə idarə et\nAvtomatik başlatma, ikinci dərəcəli başlatma və fonda işləmə: aç |
| `setup4_oppo` | Avtomatik başlatma: aç\nBatareya: fonda işləməyə icazə ver\nSon tətbiqlərdə Xərc izləyici kartını kilidlə |
| `setup4_vivo` | Fonda işləmə və avtomatik başlatma: aç\nBatareya: yüksək fon enerji istifadəsinə icazə ver |
| `setup4_other` | Batareya: Məhdudiyyətsiz\nSon tətbiqlərdə Xərc izləyici kartını kilidlə |
| `channel_listener` | Avtomatik qeyd |
| `warn_listener_title` | Avtomatik qeyd dayanıb |
| `warn_listener_access_off` | Bildiriş girişi söndürülüb. Düzəltmək üçün toxun. |
| `warn_listener_stuck` | Telefon tətbiqi fonda bağlayır. Düzəltmək üçün toxun. |

## Review Focus
1. A candidate component that exists but refuses to start (SecurityException, MIUI) must fall back, never crash. → `startFirst_fallsBackOnSecurityException`.
2. POCO reports manufacturer "Xiaomi", brand "POCO"; Honor reports "HONOR"; OnePlus may report "OnePlus" with OPPO packages. → `detect_*` tests.
3. Warning spam: a dead listener must not post a new notification every 15 minutes. → `warning_postedOncePerState`.
4. Existing users must see step 4 once, not on every start. → `existingUser_step4MarkedSkippedOnce`.
5. Step 4 must not mark the onboarding as incomplete for new users who pressed "Hazırdır". → `step4_done_completesOnboarding`.

---

### Task 1: BackgroundGuide (pure) + setup step 4 + existing-user migration

**Files:** Create `ui/setup/BackgroundGuide.kt`. Modify `ui/setup/SetupPermissions.kt`, `ui/setup/SetupScreen.kt`, `ui/setup/SetupProgress.kt` (`LAST_STEP = 4`), `ui/setup/SetupViewModel.kt` if needed, `settings/AppSettings.kt` + `settings/SettingsStore.kt` (`backgroundStepSeen: Boolean = false`, key `background_step_seen`), `res/values/strings.xml`, `AndroidManifest.xml` (`<queries>` packages). Tests: new `ui/setup/BackgroundGuideTest.kt`, `settings/SettingsStoreTest.kt`, `ui/setup/*`.

**Interfaces — Produces:**
- `enum class BrandGroup { XIAOMI, SAMSUNG, HUAWEI, OPPO, VIVO, OTHER }`
- `data class ScreenCandidate(val pkg: String, val cls: String, val action: String? = null, val extras: Map<String, String> = emptyMap())`
- `object BackgroundGuide`:
  - `fun detect(manufacturer: String?, brand: String?): BrandGroup`
  - `fun candidates(group: BrandGroup): List<ScreenCandidate>` (table above, in order)
  - `fun stepsText(group: BrandGroup): Int` (string res)
  - `fun intents(context: Context, group: BrandGroup): List<Intent>` (candidates as explicit intents with FLAG_ACTIVITY_NEW_TASK; extras filled with package/label; always ending with the app-details intent)
  - `fun startFirst(context: Context, intents: List<Intent>, start: (Intent) -> Unit = context::startActivity): Boolean` — skips intents that do not resolve, catches ActivityNotFoundException/SecurityException and tries the next; returns false only if none started.
- Step 4 behaviour: button `setup4_open` opens `startFirst(intents(detect(Build.MANUFACTURER, Build.BRAND)))`; after returning, the primary button becomes `setup4_done` → `complete(4, granted = true)`; "Sonra" → skipped. `SetupPermissions.isGranted(context, 4)` = `settings.backgroundStepSeen` (or equivalent) so a visited step counts as done.
- Migration: on app start (where the app already reads settings at launch), if `onboardingDone && !backgroundStepSeen` → add 4 to `setupStepsSkipped` and set `backgroundStepSeen = true` (so it runs once). New users: `backgroundStepSeen = true` when step 4 completes.

- [ ] **Step 1: Tests:** `detect_poco` ("Xiaomi","POCO" → XIAOMI), `detect_redmi`, `detect_samsung`, `detect_honor` ("HONOR","HONOR" → HUAWEI), `detect_oneplus` → OPPO, `detect_realme` → OPPO, `detect_iqoo` → VIVO, `detect_pixel` ("Google","google" → OTHER), `detect_nulls` → OTHER; `candidates_xiaomi_autostartFirst`; `intents_alwaysEndWithAppDetails` (every group); `startFirst_skipsUnresolvable` (Robolectric: only app details resolves → it is started); `startFirst_fallsBackOnSecurityException` (first throws SecurityException → second started); `existingUser_step4MarkedSkippedOnce` (run migration twice → 4 in skipped once, flag set); `step4_done_completesOnboarding` (`complete(4, true)` → Finished, onboardingDone, 4 not skipped).
- [ ] **Step 2:** run → FAIL. **Step 3:** implement. **Step 4:** focused tests → PASS; full `./gradlew testDebugUnitTest assembleDebug` → PASS.
- [ ] **Step 5:** commit `feat(setup): background step with brand-specific settings for every Android`.

### Task 2: Listener warning notification

**Files:** Create `notify/ListenerWarning.kt`. Modify `work/ListenerWatchdogWorker.kt`, `capture/ListenerStatus.kt` (if a helper is needed), `notify/Channels.kt` (`LISTENER = "listener_status"`, IMPORTANCE_DEFAULT, `channel_listener`), `res/values/strings.xml`. Tests: `work/ListenerWatchdogWorkerTest.kt`, new `notify/ListenerWarningTest.kt`.

**Interfaces — Produces:**
- `enum class ListenerHealth { OK, ACCESS_OFF, STUCK }`
- `ListenerWatchdogWorker.run(context)` flow: access off → `ACCESS_OFF`; access on and connected → `OK`; access on, not connected → `healIfNeeded` (rebind) and record a pending flag; if the previous run already recorded pending and it is still not connected → `STUCK`.
- `ListenerWarning.update(context, health)`: posts one notification (fixed id, channel LISTENER, title `warn_listener_title`, text `warn_listener_access_off` or `warn_listener_stuck`, tap opens MainActivity at setup step 1 for ACCESS_OFF / step 4 for STUCK — reuse the existing setup route deep link or add an extra) only when `health` differs from the last posted health (stored in prefs); `OK` cancels it and resets.
- [ ] **Step 1: Tests:** `warning_accessOff_posts`, `warning_postedOncePerState` (two ACCESS_OFF runs → one post), `warning_ok_cancels`, `watchdog_stuckOnlyAfterSecondRun`, `warning_tapOpensRightStep` (intent extra).
- [ ] **Step 2–5:** FAIL → implement → PASS + full suite + assembleDebug → commit `feat: warn when automatic recording has stopped`.

### Task 3 (controller): version 0.3.1, emulator check, phone check, merge.
