# Plan 1 — Layihə skeleti və Wallet bildiriş tutucusu

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Saleh-in telefonuna qurulan minimal tətbiq: Wallet (və Google Play services) bildirişlərini xam halda tutub saxlayır və göstərir ki, real ödəniş bildirişinin paketi və mətn formatı təsdiqlənsin.

**Architecture:** Tək modullu Android tətbiqi (`:app`). `NotificationListenerService` iki paketin bildirişlərini filtrdən keçirib Room-a yazır; Compose ekranı vəziyyəti və tutulan bildirişləri göstərir, mətnləri panoya kopyalayır. Bu, sonrakı planların (parser, büdcə, UI) bünövrəsidir: eyni layihə, eyni verilənlər bazası.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, Room (KSP), Coroutines/Flow, JUnit4 + Robolectric + kotlinx-coroutines-test, Gradle (Kotlin DSL, version catalog).

**Spec:** `C:\Beyin\projects\xerc-izleyici\2026-12-06-xerc-izleyici-design.md` (bölmə 5, 7.2 "İlk mərhələ", 8). Plan Task 1-də repo-ya `docs/` altına kopyalanır.

## Global Constraints
- Kod qovluğu: `C:\Users\USER\AndroidStudioProjects\XercIzleyici`, git repo, branch `main`.
- Paket / applicationId: `app.xercizleyici`. Tətbiq adı: "Xərc izləyici".
- minSdk 26, compileSdk 36, targetSdk 36 (qurulu platforma: `android-36`, build-tools `36.1.0`).
- JDK: Android Studio JBR (`C:\Program Files\Android\Android Studio\jbr`). AGP, Kotlin, Gradle, Compose BOM, Room, KSP, Robolectric versiyaları Task 1-də **cari stabil** buraxılışlardan götürülür və `gradle/libs.versions.toml`-da sabitlənir.
- Manifestdə `android.permission.INTERNET` **olmamalıdır** (spec §4).
- Bütün UI mətnləri Azərbaycan dilində. Fon `#000000`, əsas mətn ağ `#FFFFFF`, ikinci dərəcəli `#9C9C9C`.
- Tutulan paketlər: `com.google.android.apps.walletnfcrel`, `com.google.android.gms` (spec §7.2). Başqa paketin bildirişi heç vaxt yazılmır.
- Pul məbləğləri bu planda hələ yoxdur; sonrakı planlarda `Long` qəpik (spec §8).

## Review Focus
1. Mətn extra-ları boş/null olan bildiriş (yalnız başlıq, və ya heç bir mətn) — çökmədən yazılmalıdır, boş sahələr `null` olur. → Task 3 testi `extract_handlesMissingExtras`.
2. Eyni bildirişin təkrar gəlməsi (eyni `key` + eyni `postTime`) — bir dəfə yazılır; eyni `key` yeni `postTime` ilə (yenilənmə) — ayrıca sətir. → Task 2 testləri `insert_sameKeyAndTime_ignored`, `insert_sameKeyNewTime_kept`.
3. Bildiriş girişi verilməyib — ekran bunu göstərir və düymə ayarları açır. → Task 4 testi `isListenerEnabled_falseWhenNotListed`.
4. Azərbaycan hərfləri və `₼` simvolu (ə, ğ, ı, ş, ç, ö, ü) Room-dan və kopyalama mətnindən dəyişmədən keçir. → Task 2 testi `roundTrip_keepsUnicode`, Task 5 testi `formatForClipboard_keepsUnicode`.
5. Servis tətbiq UI-si bağlı ikən işləyir; yazma əsas thread-də edilmir (StrictMode/ANR riski). → DAO funksiyaları `suspend`; servis `CoroutineScope(SupervisorJob() + Dispatchers.IO)` istifadə edir (Task 3, kod nəzərdən keçirilir).

---

### Task 1: Layihə skeleti

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `.gitignore`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/app/xercizleyici/MainActivity.kt`
- Create: `app/src/main/java/app/xercizleyici/ui/theme/Theme.kt`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/test/java/app/xercizleyici/SmokeTest.kt`
- Create: `docs/design.md` (spec-in surəti), `docs/plans/plan-1.md` (bu planın surəti)

**Interfaces:**
- Produces: `XercTheme(content: @Composable () -> Unit)` — qara fonlu Material 3 qaranlıq tema (`background = Color(0xFF000000)`, `surface = Color(0xFF000000)`, `onBackground = Color.White`, dinamik rəng yox). `MainActivity` (launcher, `ComponentActivity`, `setContent { XercTheme { ... } }`).

