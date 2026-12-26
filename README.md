# Mock Location

An Android app for setting your phone's location, for testing apps that use GPS. No ads, no accounts, no API keys. Optional support payments go through Google Play. They unlock nothing except a small badge.

## Download

**[Download the APK](https://github.com/Sqube-Groups/MyMockLocation/raw/main/apk/MockLocation-1.0.apk)** (version 1.0, 25 MB, Android 8.0 or later)

## Screenshots

| Search | Draw a route | Choose a stop time | Stops | Schedule |
|---|---|---|---|---|
| ![Search results for Cubbon Park](docs/search.png) | ![A route drawn through Cubbon Park with a stop](docs/travel.png) | ![List of waiting times for a stop](docs/stop-time.png) | ![List of stops with a 10 minute wait](docs/stops.png) | ![New schedule form for a trip](docs/schedule.png) |

## What it does

- **One place:** search, paste coordinates or a Google Maps link, or move the map under the pin, then set your location there.
- **Travel:** move between points at 1–200 km/h along real roads, in a straight line, or along a route you draw. Add stops with a waiting time or a time to leave.
- **Joystick:** walk or drive by hand.
- **Schedule:** be at a place or start a trip at a chosen time, once or on repeating days, with the app closed.
- **Saved places and history:** name, edit and delete them.
- **Maps:** detailed, satellite and dark.

The location goes to Android's GPS, network and fused providers and to Google Play services. Android marks it as a mock location, so some apps can detect and refuse it.

## Install

Android 8.0 or later (64-bit or 32-bit ARM).

1. Download the APK from [Releases](../../releases) and install it.
2. Turn on Developer options: in **Settings > About phone**, tap **Build number** seven times.
3. In **Developer options > Select mock location app**, choose **Mock Location**.
4. Open the app, and allow location and background use when asked.

## Build

Needs JDK 17 and the Android SDK (platform 36, build tools 36.0.0).

```sh
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testReleaseUnitTest    # add -Dlive=true to also check the routing service
```

If Gradle cannot find JDK 17, set `org.gradle.java.installations.paths` in `~/.gradle/gradle.properties`.

`python3 release.py` runs the tests and checks, then writes the signed bundle for Google Play and an APK to `play-store/artifacts`. It never uploads anything.

The signing key and its password stay outside the project, in `~/.android/mock-location-signing`. Back them up and never share them: updates need the same key.

From version 1.1 the app has a new ID and signing key, so it installs next to version 1.0. Saved places do not move over.

## Code

All in `app/src/main/java/com/sqube/mocklocation/`:

| File | Purpose |
|---|---|
| `MapActivity` | Main screen: map, search, travel planning, saved places |
| `MockService` | Foreground service that sends the location to Android and Google |
| `Trip`, `Walker` | Routes, stops, and progress along them |
| `Schedule`, `ScheduleReceiver`, `ScheduleSheet` | Scheduling, alarms, and its screens |
| `Search`, `Place`, `Http` | Place search, Maps links, stored places |
| `JoystickView`, `DrawView` | Touch controls |
| `About`, `Support` | Privacy, licences, and optional support payment |

`MainActivity`, `Journal`, `activity_main.xml` and the `AndroidManifest.xml` in the top folder are an early prototype and are not part of the build.

## Online services

Free public services, each with its own usage terms. Check them before publishing the app.

- Map: [OpenFreeMap](https://openfreemap.org), data © OpenStreetMap contributors
- Satellite: Esri World Imagery
- Search: [Photon](https://photon.komoot.io) and Android's geocoder
- Routes: [routing.openstreetmap.de](https://routing.openstreetmap.de)

## Contributors

- [Shreenidhi HD](https://github.com/ShreenidhiHD)
