# Cash Share

**Cash Share** is an Android app for keeping track of money between friends: who you owe, who owes you, how much has already been paid back, and how much is left. It is built with Kotlin, Jetpack Compose and **Material 3 Expressive**, and keeps all data on your device.

## Features

- **Two directions**: "I owe" and "Owed to me", switchable on the main screen.
- **People with multiple debts**: each person can have any number of separate debts (pizza, tickets, a loan…).
- **Repayments**: tap a debt, enter how much was paid back (with date and note). Quick "everything" and "half" buttons.
- **Progress bars**: wavy Material 3 Expressive progress indicators show what has been repaid vs. the total.
- **Repayment history with undo**: every repayment is listed and can be undone.
- **Monthly debts**: for shared subscriptions and other recurring costs. The amount is added automatically every month; the subscription can be ended or resumed.
- **Due dates and reminders**: notifications one day before and on the due date, and when a new monthly instalment is added.
- **Phone contacts**: pick a person from your contacts. Their name, number and photo are imported.
- **Quick reminders**: send a ready-made reminder message by SMS or any messenger (Messenger, WhatsApp, Telegram…).
- **Summary**: net balance per currency (owed to you minus what you owe) and upcoming due dates.
- **Archive**: paid-off debts move to the archive automatically. Confetti included 🎉
- **All currencies**: every ISO 4217 currency. Each debt can use its own currency.
- **First-run setup**: choose your country and default currency (changeable later in Settings).
- **Home-screen widget** (resizable):
  - small: the total amount left,
  - medium: total plus the top 3 people,
  - large: a full list with progress bars.
  - Tap the header to switch between "I owe" and "Owed to me".
- **Backup**: export everything to a JSON file and restore it later.
- **Material You**: dynamic colors from your wallpaper (Android 12+), dark mode, expressive motion and shapes.
- **Languages**: English, Polish, German, Spanish, French, Italian, Portuguese, Ukrainian, Turkish, Czech, Chinese (Simplified), Japanese and Hindi. On Android 13+ the language can be changed per app in system settings.

## Requirements

- Android 8.0 (API 26) or newer.

## Download

Download the APK from the [latest release](https://github.com/Novicek000/cash-share/releases/latest) and install it on your phone (allow installing from unknown sources when asked).

Every push to `main` also publishes a fresh test build as the [`latest-build`](https://github.com/Novicek000/cash-share/releases/tag/latest-build) pre-release. When `versionName` in `app/build.gradle.kts` changes and reaches `main`, a new versioned release (e.g. `v1.0.1`) is published automatically.

## Building locally

Requirements: JDK 17+ and the Android SDK (API 37).

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

## Tech stack

| Area | Library |
| --- | --- |
| UI | Jetpack Compose, Material 3 (1.5, Expressive) |
| Navigation | Navigation Compose |
| Storage | Room (SQLite) |
| Widget | Jetpack Glance |
| Background work | WorkManager |
| Backup | kotlinx.serialization (JSON) |

## Project structure

```
app/src/main/java/pl/cashshare/
├── data/        Room entities, DAO, repository, money math, settings, JSON backup
├── ui/          Compose screens, components and theme
├── widget/      Glance home-screen widget
├── work/        Reminder worker and notifications
└── util/        Contacts picker and reminder messages
```

## How amounts are calculated

- Amounts are stored as integers in 1/100 units to avoid rounding errors.
- For a **monthly debt**, the total is `amount × number of months since the first instalment` (including the current month). It stays active until you end the subscription and everything is paid.
- A debt is **paid off** (archived) when the remaining amount reaches zero.

## Privacy

Cash Share does not use the internet. All data stays in the app's local database unless you export it yourself.