- [ ] **Step 1: Versiyaları müəyyən et.** Cari stabil versiyaları rəsmi mənbələrdən götür: AGP (`https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/maven-metadata.xml`), Gradle (`https://services.gradle.org/versions/current`), Kotlin, KSP, Compose BOM, Room, Robolectric (Maven Central / Google Maven). AGP-nin tələb etdiyi Gradle versiyası ilə uyğunluğu yoxla. Nəticəni `libs.versions.toml`-a yaz.
- [ ] **Step 2: Gradle wrapper.** Gradle paylanmasını `services.gradle.org`-dan scratchpad-a endir, aç, layihə qovluğunda `gradle wrapper --gradle-version <ver>` işlət. `JAVA_HOME` = Studio JBR. Gradle JBR versiyasını qəbul etmirsə, Gradle-ın dəstəklədiyi JDK-nı toolchain ilə seç və bunu `gradle.properties`-də qeyd et.
- [ ] **Step 3: Build faylları.** `app` modulu: Compose aktiv, `namespace`/`applicationId` = `app.xercizleyici`, SDK dəyərləri Global Constraints-dən, `testOptions.unitTests.isIncludeAndroidResources = true` (Robolectric üçün), KSP + Room plugin-ləri (Room Task 2-də istifadə olunur), test asılılıqları: junit, robolectric, kotlinx-coroutines-test, androidx.test core.
- [ ] **Step 4: Manifest, tema, MainActivity.** `strings.xml`: `app_name` = "Xərc izləyici". MainActivity hələlik mərkəzdə "Xərc izləyici" mətnini göstərir. `INTERNET` icazəsi yoxdur.
- [ ] **Step 5: Smoke test yaz.**

```kotlin
class SmokeTest {
    @Test fun packageName_isCorrect() =
        assertEquals("app.xercizleyici", BuildConfig.APPLICATION_ID)
}
```
(`buildFeatures.buildConfig = true`.)

- [ ] **Step 6: Yoxla.** Run: `./gradlew testDebugUnitTest assembleDebug` — Expected: `BUILD SUCCESSFUL`, `app/build/outputs/apk/debug/app-debug.apk` mövcuddur.
- [ ] **Step 7: Manifestdə INTERNET olmadığını yoxla.** Run: `grep -c "android.permission.INTERNET" app/build/intermediates/merged_manifests/debug/*/AndroidManifest.xml` (və ya `aapt2 dump permissions app-debug.apk`) — Expected: `0` / siyahıda yoxdur. Kitabxana gətirirsə, manifestdə `tools:node="remove"` ilə sil.
- [ ] **Step 8: git init + commit.** `.gitignore`: `build/`, `.gradle/`, `local.properties`, `*.jks`, `*.keystore`, `.idea/`. Spec və planı `docs/`-a kopyala. Commit: `chore: project skeleton`.

---

### Task 2: Xam bildiriş cədvəli (Room)

**Files:**
- Create: `app/src/main/java/app/xercizleyici/data/RawNotification.kt`
- Create: `app/src/main/java/app/xercizleyici/data/RawNotificationDao.kt`
- Create: `app/src/main/java/app/xercizleyici/data/AppDatabase.kt`
- Test: `app/src/test/java/app/xercizleyici/data/RawNotificationDaoTest.kt`

**Interfaces:**
- Produces:
  - `@Entity(tableName = "raw_notification", indices = [Index(value = ["packageName","notificationKey","postTime"], unique = true)]) data class RawNotification(@PrimaryKey(autoGenerate = true) val id: Long = 0, val packageName: String, val notificationKey: String, val postTime: Long, val channelId: String?, val category: String?, val title: String?, val text: String?, val bigText: String?, val subText: String?, val tickerText: String?, val capturedAt: Long)`
  - `interface RawNotificationDao { @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(n: RawNotification): Long; @Query("SELECT * FROM raw_notification ORDER BY postTime DESC") fun observeAll(): Flow<List<RawNotification>>; @Query("SELECT COUNT(*) FROM raw_notification") suspend fun count(): Int; @Query("SELECT MAX(postTime) FROM raw_notification") fun observeLastPostTime(): Flow<Long?> }`
  - `abstract class AppDatabase : RoomDatabase` (version 1, `exportSchema = true`, schema qovluğu `app/schemas`), `companion fun get(context: Context): AppDatabase` (tək nümunə, ad `xerc.db`, destruktiv miqrasiya **yoxdur**).

