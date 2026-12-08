# Cash Share

**Cash Share** is an Android app for keeping track of money between friends: who you owe, who owes you, how much has already been paid back, and how much is left. It is built with Kotlin, Jetpack Compose and **Material 3 Expressive**, and keeps all data on your device.

## Features

- **Two directions**: "I owe" and "Owed to me", switchable on the main screen.
- **People with multiple debts**: each person can have any number of separate debts (pizza, tickets, a loan…).
- **Several people and items at once**: add one or more people and several "what for + amount" items in one go. The form sums everything up automatically, and can give each person the full amount or split it equally.
- **Quick transfer**: tap a person on the main screen, type how much you sent (or received) and confirm. The amount pays off that person's earliest debts first.
- **Repayments**: tap a debt, enter how much was paid back (with date and note). Quick "everything" and "half" buttons.
- **Progress bars**: wavy Material 3 Expressive progress indicators show what has been repaid vs. the total.
- **Repayment history with undo**: every repayment is listed and can be undone.
- **Swipe to edit or delete**: swipe an entry on the main screen to the left. Deleting asks for confirmation and offers "Restore last deleted" for 10 seconds.
- **Edit everything**: one-off, monthly and shared debts, including adding or removing people from a shared debt.
- **Forgive the rest**: close a debt without entering a fake repayment (shown in the history and can be undone).
- **Search and sort**: find people, titles and notes; sort by amount, name, nearest due date or newest.
- **Receipt photos**: attach a photo (camera or gallery) to any debt. Photos stay in the app's private storage.
- **Statistics**: monthly bar chart of how much was lent/borrowed and paid back over the last 6 or 12 months.
- **App lock**: optional lock with your fingerprint, face or the phone's PIN/pattern.
- **Launcher shortcuts**: long-press the app icon to add "Owes me" or "I owe" debts directly.
- **Monthly debts**: for shared subscriptions and other recurring costs. The amount is added automatically every month; the subscription can be ended or resumed.
- **Due dates and reminders**: notifications one day before and on the due date, and when a new monthly instalment is added. The reminder time is configurable.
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
- **Automatic updates**: once a day the app checks this repository's latest release; when a newer version exists it downloads the APK and opens the installer.
- **Weekly cache cleanup**: the app clears its cache once a week.
- **Material You**: dynamic colors from your wallpaper (Android 12+), light/dark/system theme, springy expressive animations and shapes.
- **Tested**: every build runs unit tests and an end-to-end UI test on an Android emulator before a release is published.
- **Languages**: English, Polish, German, Spanish, French, Italian, Portuguese, Ukrainian, Turkish, Czech, Chinese (Simplified), Japanese and Hindi. On Android 13+ the language can be changed per app in system settings.

## Requirements

- Android 8.0 (API 26) or newer.

## Download

Download the APK from the [latest release](https://github.com/Novicek000/cash-share/releases/latest) and install it on your phone (allow installing from unknown sources when asked).

When `versionName` in `app/build.gradle.kts` changes and reaches `main`, a new versioned release (e.g. `v1.0.3`) is published automatically. The app checks for new releases once a day, downloads the APK and opens the installer.

### Signing

All releases are signed with the same key, so updates install over the previous version. The key is provided to GitHub Actions through repository secrets:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | the keystore file (`.jks`), base64-encoded |
| `SIGNING_PASSWORD` | the keystore and key password (alias `cashshare`) |

Without these secrets the workflow still builds an APK, but refuses to publish a release. Versions 1.0.0–1.0.2 were signed with throwaway debug keys, so updating from them requires uninstalling once.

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
- A debt is **paid off** (archived) when the remaining amount reaches zero (repayments plus any forgiven amount).

## Privacy

All your data stays in the app's local database unless you export it yourself. The only network request is the daily update check, which reads the public list of releases of this repository on GitHub and sends no personal data.
