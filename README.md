# LifeOS

Shows your daily routine on the wallpaper and reminds you when each activity starts. Works offline.

- Tap an activity to edit or delete it; **Add** creates one.
- **Classes** shows the whole week of classes; tap one to edit it.
- **Prayer times**: set them and the linked activities move to match. Classes stay where they are.
- The wallpaper (home and lock screen) lists today's routine, highlights the current item and dims finished ones.
- Each activity can notify at its start time and optionally some minutes before.

## Install

Actions tab → latest green "Android build" → download `lifeos-debug-apk` → install the APK.
Open the app once and allow notifications.

Some phones (Xiaomi, Oppo, Vivo, Realme and others) stop background apps. If reminders or the wallpaper
stop updating, set the app's battery use to unrestricted and enable autostart.

## Build

`./gradlew :domain:test :app:testDebugUnitTest :app:assembleDebug` (JDK 17, Android SDK 35).
The signing key comes from the `SIGNING_KEY` repository secret; never commit it.