- [ ] **Step 1: Testləri yaz** (Robolectric, `Room.inMemoryDatabaseBuilder`, `runTest`):
  - `insert_sameKeyAndTime_ignored`: eyni (paket, key, postTime) iki dəfə → `count() == 1`, ikinci `insert` `-1` qaytarır.
  - `insert_sameKeyNewTime_kept`: eyni key, `postTime` 1000 və 2000 → `count() == 2`.
  - `observeAll_newestFirst`: postTime 1000, 3000, 2000 → sıra `[3000, 2000, 1000]`.
  - `roundTrip_keepsUnicode`: `text = "Bravo-da 23,40 ₼ ödədiniz. Şəkər, çörək, ğıöü"` yazılıb oxunanda eynidir.
- [ ] **Step 2: Testi işlət, uğursuz olduğunu gör.** Run: `./gradlew testDebugUnitTest --tests "*RawNotificationDaoTest*"` — Expected: kompilyasiya xətası / FAIL.
- [ ] **Step 3: Entity, DAO, AppDatabase-i yaz** (Interfaces-dəki imzalarla).
- [ ] **Step 4: Testləri işlət.** Expected: 4 test PASS; `app/schemas/.../1.json` yaranıb.
- [ ] **Step 5: Commit** (`app/schemas` daxil): `feat: raw notification storage`.

---

### Task 3: Bildiriş dinləyicisi

**Files:**
- Create: `app/src/main/java/app/xercizleyici/capture/CapturedPackages.kt`
- Create: `app/src/main/java/app/xercizleyici/capture/NotificationExtractor.kt`
- Create: `app/src/main/java/app/xercizleyici/capture/WalletListenerService.kt`
- Modify: `app/src/main/AndroidManifest.xml` (servis)
- Test: `app/src/test/java/app/xercizleyici/capture/NotificationExtractorTest.kt`

**Interfaces:**
- Consumes: `RawNotification`, `AppDatabase.get(context).rawNotificationDao()` (Task 2).
- Produces:
  - `object CapturedPackages { const val WALLET = "com.google.android.apps.walletnfcrel"; const val GMS = "com.google.android.gms"; fun shouldCapture(packageName: String): Boolean }` — yalnız bu iki paket üçün `true`.
  - `object NotificationExtractor { fun extract(packageName: String, key: String, postTime: Long, channelId: String?, category: String?, extras: Bundle, tickerText: CharSequence?, now: Long): RawNotification }` — `Notification.EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_SUB_TEXT`-i `CharSequence?.toString()` ilə oxuyur; boş sətri `null` edir.
  - `class WalletListenerService : NotificationListenerService` — `onNotificationPosted(sbn)`: `shouldCapture(sbn.packageName)` deyilsə dərhal qayıdır; əks halda `extract(...)` və `dao.insert` `Dispatchers.IO`-da. Scope `onDestroy`-da ləğv olunur. Heç vaxt istisna atmır (try/catch + `Log.w`).
  - Manifest: `<service android:name=".capture.WalletListenerService" android:exported="true" android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"><intent-filter><action android:name="android.service.notification.NotificationListenerService"/></intent-filter></service>`.

- [ ] **Step 1: Testləri yaz** (Robolectric, real `Bundle`):
  - `shouldCapture_onlyWalletAndGms`: WALLET → true, GMS → true, `"com.whatsapp"` → false, `"az.kapitalbank.birbank"` → false.
  - `extract_readsAllTextFields`: title "Google Wallet", text "Bravo", bigText "23,40 ₼ · Bravo", subText "Visa ••1234", ticker "t" → hamısı sahələrə düşür; `packageName`, `notificationKey`, `postTime`, `channelId`, `capturedAt = now`.
  - `extract_handlesMissingExtras`: boş `Bundle`, ticker `null` → çökmür, bütün mətn sahələri `null`.
  - `extract_blankBecomesNull`: text `"  "` → `null`.
- [ ] **Step 2: İşlət, FAIL gör.** Run: `./gradlew testDebugUnitTest --tests "*NotificationExtractorTest*"`.
- [ ] **Step 3: `CapturedPackages`, `NotificationExtractor`, `WalletListenerService`, manifest-i yaz.**
- [ ] **Step 4: İşlət, PASS gör.** Sonra bütün testlər: `./gradlew testDebugUnitTest` — Expected: hamısı PASS.
- [ ] **Step 5: Commit:** `feat: wallet notification listener`.

