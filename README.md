<p align="center"><a href="https://ferhas.github.io/bandlite/"><img src="docs/img/social.png" alt="BandLite, a simple open source app for Huawei Band" width="100%"></a></p>

**English** · [中文](README.zh-CN.md) · [日本語](README.ja.md)

# BandLite

BandLite is an open source Android app for Huawei Band and Honor Band. It shows heart rate, sleep and steps in very large type, and leaves everything else out. It needs no Huawei account and has no ads and no internet permission.

[Website](https://ferhas.github.io/bandlite/) · [Download](https://github.com/ferhas/bandlite/releases) · [Report a problem](https://github.com/ferhas/bandlite/issues)


<p align="center">
  <img src="docs/img/en-today.webp" width="31%" alt="Today screen: a 24-hour dial with heart rate and sleep">
  <img src="docs/img/en-details.webp" width="31%" alt="Sleep stages and steps in large numbers">
  <img src="docs/img/en-trends.webp" width="31%" alt="Trends screen: heart rate over 7 days">
</p>

## What it does

- **Today:** a 24-hour dial with your heart rate around the edge, your sleep as an arc and the latest reading in the centre. Sleep stages and steps are below it.
- **Trends:** averages, highs and lows for the last 7 or 30 days.
- **Settings:** step goal, auto sync, sleep tracking, raise to wake and all-day heart rate.
- **Backup:** export everything to a zip file, or import a backup made by Gadgetbridge.
- **Easy to read:** key numbers are very large, the layout holds at double system font size, and charts have TalkBack descriptions. Dark and light themes are included.
- **Languages:** English, Chinese and Japanese.

It does not do call or message notifications, weather, GPS or cloud sync.

## Privacy

Your data is stored only on your phone. The app does not request Android's internet permission, so it cannot send anything over the network. You can check this in [the manifest](app/src/main/AndroidManifest.xml).

## Supported bands

The Bluetooth code comes unchanged from Gadgetbridge 2026.11.1. It recognises these models:

- **Huawei Band:** 2 Pro, 3 Pro, 4 Pro, 6, 7, 8, 9, 10, 11, 11 Pro
- **Honor Band:** 3, 4, 5, 6, 7, 9, 10

BandLite is tested on a Huawei Band 8. If you use another model, please [tell us how it works](https://github.com/ferhas/bandlite/issues). Some other Gadgetbridge devices may also connect, but the band switches in Settings are made for Huawei and Honor. Samsung Galaxy Fit and Galaxy Watch are not supported.

## Install

1. Download the APK from [Releases](https://github.com/ferhas/bandlite/releases) and open it on your phone. Android 6.0 or later is required.
2. Allow Bluetooth.
3. Connect your band:
   - **Coming from Gadgetbridge:** export a backup there, import it in BandLite, then stop Gadgetbridge. Only one app can hold the band at a time.
   - **First time:** tap **Find band** and follow the steps. A band paired with Huawei Health has to be released there first. See the [Gadgetbridge notes for Huawei and Honor](https://gadgetbridge.org/gadgets/wearables/huawei-honor/).

## Large watch face

<img src="docs/img/watchface.png" width="150" align="right" alt="Watch face with a very large yellow heart rate and a small clock">

[BigHeart.hwt](watchface/BigHeart.hwt) is a matching watch face for the **Huawei Band 8**, with a very large heart rate and a small clock. Install it with Gadgetbridge: connect the band there, open the `.hwt` file with Gadgetbridge and tap **Install**. BandLite has no watch face installer of its own. The file is made for the Band 8's 194 × 368 screen, so do not install it on other models.

To change it, edit [build_face.py](watchface/build_face.py) and run it. It needs Python with Pillow, and Windows for the Bahnschrift font.

## Build

You need JDK 21 and the Android SDK.

```sh
git clone https://github.com/ferhas/bandlite.git
cd bandlite
./gradlew :app:assembleMainlineDebug
./gradlew :app:testMainlineDebugUnitTest --tests '*lite*'
```

On Windows, keep the project in a path with only ASCII characters. See [AGENTS.md](AGENTS.md) for the code layout and release signing.

## Credits and licence

BandLite is a modified version of [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge), whose [contributors](CONTRIBUTORS.rst) did the hard work of talking to these bands. The first commit in this repository is the unmodified Gadgetbridge source, so `git diff` shows every change. If you want more features or devices, use Gadgetbridge itself, and consider [supporting it](https://liberapay.com/Gadgetbridge/donate). Please report BandLite problems here, not to the Gadgetbridge team.

Licensed under [AGPL-3.0](LICENSE). Artwork licences are in [LICENSE.artwork](LICENSE.artwork). The watch face format follows [Hammerbird](https://github.com/dotMavriQ/hammerbird) (MIT). The number font is Barlow, under the [SIL Open Font License](app/src/mainline/assets/licenses/Barlow-OFL.txt).

BandLite is an independent project, not made or endorsed by Huawei, Honor or the Gadgetbridge team. Their names are used only to say which bands the app is for. It is not a medical device.
