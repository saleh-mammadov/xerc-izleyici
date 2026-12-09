<div align="center">


# Xərc izləyici

**A private, offline expense tracker for Android that records card payments automatically from bank and Google Wallet notifications.**

Monthly budget · thin donut overview · own transfers kept out of the budget · split payments · cash entry in two taps · subscriptions · debts

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/Internet%20permission-none-000000)
![License](https://img.shields.io/badge/License-MIT-blue)

[**Download APK**](../../releases/latest) · [Azərbaycanca](#azərbaycanca)

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-home.png" width="220" alt="Home" /><br/><sub>Home: monthly budget & donut</sub></td>
    <td align="center"><img src="docs/screenshots/04-cash-entry.png" width="220" alt="Cash entry" /><br/><sub>Cash entry with calculator</sub></td>
    <td align="center"><img src="docs/screenshots/03-category.png" width="220" alt="Category" /><br/><sub>Category details, swipe & undo</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/05-subscriptions.png" width="220" alt="Subscriptions" /><br/><sub>Subscriptions</sub></td>
    <td align="center"><img src="docs/screenshots/07-debts.png" width="220" alt="Debts" /><br/><sub>Debts</sub></td>
    <td align="center"><img src="docs/screenshots/06-settings.png" width="220" alt="Settings" /><br/><sub>Settings</sub></td>
  </tr>
</table>

## Features

**Budget at a glance**
- Monthly budget with a configurable start day; spent in red, remaining in green
- Thin donut chart: one fixed color per category, remaining budget as a white segment; tap a slice for details
- This week / this month / all time, browse previous months
- Change versus last month for every category (e.g. `−26%`)

**Recording expenses**
- **Automatic capture from bank apps** (Birbank, Leobank, m10) and Google Wallet via a notification listener — amount, merchant, card and time are parsed from the notification
- **New bank apps are detected**: when an unknown app posts something that looks like a bank message, the app asks once whether to read it; bank apps can also be picked by hand in *Settings → Bank apps*
- **Transfers between your own cards and cash withdrawals are not counted** as spending; they are listed separately under the categories. Own transfers are recognised from the recipient card or by pairing the outgoing and incoming notifications of two banks
- **Split a payment**: enter only your share, the rest stays out of the budget and can be tracked as money owed to you
- Bank adverts and refunds are not counted; one payment reported by both the bank and Wallet is recorded once
- Learns categories per merchant: categorize "Bravo" once, every later Bravo payment lands in *Groceries*
- Cash entry with an inline calculator (`12+3,5 = 15,50 ₼`), "Yesterday" chip, notes and `#tags`
- Quick picks: your most frequent expenses saved with one tap
- Separate **"Nağd xərc" launcher entry** (works with Samsung Good Lock back-tap), Quick Settings tile, home-screen widget and app shortcut
- Review queue for anything uncertain: unrecognised bank formats, transfers to other people (expense, debt or not an expense), possible duplicates, foreign-currency payments

**Recurring money**
- Subscriptions charged automatically on their due day, reminder the day before, price-change detection — never double-counted with the Wallet payment
- Debts (lent / borrowed), kept outside the budget

**Notifications**
- Budget alerts at 80 % and 100 %, end-of-month summary, optional 21:00 cash reminder

**Privacy & safety**
- **No `INTERNET` permission** — data never leaves the phone
- Fingerprint / device-credential lock (cash entry stays one tap away)
- JSON export / import and automatic weekly backup to a folder you choose

## How it works

Neither banks nor Google Wallet offer a public API for transaction history, so the app reads the notifications they post. A `NotificationListenerService` passes each notification through a gate: allowed bank apps are stored as raw text, unknown apps that look like a bank message trigger a one-time question, and everything else (chats, social apps) is discarded without being stored. A classifier then decides whether the text is a purchase, a transfer, a cash withdrawal or incoming money; only purchases count toward the budget. Anything it cannot read safely goes to the review queue instead of being guessed or dropped. The listener rebinds itself after app updates, reboots and every 15 minutes.

## Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 (pure-black AMOLED theme) |
| Storage | Room (SQLite) with schema migrations, DataStore |
| Background | WorkManager (subscriptions, reminders, weekly backup), NotificationListenerService |
| System | Glance widget, Quick Settings tile, BiometricPrompt, Storage Access Framework |
| Serialization | kotlinx.serialization (backup format) |
| Tests | JUnit 4, Robolectric, kotlinx-coroutines-test — **300+ unit tests** |
| Design | Google Stitch mock-ups in [`docs/stitch`](docs/stitch) |

```
app/src/main/java/app/xercizleyici/
├── domain/      pure logic: money format, amount calculator, periods, Wallet and bank parsers
├── data/        Room entities & DAOs, repositories, Wallet and bank ingest, backup
├── capture/     notification listener, capture gate, listener self-heal
├── ui/          Compose screens (home, entry, category, split, bank apps, subscriptions, debts, settings…)
├── work/        WorkManager jobs
├── notify/      notifications & receivers
└── system/      widget, tile, app lock
```

## Install

1. Download the APK from [Releases](../../releases/latest) and open it on the phone.
2. If notification access is greyed out: *Settings → Apps → Xərc izləyici → ⋮ → Allow restricted settings*.
3. Follow the 3-step setup (notification access, battery, notifications).

> Google Play Protect may warn about apps that read notifications and are not from the Play Store. The app has no internet access; all data stays on the device.

## Build

Requirements: Android Studio (JDK 17+), Android SDK 36.

```bash
./gradlew testDebugUnitTest   # run the unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

## Status

Version **0.3.0**. Tested on a Galaxy S25 Ultra with real Birbank and Leobank notifications (own transfers, adverts). Purchase formats of each bank are tuned as real samples arrive; until then bank purchases are counted and flagged for a quick check.

---

## Azərbaycanca

**Xərc izləyici** — Android üçün şəxsi, internetsiz xərc tətbiqi. Bank tətbiqlərinin (Birbank, Leobank, m10) və Google Wallet-in bildirişlərindən ödənişləri avtomatik yazır, nağd xərcləri iki toxunuşla əlavə etməyə imkan verir və aylıq büdcəni nazik halqa diaqramla göstərir.

- Aylıq büdcə, kateqoriyalar, keçən ayla müqayisə
- Bank və Google Wallet ödənişlərinin avtomatik qeydi, yeni bank tətbiqini tanıma, mağazaya görə kateqoriya öyrənmə
- Öz kartlar arası köçürmə və nağdlaşdırma xərc sayılmır, ayrıca göstərilir
- Ödənişi böl: yalnız öz payın xərc sayılır
- Kalkulyatorlu nağd xərc formu, tez seçim, "Nağd xərc" ikonu, vidcet
- Abunəliklər, borclar, etiketlər, "Yoxlanmalı" siyahısı
- Büdcə xəbərdarlığı, ay sonu xülasəsi, axşam xatırlatması
- Barmaq izi kilidi, ehtiyat nüsxə; internet icazəsi yoxdur — məlumat yalnız telefonda qalır

## Author

**Saleh Məmmədov** · [GitHub](https://github.com/saleh-mammadov)

Built with an AI-assisted workflow (Claude Code) from a written design spec to a tested app.

## License

[MIT](LICENSE)