---

### Task 4: Dinləyici vəziyyətinin yoxlanması

**Files:**
- Create: `app/src/main/java/app/xercizleyici/capture/ListenerStatus.kt`
- Test: `app/src/test/java/app/xercizleyici/capture/ListenerStatusTest.kt`

**Interfaces:**
- Produces:
  - `object ListenerStatus { fun isListenerEnabled(context: Context): Boolean; fun settingsIntent(): Intent; fun requestRebind(context: Context) }`
  - `isListenerEnabled`: `NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)`.
  - `settingsIntent()`: `Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)`.
  - `requestRebind`: `NotificationListenerService.requestRebind(ComponentName(context, WalletListenerService::class.java))` (API 24+), istisnanı udur.

- [ ] **Step 1: Testləri yaz** (Robolectric): `isListenerEnabled_falseWhenNotListed` (default vəziyyət → false); `isListenerEnabled_trueWhenListed` (`Settings.Secure.putString(cr, "enabled_notification_listeners", "app.xercizleyici/app.xercizleyici.capture.WalletListenerService")` → true); `settingsIntent_action` → `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`.
- [ ] **Step 2: İşlət, FAIL gör.**
- [ ] **Step 3: `ListenerStatus`-u yaz.**
- [ ] **Step 4: İşlət, PASS gör.**
- [ ] **Step 5: Commit:** `feat: listener status check`.

---

### Task 5: Tutucu ekranı

**Files:**
- Create: `app/src/main/java/app/xercizleyici/ui/capture/CaptureScreen.kt`
- Create: `app/src/main/java/app/xercizleyici/ui/capture/CaptureViewModel.kt`
- Create: `app/src/main/java/app/xercizleyici/ui/capture/ClipboardFormat.kt`
- Modify: `app/src/main/java/app/xercizleyici/MainActivity.kt`
- Test: `app/src/test/java/app/xercizleyici/ui/capture/ClipboardFormatTest.kt`

**Interfaces:**
- Consumes: `RawNotificationDao.observeAll()`, `observeLastPostTime()` (Task 2); `ListenerStatus` (Task 4).
- Produces:
  - `fun formatForClipboard(items: List<RawNotification>): String` — hər bildiriş üçün blok; sahələr bu sıra və etiketlərlə, `null` olan sahə buraxılır: `package`, `time` (`yyyy-MM-dd HH:mm:ss`, cihaz saat qurşağı), `channel`, `category`, `title`, `text`, `bigText`, `subText`, `ticker`; bloklar arası `---` sətri.
  - `class CaptureViewModel(dao: RawNotificationDao) : ViewModel` — `val items: StateFlow<List<RawNotification>>`, `val lastPostTime: StateFlow<Long?>`; fabrika `CaptureViewModel.Factory(context)` `AppDatabase.get(context).rawNotificationDao()` ilə qurur.
  - `@Composable fun CaptureScreen(viewModel: CaptureViewModel)`.

Ekran (yuxarıdan aşağı, qara fon):
1. Vəziyyət kartı: dinləyici açıqdırsa yaşıl `#3DDC84` "Avtomatik qeyd işləyir", deyilsə qırmızı `#FF5C5C` "Bildiriş girişi verilməyib" + düymə "Bildiriş girişini aç" (`ListenerStatus.settingsIntent()`). Vəziyyət `ON_RESUME`-da yenidən yoxlanır; açıqdırsa `requestRebind` çağırılır.
2. Sətir: "Tutulan bildirişlər: N" və "Son: <vaxt>" (yoxdursa "Son: —").
3. Düymə "Hamısını kopyala" → `formatForClipboard` nəticəsi panoya, Toast "Kopyalandı".
4. Siyahı (`LazyColumn`, ən yeni yuxarıda): hər elementdə paket qısa adı (`Wallet` / `Play services`), vaxt, title, text, bigText; uzun mətn tam göstərilir.
5. Boş vəziyyət: "Hələ bildiriş yoxdur. Google Wallet ilə bir ödəniş et."

