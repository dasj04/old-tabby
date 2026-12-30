# Troubleshooting

On a Mac, type `./adb` wherever this page says `adb`.

## The tablet is not in the list

`adb devices` shows nothing under "List of devices attached".

1. Try another USB cable. Many cables only charge.
2. Plug the cable straight into the computer, not a hub.
3. Check that **USB debugging** is still on.
4. Run `adb kill-server`, then `adb devices`.
5. **Windows only:** install the USB driver from your tablet's maker. Google keeps a
   [list of driver pages](https://developer.android.com/studio/run/oem-usb). Then unplug the tablet and
   plug it in again.

## It says "unauthorized"

Unlock the tablet and look for the question about USB debugging. Tap **OK** or **Allow**. If no question
appears, unplug the cable and plug it in again.

## "adb is not recognized" or "command not found"

The command window is open in the wrong folder.

- **Windows:** open the folder that holds `adb.exe`, click its address bar, type `cmd` and press Enter.
  If the window says PowerShell, type `.\adb` instead of `adb`.
- **Mac:** run `cd ~/Downloads/platform-tools` first, and type `./adb`, with the dot and slash.

## macOS will not open adb

Open **System Settings → Privacy & Security**, scroll down to the message about `adb` and choose **Allow
Anyway**. Then run the command again. Only do this if you downloaded it from Google's own page.

## "No such file" when installing

`OldTabby.apk` is not in the same folder as `adb`. Move it there. If your browser named it
`OldTabby (1).apk`, rename it to `OldTabby.apk`.

## INSTALL_FAILED_UPDATE_INCOMPATIBLE

A version signed with a different key is already installed, for example one you built yourself. Uninstall
it first. This also deletes its widgets and lists.

```sh
adb uninstall io.github.oldtabby.launcher
```

## INSTALL_FAILED_OLDER_SDK

The tablet has a version of Android older than 5.0. Old Tabby cannot run on it.

## The Home button still opens the old home screen

Open Android's **Settings → Home** and choose Old Tabby. You can also swipe up in Old Tabby, tap the gear
and choose **Set as home screen**.

## The weather does not load

- Check that the tablet is on Wi-Fi.
- Check that its date and time are right. A wrong date blocks secure connections.

## The music widget cannot reach the phone

1. Check that Bluetooth is on and that the two devices are paired.
2. Open Old Tabby Link on the phone. Its Bluetooth and notification access steps should be done.
3. If the notification access switch is greyed out, open the app's **App info**, tap the menu at the top
   right, choose **Allow restricted settings** and try again.
4. Play something on the phone, then tap the music widget and choose the phone again.

## Music resumes but there is no sound

The track moves on, but the phone stays silent until you open the music app. Newer Android versions do
this to music that a background app starts.

1. Update Old Tabby Link on the phone to 1.1.0 or newer.
2. On the tablet, check that the music widget is connected to the phone.
3. Open Old Tabby Link on the phone and finish step 4, **Resume with sound**. Allow the tablet when Android
   asks.
4. Pause the music on the phone, wait a minute, then resume it from the tablet.

Still silent? Allow background use for the music app as well: open its **App info**, then **Battery**, and
choose **Unrestricted**.

## Tapping the music progress bar does nothing

The bar has a round handle when you can skip. If it has none, either the music app does not allow it, as
with live radio, or Old Tabby Link on the phone is older than 1.1.0.

## Remove Old Tabby

Uninstall it in Android's **Settings → Apps**, or run:

```sh
adb uninstall io.github.oldtabby.launcher
```

The tablet goes back to its old home screen.

## Still stuck?

[Open an issue](https://github.com/dasj04/old-tabby/issues/new/choose) with your tablet's model, its
Android version and the exact message you see.
