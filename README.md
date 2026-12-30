<div align="center">

![Old Tabby: a glass home screen for old Android tablets](docs/banner.png)

[![Build](https://github.com/dasj04/old-tabby/actions/workflows/build.yml/badge.svg)](https://github.com/dasj04/old-tabby/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/dasj04/old-tabby?color=ffb24a)](https://github.com/dasj04/old-tabby/releases/latest)
![Android 5.0 or newer](https://img.shields.io/badge/Android-5.0%2B-3ddc84)
[![Licence: MIT](https://img.shields.io/badge/licence-MIT-5cc8ff)](LICENSE)

**[Download](https://github.com/dasj04/old-tabby/releases/latest)** ·
**[Install on Windows](#install-with-a-windows-pc)** ·
**[Install on macOS](#install-with-a-mac)** ·
**[Features](#features)** ·
**[Disclaimer](DISCLAIMER.md)**

</div>

## What is Old Tabby?

Old Tabby is a home screen app (a "launcher") that gives old Android tablets a second life. It
replaces the tablet's home screen with a calm glass dashboard: a large clock with the weather, a
calendar, to-dos, timers, a water tracker and the music playing on your phone.

It was built for a 2016 Lenovo TB3-710F with Android 5.0, 1 GB of RAM and a 1024 × 600 screen, so it
is small and light. The whole app is about half a megabyte. It has no adverts, no account and no
tracking.

![Home screen with the clock, calendar, to-do, water and music widgets](docs/home.png)

| | |
|---|---|
| ![Timer, stopwatch and countdown](docs/timers.png) | ![Editing a widget](docs/edit.png) |
| ![Water log](docs/water.png) | ![All apps](docs/apps.png) |
| ![The dock along the bottom](docs/dock.png) | |

## Features

### Widgets

| Widget | What it does |
|---|---|
| **Clock** | Large time with the day, date and temperature. 12 or 24 hour, bold or thin digits, any city, °C or °F. |
| **Calendar** | The month at a glance, with a dot on your countdown dates. |
| **Countdown** | Days left until as many dates as you like, nearest first. |
| **Timer** | Up to 24 hours, with one-tap lengths. Rings even when the screen is off. |
| **Stopwatch** | Start, stop and laps. |
| **To-do** | Add, tick off, edit and clear tasks. |
| **Water** | Fills up as you drink. Set your daily goal and glass size. It starts again each day, keeps a log, and reminds you only when you are behind. |
| **Music** | Album art, track, play/pause, next, previous and a progress bar you can tap to skip, for an Android phone paired over Bluetooth, or for music on the tablet itself. |

### Make it yours

- Move, resize, edit or remove any widget.
- Give each widget its own background colour, opacity and text colour, or use one look everywhere.
- Six built-in wallpapers, or your own photo.
- Up to six pages for widgets and apps.
- A dock for up to six favourite apps, on the left, right or bottom. It can hide itself when not in use.
- A searchable list of all your apps.
- An option to auto-hide the notification bar.

### How to use it

| Do this | To |
|---|---|
| Press and hold a widget | Resize, edit or remove it |
| Press and hold, then drag | Move it |
| Press and hold an empty spot | Add a widget, change the wallpaper or open settings |
| Swipe left or right | Change page |
| Swipe up | See all apps |
| Press and hold an app in the list | Add it to the home screen or dock |
| Swipe in from the dock's edge, or tap its handle | Show the dock when auto-hide is on |
| Tap or slide along the music progress bar | Skip to that point |

## What you need

- An Android tablet with **Android 5.0 or newer**. Old Tabby is landscape only.
- A Windows PC or a Mac, and a USB cable that carries data (some only charge).
- About 10 minutes.

## Before you install: get the tablet ready

You only do this once.

1. On the tablet, open **Settings → About tablet**.
2. Tap **Build number** seven times. It says you are now a developer.
3. Go back to **Settings** and open **Developer options**.
4. Turn on **USB debugging**.

Now follow the steps for your computer.

## Install with a Windows PC

1. **Download the app.** Get [OldTabby.apk](https://github.com/dasj04/old-tabby/releases/latest/download/OldTabby.apk).
2. **Download Google's tool.** Open the [Platform Tools page](https://developer.android.com/tools/releases/platform-tools),
   choose **Windows** and accept the terms.
3. **Unzip it.** In your Downloads folder, right-click the zip file and choose **Extract All**.
4. **Put them together.** Open the extracted folder until you see `adb.exe`. Move `OldTabby.apk` into
   that same folder.
5. **Open a command window there.** Click the address bar at the top of the folder window, type `cmd`
   and press Enter.
6. **Connect the tablet** with the USB cable, then type this and press Enter:

   ```bat
   adb devices
   ```

7. **Look at the tablet.** Tap **OK** or **Allow** when it asks about USB debugging. Run `adb devices`
   again. You should see a number with the word `device` next to it.
8. **Install Old Tabby:**

   ```bat
   adb install -r OldTabby.apk
   ```

   Wait for the word `Success`.
9. **Turn it on.** Press the **Home** button on the tablet, pick **Old Tabby** and choose **Always**.

Nothing in the list at step 7? Windows may need a driver for your tablet. See
[Troubleshooting](docs/TROUBLESHOOTING.md#the-tablet-is-not-in-the-list).

## Install with a Mac

1. **Download the app.** Get [OldTabby.apk](https://github.com/dasj04/old-tabby/releases/latest/download/OldTabby.apk).
2. **Download Google's tool.** Open the [Platform Tools page](https://developer.android.com/tools/releases/platform-tools),
   choose **Mac** and accept the terms.
3. **Unzip it.** In your Downloads folder, double-click the zip file, if it has not opened by itself.
   You get a folder called `platform-tools`.
4. **Put them together.** Drag `OldTabby.apk` into the `platform-tools` folder.
5. **Open Terminal.** Press Command + Space, type `Terminal` and press Return. Then type this and press
   Return:

   ```sh
   cd ~/Downloads/platform-tools
   ```

6. **Connect the tablet** with the USB cable, then run:

   ```sh
   ./adb devices
   ```

7. **Look at the tablet.** Tap **OK** or **Allow** when it asks about USB debugging. Run
   `./adb devices` again. You should see a number with the word `device` next to it.
8. **Install Old Tabby:**

   ```sh
   ./adb install -r OldTabby.apk
   ```

   Wait for the word `Success`.
9. **Turn it on.** Press the **Home** button on the tablet, pick **Old Tabby** and choose **Always**.

A Mac needs no driver. If macOS refuses to open `adb`, see
[Troubleshooting](docs/TROUBLESHOOTING.md#macos-will-not-open-adb).

## After you install

- **Weather:** tap **Set location** on the clock and choose your city.
- **More widgets:** swipe up and tap **+**.
- **Hide the notification bar:** swipe up, tap the gear and turn on **Auto-hide notification bar**.
- **Move or hide the dock:** in the same settings, use **Dock position** and **Auto-hide dock**.
- **Finished?** You can turn **USB debugging** off again.

**To update,** download the new APK and repeat the install steps. Your widgets stay as they are. If you
use Old Tabby Link, update it on the phone too.

**To go back to your old home screen,** open Android's **Settings → Home** and choose it, or uninstall
Old Tabby.

## Show music from your phone

Android 5 cannot receive track names or album art over Bluetooth by itself. A small second app, **Old
Tabby Link**, runs on your phone and sends them. It needs an Android phone (5.0 or newer). It does not
work with iPhones.

1. Pair the phone and the tablet in their Bluetooth settings.
2. On the phone, download [OldTabbyLink.apk](https://github.com/dasj04/old-tabby/releases/latest/download/OldTabbyLink.apk)
   and open it. Android asks you to allow installs from your browser. Allow it.
3. Open **Old Tabby Link** and follow its first three steps.
4. On the tablet, tap the music widget and choose your phone.
5. On Android 12 or newer, go back to **Old Tabby Link** and finish step 4, **Resume with sound**. Without
   it, music you resume from the tablet may play with no sound.

Only track details and button presses travel over this link. The sound keeps playing wherever the phone
plays it.

## Good to know

Version 1.1.0 was tested on a virtual Android 5 tablet with the same screen size as the Lenovo, where it
used about 25 MB of memory. These still need checking on real devices:

- how smoothly it runs on the tablet
- the Bluetooth link between a phone and a tablet
- live weather on Android 5.0
- building with Gradle or Android Studio (the `tools/build.sh` script works)

Tried it? [Tell us how it went](https://github.com/dasj04/old-tabby/issues/new/choose), good or bad.

## Privacy

- No account, adverts, analytics or tracking.
- The tablet contacts one online service, [Open-Meteo](https://open-meteo.com/). It gets the place names
  you search for and the approximate position of the city you pick.
- Your tasks, dates and water log are stored on the tablet. If Android's own backup is turned on, it may
  include them, as it does for other apps.
- Notification access is optional. Android requires it before an app can see what is playing. Neither
  app reads your notifications.

<details>
<summary>What each permission is for</summary>

| Permission | Why |
|---|---|
| Internet | Weather and city search |
| Bluetooth | Music from a paired phone |
| Run at startup, exact alarms, notifications, vibrate | Timer and water reminders |
| Request uninstall | The Uninstall item in the app menu. Android still asks you first. |
| Notification access (optional) | Seeing what is playing |
| Companion device (phone app, optional) | Resuming paused music with sound |

</details>

## Build it yourself

You need a JDK (11 or newer) and the Android SDK, with `ANDROID_HOME` set. On Windows, use Git Bash or
WSL.

```sh
git clone https://github.com/dasj04/old-tabby.git
cd old-tabby
sdkmanager "platforms;android-35" "build-tools;35.0.0"
bash tools/build.sh     # makes out/OldTabby.apk and out/OldTabbyLink.apk
bash tools/test.sh      # checks that need no device
bash tools/install.sh   # installs on the connected tablet
```

The first build creates a signing key in `keystore/`, which git ignores. **Keep a private copy and never
upload it.** Android only installs an update over the old version when both are signed with the same key.

| Folder | What it holds |
|---|---|
| `launcher/` | The tablet app |
| `companion/` | The phone app, Old Tabby Link |
| `shared/` | The Bluetooth message format and media reading both use |
| `tools/` | Build, install, test and asset scripts |
| `docs/` | Screenshots and troubleshooting |
| `licenses/` | Licence texts for the font, icons and Gradle wrapper |

It is plain Java with no libraries. Android 5 has no live blur, so the wallpaper is blurred once and each
panel draws its own window onto that copy. Widgets draw on a single canvas, and one shared timer updates
them only as often as needed.

Want to change something? See [CONTRIBUTING.md](CONTRIBUTING.md). Past versions are in
[CHANGELOG.md](CHANGELOG.md).

## Disclaimer

Old Tabby is free and comes with no warranty. You install it at your own risk. It is an independent
project, not made or endorsed by Lenovo, Google or anyone else. Please read the full
[disclaimer](DISCLAIMER.md).

## Licence and credits

The code, wallpapers and app icons are under the [MIT licence](LICENSE).

- Typeface: [Inter](https://rsms.me/inter/), SIL Open Font Licence 1.1
- Icons: [Lucide](https://lucide.dev/), ISC and MIT
- Weather and place search: [Open-Meteo](https://open-meteo.com/), CC BY 4.0. The free service is for
  **non-commercial use only**.

Details are in [THIRD_PARTY.md](THIRD_PARTY.md).