- [ ] **Step 1: Testləri yaz:** `formatForClipboard_includesFieldsInOrder` (bir element, bütün sahələr dolu → etiketlər göstərilən sırada); `formatForClipboard_skipsNulls` (`bigText = null` → `bigText` sətri yoxdur); `formatForClipboard_separatesWithDashes` (iki element → `---` bir dəfə); `formatForClipboard_keepsUnicode` (`"23,40 ₼ ödənildi"` dəyişmir).
- [ ] **Step 2: İşlət, FAIL gör.**
- [ ] **Step 3: `ClipboardFormat.kt`, ViewModel, ekranı yaz; MainActivity `CaptureScreen`-i göstərir.**
- [ ] **Step 4: Testlər PASS + build.** Run: `./gradlew testDebugUnitTest assembleDebug` — Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit:** `feat: capture screen`.

---

### Task 6: Telefonda sınaq (Saleh ilə)

Bu task kod yazmır; nəticəsi Plan 2-nin girişidir.

- [ ] **Step 1: Saleh telefonda Developer options + USB debugging açır** (nömrələnmiş addımlarla izah ver: Ayarlar → Telefon haqqında → Proqram təminatı məlumatı → "Build number"-a 7 dəfə toxun → Developer options → USB debugging), kabeli qoşur, telefonda "Allow" basır.
- [ ] **Step 2: Cihazı yoxla.** Run: `adb devices` — Expected: cihaz `device` vəziyyətində.
- [ ] **Step 3: Qur.** Run: `./gradlew installDebug` — Expected: `Installed on 1 device`.
- [ ] **Step 4: Saleh tətbiqi açır, "Bildiriş girişini aç" ilə icazə verir.** Ekranda yaşıl "Avtomatik qeyd işləyir" görünməlidir. Samsung-da tətbiqi "Sleeping apps"-dan çıxarmaq üçün addımları ver.
- [ ] **Step 5: Saleh Google Wallet ilə 1–2 real ödəniş edir.** Ekranda yeni bildirişlər görünməlidir.
- [ ] **Step 6: Məlumatı götür.** Saleh "Hamısını kopyala" ilə mətni söhbətə yapışdırır, və ya: `adb exec-out run-as app.xercizleyici cat databases/xerc.db > xerc.db` (WAL üçün `-wal`, `-shm` də) və `sqlite3` ilə oxu.
- [ ] **Step 7: Nəticəni qeyd et** `docs/wallet-notification-samples.md`-də (kart nömrəsinin son rəqəmləri `••••` ilə maskalanır): hansı paket, hansı kanal, title/text/bigText nümunələri, refund və ya başqa növ varsa. Commit: `docs: real wallet notification samples`.
- [ ] **Step 8: Bildiriş gəlməyibsə:** paket filtrini müvəqqəti genişləndirmə — əvvəlcə Wallet-in telefonda bildiriş icazəsi və kartın bildiriş ayarını Saleh ilə yoxla; yenə gəlmirsə dayandır və Saleh-ə bank bildirişinə keçid qərarını sor (spec §7.2).

---

## Sonrakı planlar (Plan 1-dən sonra, real nümunələrlə yazılacaq)
- **Plan 2 — Əsas:** pul modeli (`Long` qəpik), dövr/büdcə (§7.1), Wallet parser + "Yoxlanmalı" + təkrar qaydası (§7.2), kateqoriyalar və mağaza öyrənmə (§7.3), Nağd xərc formu + tez seçim, kalkulyator, "Dünən", titrəmə (§7.4, §7.12d), Ana səhifə: başlıq, dövr çipləri, ay naviqasiyası, nazik halqa diaqram + dilim vurğusu, kateqoriya siyahısı + keçən ayla müqayisə (§7.6, §7.12a), kateqoriya ekranı + sürüşdürmə + "Geri al" (§7.7), ilk qurulum bələdçisi + etibarlılıq bannerləri (§7.8, §7.12e.1).
- **Plan 3 — Abunəliklər və bildirişlər:** abunəliklər + təkrar qaydası + qiymət dəyişdi (§7.5, §7.12e.3), xatırlatma, büdcə 80%/100% (§7.9), ay sonu xülasəsi (§7.12b), axşam xatırlatması (§7.12e.2), Wallet xərc bildirişi + kateqoriya düymələri (§7.12d.2).
- **Plan 4 — Qalanlar:** ehtiyat nüsxə əl ilə + həftəlik avtomatik (§7.10, §7.12c), barmaq izi kilidi (§7.11), vidcet (§7.12), Quick Settings plitəsi, launcher alias "Nağd xərc" + statik qısayol (§7.4), borclar, etiketlər (§7.12e.4–5), Ayarlar ekranı (§7.13), release imza açarı (§8).
