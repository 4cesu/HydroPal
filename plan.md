# HydroPal: plan

The single source of truth for this app. If code and this file disagree, this file wins.
To change a decision, edit this file first, then the code.

Status: **plan approved 2026-12-23. Phases 0 to 7 done, v1.0.0 and v1.1.0 published 2026-12-23, v1.1.1 published 2026-12-24. Still open from Phase 8: real-device test, key backup, developer account choice.**
Written 2026-12-23.

## 1. What it is

An Android app that works out how much you should drink, reminds you at sensible times, and shows
whether you are keeping up. A water droplet mascot reacts to how you are doing.

**Main loop:** reminder arrives → tap "+250 ml" → droplet fills up → hit the goal → streak grows.

**Privacy:** no accounts, no ads, no tracking. All personal data stays on the device. The only
internet use is asking GitHub whether a newer version exists, and downloading it.

## 2. Decisions

"Chosen" = the user picked it. "Proposed" = a default the user can still change.

| Topic | Decision | State |
|---|---|---|
| Name | HydroPal | Chosen |
| Mascot and icon | Chubby smiling water droplet | Chosen |
| Devices | Android phones and tablets | Chosen |
| Data | Local database only, no accounts | Chosen |
| Reminders | Smart: spread over waking hours, adapt to what you drank | Chosen |
| Onboarding | Balanced set of questions (3.1) | Chosen |
| Drinks | Water plus other drinks | Chosen |
| Extras | Notification quick-add, streaks and badges, home screen widget | Chosen |
| Backup | Save and restore a backup file | Chosen |
| Look | Style A, soft and playful (`design/mockups/home-styles.html`) | Chosen |
| Themes | Light and dark. Follows the device by default, can be fixed in Settings | Chosen |
| Uploads | Push to GitHub when a phase is finished | Chosen |
| Release | APK on GitHub Releases, updates from inside the app | Chosen |
| Audience | The user and friends only. Never the Play Store | Chosen |
| Repo | One public repo for code and releases: `4cesu/HydroPal` | Chosen, created |
| App ID | `com.hydropal.app`. Cannot change after the first release | Proposed |
| Android version | 8.0 (API 26) and up | Proposed |
| Minimum age | 14, because the goal formula uses adult figures | Proposed |
| Language | English | Proposed |

## 3. Features in version 1

### 3.1 Onboarding
One question per screen, with a progress bar and a back button. The droplet guides you.

1. Welcome
2. Nickname
3. Units: ml or fl oz, kg or lb
4. Weight
5. Age
6. Sex: male, female, or skip
7. Activity: low, moderate, high
8. Climate: mild, warm, hot
9. Usual wake and sleep times
10. Your goal, how it was calculated, and a slider to change it
11. Reminders: explain why first, then show Android's permission prompt

- Refusing notifications never blocks the app. Home then shows a small "Reminders are off" card.
- Closing the app midway keeps the answers.
- Every answer can be edited later in Settings. The app then offers the new goal and never
  replaces a hand-set goal without asking.

### 3.2 Daily goal
The goal counts **drinks only**, not water in food.

| Step | Rule |
|---|---|
| Base | Male 2000 ml, female 1600 ml, skipped 1800 ml |
| Weight | Base × (weight ÷ reference), limited to 0.8 to 1.3. Reference: male 70 kg, female 60 kg, skipped 65 kg |
| Activity | Low +0, moderate +250, high +500 ml |
| Climate | Mild +0, warm +250, hot +500 ml |
| Finish | Round to nearest 50 ml, keep between 1200 and 3500 ml |

Example: female, 54 kg, moderate, hot = 1600 × 0.9 + 250 + 500 = 2190, rounded to **2200 ml**.

- The base comes from the European Food Safety Authority: 2.5 L (men) and 2.0 L (women) of total
  water a day from age 14, of which 70 to 80% comes from drinks. We use 80%.
- The weight, activity and climate steps are **our own estimates**, not medical figures.
- Age checks the minimum. Within 14+, EFSA's figure is the same for every age, so it does not
  change the goal. The app says so honestly.
- The goal screen says: "This is an estimate, not medical advice. If you are pregnant,
  breastfeeding, or have a heart or kidney condition, use the amount your doctor gave you."
- Hand-set goals: 500 to 5000 ml.

### 3.3 Home and logging
- Droplet fills with today's progress. Shows amount, goal and time of next reminder.
- **What is left** is the most prominent number: ml to go, plus how many usual cups that is.
- One big button logs your usual cup. Other sizes: 150, 250, 350, 500 ml, or custom (1 to 2000 ml).
- Every log shows **Undo**. Today's list allows edit and delete.
- Drinks and how much counts toward the goal (our estimates, shown in the app):

| Drink | Counts |
|---|---|
| Water, sparkling water, sports drink | 100% |
| Tea | 95% |
| Coffee, milk, juice, soft drink | 90% |

- Mascot moods: thirsty, okay, happy, celebrating, sleeping. Based on progress compared with where
  you should be at this time of day.
