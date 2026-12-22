# HydroPal

A cute Android water tracker for phones and tablets, with a water droplet for a mascot.
It works out a daily goal for you, reminds you to drink, and shows how you are doing over time.

**Status:** in development. There is no release to install yet.

## Planned for version 1

- Short onboarding that sets a daily goal for you
- Smart reminders that adapt to what you already drank, with quick-add on the notification
- Water and other drinks
- History with day, week, month and year charts
- Streaks, badges and a home screen widget
- Backup file you can save and restore
- Updates from inside the app

Full details and progress: [plan.md](plan.md)

## Privacy

No account, no ads, no tracking. Your data stays on your device unless you save a backup file
yourself. The app only goes online to check GitHub for updates and download them.

## Install

Once released, download the APK from [Releases](https://github.com/4cesu/HydroPal/releases) and open
it on your device. Needs Android 8.0 or newer.

## Build it yourself

Needs JDK 24 and the Android SDK (API 36). Set `ANDROID_HOME` to your SDK folder, then run:

```
./gradlew testDebugUnitTest assembleDebug
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

HydroPal gives estimates, not medical advice.
