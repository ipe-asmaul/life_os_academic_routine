# LifeOS

Offline-first academic planner for Android (Kotlin, Compose, Room, Hilt).

## Status

| Part | State |
|---|---|
| Scheduling engine, weekly overrides, CT preparation planner, reminder dates, prayer calculator (`:domain`) | Written; 16 unit tests pass (Kotlin 2.0.21) |
| Android app (`:app`): theme, navigation, database, seed data, Home dashboard, prayer location and theme settings | Written; **not yet compiled** |

## Build

**GitHub (no setup on your computer):** create a repository, push this folder, open the Actions tab,
and when "Android build" passes, download `lifeos-debug-apk`, unzip it and install the APK on your phone
(Android asks you to allow installs from that source).

**Android Studio:** open the folder and let it sync (needs internet once), then press Run.
Command line: `./gradlew :domain:test :app:assembleDebug` (JDK 17+ and Android SDK 35).

## Check on the phone

1. Home shows today's classes and plan. Tick an item, close the app, reopen: it stays ticked.
2. Settings: enter latitude and longitude. Prayer-based items move to calculated times.
3. Turn on airplane mode: nothing changes.

## Design decisions

- `:domain` is pure Kotlin, so all scheduling rules are testable without a device.
- Priority: university, fixed activities, CT preparation, lecture completion, mandatory routines,
  weekly focus, flexible, optional.
- Lecture completion is generated from the timetable, so routine or weekly-focus edits cannot remove it.
- Items that do not fit are reported with free times; they are never dropped silently.
- Schedules, days remaining and preparation plans are computed, not stored.
- Choices not in the specification (all editable data or constants): 30 min "Dinner and rest" after Isha;
  weekly focus 60 min on days ending at 4 PM or later, otherwise 90; daily CT capacity 4 h Thu/Fri,
  1 h Sat/Tue, 2 h other days; Karachi method with Hanafi Asr.

## Database

Version 1: course, class_slot, routine, weekly_focus, weekly_override, exam, exam_topic, day_edit, completion.
Prayer settings are in DataStore. Tables for study sessions, academic events, notification records and
wallpaper settings will be added with their phases, each with a Room migration.

## Not built yet

- Home: task editing, quick actions, study hours, DEMO preview of CT notifications.
- Phase 2: routine, timetable and weekly-focus editing screens.
- Phase 3: CT and topic entry.
- Phase 4: notifications and alarms.
- Phase 5: wallpaper.
- Phase 6: calendar; more prayer options (high-latitude rule, time zone, minute adjustments, location permission).
- Phase 7: analytics, study timer, backup/restore, UI and database tests.

## Android restrictions that shape later phases

- Android 13+: notifications need the user's permission.
- Android 12+: exact alarms need special access; from Android 14 it is usually off for new installs.
  Without it reminders can arrive late.
- Force-stopping the app cancels its alarms until it is opened again. Some manufacturers' battery
  managers also delay or kill background work.
- Alarms are cleared on reboot and must be rescheduled by a boot receiver.
- Wallpaper: `WallpaperManager` can set home, lock or both without a confirmation dialog, but some
  manufacturer skins ignore the lock-screen flag. Updates tied to task start times depend on the alarm limits above.
- Adding events to the phone calendar can use an insert intent, which needs no permission.
