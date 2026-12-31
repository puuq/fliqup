<div align="center">

<img src="docs/banner.svg" width="100%" alt="Fliqup — Sort your camera roll one swipe at a time.">

[![Download APK](https://img.shields.io/badge/Download%20APK-86F5CB?style=for-the-badge&logo=android&logoColor=14131D)](https://github.com/puuq/fliqup/releases/latest/download/Fliqup.apk)
[![Android 11+](https://img.shields.io/badge/Android-11%2B-B4A4FF?style=for-the-badge)](https://github.com/puuq/fliqup/releases)
[![License MIT](https://img.shields.io/badge/License-MIT-FFA4AD?style=for-the-badge)](LICENSE)

**Free and open source · Works offline · No ads, subscriptions or accounts**

</div>

Fliqup shows you one photo at a time, newest first. Swipe **right to keep** it or **left to set it aside**. Nothing moves to trash until you review your picks and confirm with Android.

| Start sorting | Swipe right to keep | Review before trashing |
| :---: | :---: | :---: |
| <img src="docs/sort.png" width="260" alt="Golden retriever by a mountain lake with Trash, Keep, Undo and Review controls"> | <img src="docs/swipe.png" width="260" alt="Swiping the dog photo right reveals a mint Keep label and the next photo"> | <img src="docs/grid.png" width="260" alt="Six travel photos awaiting review"> |

*Captured on Android 13 with AI-generated sample photos.*

## Get Fliqup

1. On your Android 11 or newer device, **[download Fliqup.apk](https://github.com/puuq/fliqup/releases/latest/download/Fliqup.apk)**.
2. Open the download and tap **Install**. If Android asks, allow your browser or file manager to install apps from this source. You can turn that permission off afterward.
3. Open Fliqup and grant photo access. On Android 14 and newer, you can start with a few selected photos.

[Release notes and checksums](https://github.com/puuq/fliqup/releases) · [Report a bug](https://github.com/puuq/fliqup/issues)

## Changed your mind?

- **Undo** steps back through your current batch. The buttons work just like swipes.
- **Review** opens your pending photos. Tap any thumbnail to keep it. Review opens automatically at 100 pending photos or when you reach the end.
- **Move to trash** opens Android’s confirmation dialog. Cancel to return to review. Fliqup never requests permanent deletion. Recovery options and retention depend on your device and gallery.

## What stays on your phone

Fliqup reads local images through Android’s MediaStore. It has no internet permission, analytics or third-party libraries. It saves identifiers for kept photos locally so you can pick up where you left off. Choose **Sort kept photos again** at the end to reset that history.

Pending trash selections live in memory. If Android closes the process before confirmation, those photos remain in your library and can appear again.

## Build from source

You’ll need JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Bash and zip. Set `JAVA_HOME` and `ANDROID_HOME` to your JDK and SDK directories.

```sh
git clone https://github.com/puuq/fliqup.git
cd fliqup
./build.sh
adb install -r build/Fliqup-debug.apk
```

The build script runs the sorting tests, compiles the app and verifies the APK signature. Local builds use a generated debug key. Android requires matching signatures for updates, so a local build cannot update an official release in place.

For a signed build, set `FLIQUP_KEYSTORE` and `FLIQUP_PASSWORD_FILE` to paths outside the repository before running the script. The output is `build/Fliqup.apk`.

## Contributing

Issues and pull requests are welcome. For bugs, include your device model, Android version and steps to reproduce. Please use sample images in screenshots to protect your privacy.

[MIT licensed](LICENSE) · Made by Quup Studios
