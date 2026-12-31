# Contributing to Fliqup

Keep sorting fast, private and reversible. A swipe must never delete a photo. Android handles the final request to move photos to trash.

## Run locally

Use Bash, zip, JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` to the JDK and SDK directories. Install platform tools for `adb`.

```sh
git clone https://github.com/puuq/fliqup.git
cd fliqup
./build.sh
adb install -r build/Fliqup-debug.apk
```

The script runs [DeckTest](tests/DeckTest.java) with assertions enabled, compiles the app, signs a debug APK and verifies its signature. Use a spare device or emulator for local builds. Android prevents a debug key from updating a release installation.

## Where to work

| File | Responsibility |
| --- | --- |
| [Deck.java](src/Deck.java) | Keep, queue, restore and undo decisions |
| [PreviewSize.java](src/PreviewSize.java) | Fit original images to the swipe card and limit decode size |
| [MainActivity.java](src/MainActivity.java) | Photo access, thumbnail loading, swipe gestures, review and Android trash requests |
| [res/drawable](res/drawable) | Launcher artwork and action icons |
| [AndroidManifest.xml](AndroidManifest.xml) | Permissions, supported Android versions and app version |

## Before opening a pull request

Run `./build.sh`, describe how you tested your change and include before-and-after screenshots for UI changes. Use sample images only.

For a sorting change, try this on Android 11 or newer with four disposable photos.

1. Keep one photo, queue another, then undo. Check that the same photo returns.
2. Queue two photos. Open Review and tap **Restore** on one. The count should drop to one.
3. Cancel the Android trash prompt. Both photos should still be in the gallery.
4. Confirm the request for the remaining photo. Check that only that photo moved to trash.
5. Restore the entire pending selection in another batch. The app should leave Review without a trash request.

On Android 14 or newer, repeat with limited photo access. Check that only selected photos appear.

## Signing a release

Set `FLIQUP_KEYSTORE` and `FLIQUP_PASSWORD_FILE` to paths outside the checkout, then run `./build.sh`. The release output is `build/Fliqup.apk`. Keep signing material private. The public workflow uses only a temporary debug key.
