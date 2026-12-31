# LifeOS progress notes

Read this first when resuming. README.md has design decisions and Android restrictions.
The full specification is the owner's original 24-section LifeOS document (attach it again in a new chat).

## Done
- [x] Phase 1: Gradle setup, theme, navigation, Room v1, seed data, Home dashboard, prayer location and theme settings
- [x] Core engine in :domain (scheduling, weekly overrides, CT planner, reminder dates, prayer times), 16 unit tests
- [x] GitHub Actions build passed (reported by owner, 31 Dec 2026)

## Next, in order (tick only after the Actions build passes)
- [ ] Fixed signing key so updates keep the data (v0.2.0, awaiting build; key comes from the SIGNING_KEY secret, never commit it)
- [ ] Phase 2: routine, timetable and weekly focus editing (written, awaiting build)
- [ ] Phase 3: CT entry, topic ticks, reschedule, delete, DEMO preview (written, awaiting build). Still missing: editing other CT fields, adding topics later, preparation priority, manual moving of generated sessions
- [ ] Phase 4: notifications, alarms, actions, snooze, reboot handling
- [ ] Phase 5: wallpaper generation, preview, apply, auto update
- [ ] Phase 6: calendar events, remaining prayer options
- [ ] Phase 7: study timer, analytics, backup/restore, settings, accessibility, UI and database tests

## Repository
ipe-asmaul/life_os_academic_routine (public). Work goes on branch phase-2-3.

## Still to check on a real phone
Home screen, persistence after restart, prayer settings.

## Rules
- Room changes after v1 need a migration.
- CT dates are never invented.
- Local check: the :domain module compiles and tests without the Android SDK; :app only builds on GitHub or Android Studio.
