<div align="center">

<img src="docs/images/icon.png" width="96" alt="">

# Verrou

**Lock your apps with a code, your fingerprint or your face. Nothing else.**
Free, open source, no ads, no trackers, no Internet access.

[Download the APK](https://github.com/Zeldown/Verrou/releases/latest) · [Illustrated install guide](https://zeldown.github.io/Verrou/install/) · [Français](README.fr.md)

<img src="docs/images/screens.png" alt="Lock screen, settings, journal and hidden notifications">

</div>

## Why Verrou

Popular app lockers show ads on the lock screen, sell usage data, and still let a locked app flash on screen before the lock appears. Verrou does one thing and does it properly.

- **Free for good.** No ads, no subscription, no paid feature. Verrou has no Internet permission, so nothing can leave your phone.
- **The lock comes first.** A protected app is covered the moment it opens, so its content never shows, even for an instant. Split screen, floating windows, picture-in-picture and bubbles are covered too.
- **Your code is really protected.** It is hashed with Argon2id and a key kept in your phone's security chip. Fingerprint and face unlocking are bound to a cryptographic key that Android invalidates if a new fingerprint or face is added.
- **No way around the lock.** Growing delays after wrong codes, like Android itself, up to one hour between attempts; once the delay is over, your right code always works, so nobody can lock you out for good by failing on purpose. Changing the phone time does not shorten them. The lock screen blocks screenshots, screen recording and overlays, and offers no link, ad or shortcut out.
- **Can't be turned off behind your back.** Reinforced protection, on by default, asks for your code to open Settings, the uninstaller and the Play Store, so nobody can stop, wipe or uninstall Verrou without it. Optionally, Verrou can also block its own uninstall, even from the home screen. If Verrou is stopped anyway, it warns you as soon as it is back.
- **Forgot your code? You choose how to get back in.** A recovery key to write on paper, two security questions you write yourself, your fingerprint or your phone code: pick at least one when you set Verrou up. Security-question attempts are limited (10, then a 24-hour wait); the recovery key is not. No account, nothing online.
- **Honest about its limits.** Verrou tells you what no app without root can prevent, records it in its journal, and points you to Android's Private Space when you need stronger isolation.

## Features

- Lock any app, with a quick search and locked apps listed first
- Relock when leaving the app, when the screen turns off, or after 1 or 5 minutes
- Hide the content of notifications from locked apps, on as soon as an app is locked
- Lock an app only during time ranges, per day of the week
- Suggest locking every newly installed app
- Lock the recent apps screen, on by default
- Reinforced protection: Settings, the uninstaller and the Play Store ask for the code
- "Lock all" quick settings tile
- Journal of wrong codes, new apps and protection being turned off, with an alert
- Backup detection that takes over if accessibility is turned off
- Shuffled keypad option, English and French
- System, light or dark theme, with your wallpaper colors or one of four palettes

## Install

The [illustrated install guide](https://zeldown.github.io/Verrou/install/) walks through every step with real screenshots and a video, in English and French.

1. Download `Verrou-x.y.z.apk` from the [latest release](https://github.com/Zeldown/Verrou/releases/latest), or add this repository to [Obtainium](https://github.com/ImranR98/Obtainium) to get updates automatically.
2. Open the file and allow the installation.
3. Follow the steps in the app. If Android greys out the accessibility setting, Verrou shows you how to allow it: open Verrou's app info, tap the menu at the top right, then **Allow restricted settings**.

Verrou needs Android 11 or later.

### Check the signature

Every release is signed with the same key. Its SHA-256 certificate fingerprint is:

```
28:A3:12:10:14:0B:D2:D8:72:E0:B4:CA:A7:34:60:13:CA:B1:98:18:07:3C:E5:61:8D:6C:A2:12:96:04:D8:9C
```

You can compare it with [AppVerifier](https://github.com/soupslurpr/AppVerifier) or `apksigner verify --print-certs Verrou-x.y.z.apk`.

## Permissions

| Permission | Why |
|---|---|
| Accessibility | Know which app is on screen, to show the lock before it appears. Verrou reads the app name only, never what it displays or what you type. |
| Display over apps | Cover the app while the lock opens. |
| Unrestricted battery | Stop the phone from shutting Verrou down. |
| Usage access (optional) | Backup detection when accessibility is turned off. |
| Notification access (optional) | Hide the content of notifications from locked apps. |
| Notifications | Alerts and new app suggestions. |
| Device administrator (optional) | Block uninstalling Verrou. No other admin power is used. |

No Internet, no camera, no location, no contacts.

## Limits

No app without root can stop someone who knows your phone code from starting the phone in safe mode, where no third-party app runs, or plugging it into a computer in debugging mode. Verrou warns you when USB debugging is on, and tells you when it comes back if it was stopped. Verrou does not cover a locked app's data shown elsewhere (home screen widgets, launcher search, photo picker, file manager), ongoing notifications (music, calls, navigation), a locked app's autofill, quick settings tile or keyboard used in other apps, apps that hide from accessibility, like some banking apps, when usage access is not granted, a screen reader or the assistant reading picture-in-picture windows and bubbles Verrou covers, actions on a locked app done without opening it (assistant voice commands, contactless payment), an app installed on purpose to show a locked app through its own see-through window (view only), the first seconds after the phone starts, external displays, or the sound of an app that is already playing either. For stronger isolation, use Android 15's Private Space.

If you turn reinforced protection off, anyone can erase Verrou's data from the phone's settings (Settings, Apps, Verrou, Storage, Clear data, after turning off Block uninstalling if it is on): everything is reset.

## Build

Requirements: JDK 21 and the Android SDK (platform 37.1).

```
./gradlew assembleRelease
```

Unit tests: `./gradlew testDebugUnitTest`.

## License

[GPL-3.0](LICENSE). Any redistributed copy must stay open source.
