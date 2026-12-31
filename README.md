<div align="center">

<img src="docs/banner.svg" width="100%" alt="Fliqup — Sort your camera roll one swipe at a time.">

[![Download APK](https://img.shields.io/badge/Download_APK-86F5CB?style=for-the-badge&logo=android&logoColor=101116)](https://github.com/puuq/fliqup/releases/latest/download/Fliqup.apk)
[![Latest release](https://img.shields.io/github/v/release/puuq/fliqup?style=for-the-badge&label=Release&color=B4A4FF)](https://github.com/puuq/fliqup/releases/latest)
[![License MIT](https://img.shields.io/badge/License-MIT-FFA4AD?style=for-the-badge)](LICENSE)

**Android 11+ · Free and open source · No ads, accounts or internet permission**

[Install](#install-or-update)　 · 　[How it works](#how-it-works)　 · 　[Privacy](#privacy)　 · 　[Contribute](CONTRIBUTING.md)

</div>

Swipe **right to keep** a photo or **left to review** it later. You get one last look at every photo before Android asks to move it to trash.

<p align="center">
  <img src="docs/sort.png" width="31%" alt="Sorting a photo with the Undo, Trash and Keep controls">
  &nbsp;
  <img src="docs/swipe.png" width="31%" alt="Swipe right to keep the dog photo and reveal the next photo">
  &nbsp;
  <img src="docs/grid.png" width="31%" alt="Review grid with a Restore action under each of six photos">
</p>

<p align="center"><sub>Fliqup on Android 13 with AI-generated sample photos</sub></p>

## Install or update

1. On your phone, [download Fliqup.apk](https://github.com/puuq/fliqup/releases/latest/download/Fliqup.apk).
2. Open the file and tap **Install** or **Update**. If Android asks, allow installs from your browser or file manager. You can turn that permission off afterward.
3. Choose which photos Fliqup can see. On Android 14 and newer, you can start with a small selection.

Already using Fliqup? Install the new APK over your existing copy to keep your sorting history.

<details>
<summary>Verify the download</summary>

Download the APK and its SHA-256 file from the [latest release](https://github.com/puuq/fliqup/releases/latest). In the folder containing both files, run the following on macOS or Linux with shasum installed.

```sh
shasum -a 256 -c Fliqup.apk.sha256
```

The expected result is `Fliqup.apk: OK`. To check the signing certificate with Android SDK Build Tools, run `apksigner verify --print-certs Fliqup.apk`. The release certificate SHA-256 fingerprint is `700cb335181013bf3a9c8af3c3c9c8c723ebdbd78c38ec7565a2d4d3a046e0bb`.

</details>

## How it works

| Action | What happens |
| --- | --- |
| **Swipe right** or tap **Keep** | The photo stays in your gallery. Fliqup skips it next time. |
| **Swipe left** or tap **Trash** | The photo joins the review grid. It stays in your gallery for now. |
| **Undo** | Bring back the last photo in this batch. |
| **Review** | See all pending photos. Review also opens at 100 queued photos or the end of the deck. |
| **Restore** | Tap the arrow or anywhere on a photo to keep it and remove it from the queue. |
| **Move to trash** | Android asks for confirmation. Cancel to return to Review. |

**Already confirmed?** Open your gallery’s Trash or Recently Deleted folder to recover a photo. Availability and retention depend on your device. Fliqup never requests permanent deletion.

<details>
<summary>Why does a photo sometimes sharpen after it appears?</summary>

Fliqup can show a quick preview while it loads a sharper copy from the original in the background. The next photo loads ahead of your swipe. Small originals and photos Android can only provide as thumbnails may still look soft. Review uses smaller thumbnails to keep the grid lightweight.

</details>

## Privacy

Fliqup reads photos through Android’s MediaStore and keeps previews in memory. There are no analytics or third-party libraries. The app saves identifiers for kept photos on your phone. Choose **Sort kept photos again** at the end to clear that history.

The review queue exists only in memory. If Android closes the app process before confirmation, those photos stay in your gallery and may appear again.

## Development

[![Android build and tests](https://github.com/puuq/fliqup/actions/workflows/android.yml/badge.svg)](https://github.com/puuq/fliqup/actions/workflows/android.yml)

Fliqup uses Java and the Android SDK. With JDK 17 and Android 35 configured, run `./build.sh` to test the sorting logic and create a signed debug APK.

[Build and test locally](CONTRIBUTING.md) · [Report a bug](https://github.com/puuq/fliqup/issues/new?template=bug.md) · [MIT license](LICENSE)

Made by Quup Studios
