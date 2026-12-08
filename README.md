# Distance Tracker

An Android app that counts your travel distance between Start and Stop, with the bike and walking distance split. The live speed, today's trips, routes with traffic alerts, and WhatsApp updates are on separate screens.

## Install

1. On your phone, open [DistanceTracker-4.3.apk](https://github.com/prodevsaqib/distance-calculator/raw/main/apk/DistanceTracker-4.3.apk) to download it. Every version is kept in the [apk folder](https://github.com/prodevsaqib/distance-calculator/tree/main/apk).
2. Open the file. If Android asks, allow installing apps from your browser or file manager.
3. If Play Protect warns you, tap **More details**, then **Install anyway**. The app isn't from the Play Store, so this warning is expected.

New versions install over the old one, and your trips stay saved. From version 4.3 on, the app tells you when a new version is out: tap **Update** on the banner, then Install.

## Publishing a new version

Build the APK, put it in `apk/` as `DistanceTracker-<version>.apk`, and update `version.json` with the new `versionCode`, `versionName` and `url`. The app compares `versionCode` with its own.

## Keep it counting with the screen off

- When you press Start, choose **Allow** in the battery popup.
- In Settings, tap **Open auto-start settings** and turn Distance Tracker on.
- In recent apps, lock Distance Tracker so it isn't cleared.

## Build

You need JDK 17 and the Android SDK (platform 35). Then run:

```
gradlew assembleRelease
```
