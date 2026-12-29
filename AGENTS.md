# BandLite

A simplified front end on top of Gadgetbridge 2026.11.1. The Bluetooth and device code is upstream's; only the main screen is replaced. The first commit is the unmodified upstream source, so `git diff <first commit>` lists every change.

## Layout

- `app/src/mainline/`: everything BandLite adds. `lite/LiteActivity.kt` is the whole interface, `LiteCharts.kt` draws the charts, `HealthData.kt` reads and summarises the database. The manifest there also removes unused permissions and entry points.
- `app/src/testMainline/`: tests for `HealthData`.
- Changed upstream files: `app/build.gradle`, `AbstractGBActivity.java` (caps font scale), `ControlCenterv2.java` (forwards to the new screen), `FileUtils.java` (recognises its own backups).
- `watchface/`: the large heart rate face for Huawei Band 8 and the script that builds it.
- `docs/`: the website, served by GitHub Pages. The HTML is generated: edit `tools/site/build.py`, then run it. `docs/upstream/` holds Gadgetbridge's own documents.
- `tools/seed_demo.py`: fills a debug database with invented data for screenshots. Never use real health data in screenshots or tests.

## Rules

- Interface text lives in `lite_strings.xml` for English (`values`), Chinese (`values-zh`) and Japanese (`values-ja`). Change all three together, and the three READMEs too.
- The app must not gain the internet permission. The privacy statements depend on it.
- Keep the application ID `com.bandlite.app` and the signing key, or existing users cannot upgrade.
- Do not put "Huawei" in the app name. It is another company's trademark.
- Android build tools on Windows fail in paths with non-ASCII characters. Build through an ASCII path, for example a directory junction.

## Release signing

Set `BANDLITE_SIGNING` to the full path of a properties file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. `storeFile` is relative to that file. Without the variable, release builds are signed with the debug key. Never commit the key.