- **Safety:** if more than 1000 ml is logged within 60 minutes, the droplet suggests slowing down.
  Reminders pause for the next hour.

### 3.4 Smart reminders
These are notifications made on the device. They work offline.

1. Active window: wake time to 1 hour before sleep.
2. Drinks left = amount left ÷ usual cup, rounded up.
3. Gap = time left ÷ drinks left, kept between 45 and 180 minutes.
4. Next reminder = last drink or last reminder, whichever is later, plus the gap.
5. Logging, undoing or changing settings recalculates it. Drinking after a snooze cancels the snooze.
6. Goal reached: stop until tomorrow.
7. Three reminders ignored in a row: use the longest gap until you log something or a new day starts.

- Notification buttons: **+ usual cup** and **Snooze 15 min**. A new reminder replaces the old one.
- Only one alarm is ever set, using Android's `setExactAndAllowWhileIdle`. Other alarms may arrive an
  hour late. Android grants the exact-alarm permission by itself, without asking the user. Google Play
  only allows it for alarm and calendar apps, so a Play release would need another solution.
- Rescheduled after restart, app update, clock change and time zone change. If planning or
  showing a reminder fails, it tries again 15 minutes later.
- Settings: on/off, sound and vibration (opens Android's own screen), and a **Send test reminder** button.
- Some brands kill background apps. Settings links to the battery screen with short advice.

### 3.5 History and charts
- **Day:** drinks through the day. **Week and Month:** bar per day with a goal line.
  **Year:** average per month.
- Summary: daily average, days goal was met, best day, share by drink type.
- Tap a bar for its exact figures and to edit that day's drinks.
- Charts have text descriptions for screen readers and never rely on colour alone.
- Days with no logs show as empty, not as failure.

### 3.6 Streaks and badges
- Streak = days in a row the goal was met. Today does not break it until the day ends.
- Badges: first drink, first goal, 3, 7, 30 and 100-day streaks, 100 drinks logged, tried 5 drinks.
- No badge rewards going far over the goal.
- Streaks and badges are calculated from history, so edits keep them correct.

### 3.7 Home screen widget
- Droplet, today's amount and goal, next reminder time, and a **+ usual cup** button. Resizable, small and wide.
- Updates on every log, reminder and snooze, and at the start of a new day. The reminder line hides when no reminder will come.

### 3.8 In-app updates
1. On opening, at most once every 12 hours, the app asks GitHub for the latest release. Settings
   also has **Check for updates**.
2. If newer, a card shows the version and what changed, with **Update** and **Later**.
3. Update downloads the APK with a progress bar.
4. Before installing, the app checks the file's SHA-256, app ID, higher version, and same signing key.
   Any mismatch: delete the file and explain.
5. Android asks the user to confirm. The first time, it also asks to allow installs from HydroPal.
6. Data is kept. The app never forces an update, and works normally if GitHub is unreachable.

### 3.9 Settings
Profile, goal, units, usual cup, wake and sleep times, reminders, theme (system, light, dark),
backup, updates, about, and **Delete all data** (asks for confirmation).

### 3.10 Tablets
- Phone: bottom bar with Home, History, Badges, Settings.
- Tablet and landscape: side rail, with Home showing droplet and today's list side by side, and
  History showing chart and details side by side.
- Decided by window width, so split screen and foldables work. Rotating never loses input.

### 3.11 Backup file
- Settings has **Save backup** and **Restore backup**, using Android's file picker. No storage permission.
- One JSON file with a format version, holding profile, settings, drinks and daily goals.
- Restore checks the whole file first, shows what it contains, and asks before replacing current data.
  It is all or nothing: a damaged file changes nothing.
- The file is not encrypted. The app says so when saving.

## 4. Not in version 1

Play Store release, accounts, cloud sync, ads, smartwatch, Health Connect, social features, custom drinks, iOS.

## 5. How it is built

Same tools as Pomocard and QuizRun, which are already on this PC.

| Part | Choice |
|---|---|
| Language and screens | Kotlin, Jetpack Compose, Material 3 |
| Database | Room for drinks and goals, DataStore for settings |
| Reminders | AlarmManager and broadcast receivers |
| Widget | Android RemoteViews. Glance was planned, but it adds permissions this app does not need |
| Charts | Drawn with Compose, no chart library |
| Updates | GitHub Releases API and Android PackageInstaller. No extra library |
| Tests | JUnit, Robolectric, Compose UI tests |
| Starting versions | AGP 9.2.1, Kotlin 2.2.10, Gradle 9.4.1, Compose BOM 2025.10.01, Room 2.8.5 |
| Android levels | min 26, target 36 |

**Data stored**

| Table | Fields |
|---|---|
| `drink_entry` | id, time, day, drink type, amount in ml, counted ml |
| `daily_goal` | day, goal in ml |

- Always stored in ml and kg, converted only for display.
- `daily_goal` keeps each day's goal, so changing it today does not rewrite the past.
- A day switches halfway through your sleep, not at midnight, so late nights count correctly. The
  day is saved with each drink, so later schedule changes do not move old entries.
- Database upgrades use tested migrations. Never wipe data on update.

**Code layout** (one app module, `com.hydropal.app`): `data`, `domain` (goal, reminder, streak and
day rules, plain Kotlin), `reminders`, `update`, `widget`, `ui` (one folder per screen).
The app, notification and widget all log through the same function.

**Permissions:** notifications, exact alarms, run after restart, internet, install updates. Nothing else.

## 6. Releases and signing

- Version tags like `v1.0.0`. File name `HydroPal-1.0.0.apk`. Release notes appear in the app.
- Version code goes up by at least 1 every release.
- **The signing key is the most important file.** If it is lost, existing users can never update and
  must uninstall. It stays outside the repo. The user keeps two backups, plus the password.
- Releases are built and uploaded from this PC. Each release needs the user's OK.
- `.gitignore` blocks keys, passwords, `local.properties` and build output.
- Commits use GitHub's private no-reply email, because the repo is public.

### Google's new install rules
Google is starting to require apps on certified Android devices to come from a verified developer,
even outside the Play Store. It began in four countries on 30 September 2026. Worldwide expansion
is reported to start in January 2027 and spread over several months.

| Option | Cost | Effect |
|---|---|---|
| Limited account | Free | No ID check, up to 50 devices. A payments profile with a legal name is reportedly needed |
| Full account | $25 once, plus ID | No device limit. Not needed for a friend group |
| No account | Free | Users must go through Android's advanced flow, which includes a one-time 24-hour wait |

Proposed: the free limited account, since the app is only for the user and friends. "No account" is the
fallback if the user does not want to sign up.
Re-check the rules at Phase 8, because they are still changing. Whether in-app updates behave
differently under them must be tested then.

## 7. Phases

Work in order. A phase is finished only when its "Done when" is true. Then tick it here.

- [x] **Phase 0: Setup.** Project skeleton, `.gitignore`, README. Android Studio's bundled Java is
      broken on this PC, so builds use JDK 24. (GitHub repo already created.)
      *Done when:* an empty app opens on the emulator and tests run.
- [x] **Phase 1: Look.** Home screen mock-up in 3 styles: soft and playful, clean and calm, bold and
      game-like. User picks one. Then mock up the other screens, tablet layouts, mascot moods and icon.
      *Done when:* the user approves, and colours, fonts and spacing are written in `design/DESIGN.md`.
- [x] **Phase 2: Rules and data.** Goal, day, reminder and streak rules, plus the database. Tests first.
      *Done when:* tests pass, including midnight, late sleepers, time zones and clock changes.
- [x] **Phase 3: Onboarding and Home.** Real screens, logging, undo, mascot moods, icon.
      *Done when:* a new user can finish onboarding and log drinks on phone and tablet, and data
      survives a restart.
- [x] **Phase 4: Reminders.** Scheduling, notification buttons, snooze, test button.
      *Done when:* reminders arrive with the app closed, in idle mode and after restart, and the
      quick-add works without opening the app.
- [x] **Phase 5: History, streaks, badges.**
      *Done when:* charts match the database with 0, 1 and 365 days of data.
- [x] **Phase 6: Widget, Settings, backup file.**
      *Done when:* app, notification and widget always show the same total, and a backup restores
      exactly after a reinstall.
- [x] **Phase 7: In-app updates.**
      *Done when:* an older version updates itself to a newer one with data kept, and a tampered file,
      no internet and a cancelled download are all handled.
- [ ] **Phase 8: Polish and release.** Accessibility, large text, dark mode, rotation, code and
      security review, free developer account set up (or skipped), signing key and backups, real-device test.
      *Done when:* the user approves and `v1.0.0` is on GitHub Releases.

## 8. Quality bar

- Tests written before the rules they check. At least 80% coverage on `domain`, `data`, `reminders`
  and `update`.
- Tested on a phone and a tablet emulator, on the oldest and newest supported Android.
- Tap targets at least 48 dp, readable contrast, works at 200% text size, respects reduced motion.
- No crash or lost data when offline, rotated, or closed midway.

## 9. Needs the user

| When | What |
|---|---|
| Phase 1 | Pick a style, then approve the screens |
| Phase 8 | Sign up for the free limited account (or skip it), store the signing key backups, approve the release |

## 10. Sources

- Water intake: [EFSA summary report](https://www.efsa.europa.eu/sites/default/files/2017_09_DRVs_summary_report.pdf)
- Alarms: [Android Doze guide](https://developer.android.com/training/monitoring-device-state/doze-standby)
- Updates: [PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams)
- Install rules: [Android developer verification](https://developer.android.com/developer-verification/guides),
  [Heise on the January 2027 expansion](https://www.heise.de/en/news/Starting-January-2027-Google-expands-Android-developer-verification-worldwide-11534186.html),
  [TechPulse Daily on the free account](https://techpulsedaily.io/en/article/android-developer-verification-limited-distribution-account/)
