# WakeBridge

An Android alarm that wakes you after a set amount of **actual sleep**, not after a set time.

WakeBridge works with [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) and a
watch or band that reports when you fall asleep and wake up (for example Amazfit/Mi Band devices,
Zepp OS and Xiaomi devices). Gadgetbridge tells WakeBridge when you fall asleep and wake up;
WakeBridge counts the time asleep and has Gadgetbridge set the alarm on the watch. Brief
awakenings pause the count.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="24%" alt="Night sleep: asleep, with the alarm after 7 h 30 min of sleep and the night on the timeline">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="24%" alt="Day naps: a 30-minute nap in progress">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="24%" alt="The timeline of the day, with the night's start and end">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="24%" alt="Settings: the watch, the fail-safe and phone backup alarms">
</p>

## Installing

- **F-Droid:** add the [LjL-Droid](https://github.com/LjLies/LjL-Droid) repository by opening
  [this link](https://fdroid.link/#https://ljlies.github.io/LjL-Droid/repo?fingerprint=A54E24739F3816E0BDD8DCBF87FB3B72E744462E4E4E8DE1A5914713F6190DE0)
  on the phone, then install WakeBridge.
- **APK:** from the [releases](https://github.com/LjLies/WakeBridge/releases).

Android 8.0 or later and [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) are
needed. The setup screen walks through Gadgetbridge's settings.

## Features

- **Day and Night panes**, mirroring each other: "Next nap" / "Every nap" and "Tonight" /
  "Every night", a sleep amount slider, and **Wake me**:
  - after the amount of actual sleep (awakenings pause the count),
  - the amount after first falling asleep,
  - a plain countdown (naps) or at the night's end (nights).
- **Vertical timeline** of the day, noon to noon: drag the night's start and end (or tap them
  for exact times). They also decide when automatic naps can start. Left or right side, in
  Settings.
- **Nights** never ring later than the night's end, wait with an alarm there until sleep is
  detected, and push the alarm later by the time spent awake. Today's naps can count toward the
  night.
- **Fail-safe alarm**: naps hold the earliest possible alarm from the start, so a missed event
  can only wake you early.
- **Phone backup alarm**: the phone rings a few minutes after the watch alarm unless the watch
  reports waking up. With the watch disconnected, only the plain countdown can start, and it
  rings on the phone.
- **Quick Settings tile**: tap starts the Day pane's nap; tap during a session cancels it, with
  a few seconds to undo; long-press opens the app.
- **Setup screen**: Gadgetbridge settings step by step, phone permissions and a test alarm.
- **Diagnostics** (in Settings): the event log, which you can share as a file or as text. It shows
  when you slept, and is shared in English with the phone's model and the versions of WakeBridge
  and Android.

## Good to know

- The alarm rings on the watch, so it goes off even if the phone stops WakeBridge.
- Gadgetbridge puts WakeBridge's alarms in a free slot on the watch (one that's off and has no
  name), titled "WakeBridge". WakeBridge only ever dismisses alarms with that title, but it can't
  choose the slot: give your own switched-off alarms a name so Gadgetbridge leaves them alone.
- Watch alarms have minute resolution, so wake-up times are rounded up to the next minute.
- WakeBridge can't tell whether a watch reports sleep: the setup screen shows the last sleep
  events received.
- **Permissions:** notifications and full-screen alarms, exact alarms, starting after a reboot (to
  set its alarms again), Bluetooth (to see whether the watch is connected), and being left
  out of battery optimisation, which keeps the phone's own timers on time. WakeBridge has no
  internet access.

## Building

Standard Gradle build (`./gradlew assembleDebug`), Android 8.0 or newer.

To build without accepting Google's Android SDK license, use the open SDK from
[LjLies/Android-Development](https://github.com/LjLies/Android-Development). The APKs work the
same but aren't byte-identical to ones built with Google's SDK:

```bash
setup-sdk.sh --api 37 --build-tools 36.0.0
```
```bash
ANDROID_HOME=~/oss-android-sdk ./gradlew assembleDebug testDebugUnitTest
```

The unit tests use Robolectric, which downloads Android framework jars from Maven Central. If
Central rate-limits you, set `robolectricRepoUrl` in `~/.gradle/gradle.properties` to a mirror,
e.g. `https://maven-central.storage-download.googleapis.com/maven2`.

### How it talks to Gadgetbridge

| Direction | Gadgetbridge interface |
|---|---|
| Gadgetbridge → WakeBridge | Device actions "On Fall Asleep" / "On Wake Up" set to *Send Broadcast*, with WakeBridge as the broadcast package. Default messages `nodomain.freeyourgadget.gadgetbridge.FellAsleep` / `.WokeUp` |
| WakeBridge → Gadgetbridge | Intent API `nodomain.freeyourgadget.gadgetbridge.command.SET_ALARM` / `DISMISS_ALARM`, enabled per device with "Allow 3rd party apps to set alarms" |

Gadgetbridge has no command to move an alarm, so a move is a dismissal followed by a new alarm.
A finished alarm stays on the watch for a few minutes, so snoozing still works. The design is in
[docs/redesign.md](docs/redesign.md).
