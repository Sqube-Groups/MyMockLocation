# Mock Location: repository audit

26 December 2026

| Item | Before | Now |
|---|---|---|
| Application ID | com.mocklocation | com.sqube.mocklocation (your decision) |
| Version | 1.0 (1) | 1.1 (2) |
| Minimum / target / compile SDK | 26 / 35 / 35 | 26 / 36 / 36 |
| Language | Java 17 | Java 17 |
| Build | Android Gradle Plugin 8.9.1, Gradle 8.11.1 | Android Gradle Plugin 8.13.2, Gradle 8.14.3 |
| Release signing | debug key | own key, 4096-bit RSA |
| Shrinking (R8) | on | on |

- **Features:** One place, travel with stops, drawn routes, joystick, schedules, saved places, history, three maps
- **Background work:** MockService (foreground, location and special use)
- **Storage:** App-private settings: saved places, recent searches, schedules, last mocked place, map view
- **Sign-in, server of our own, ads, analytics:** none
- **Libraries:** AndroidX, Material Components 1.12, MapLibre 11.13.5 (native code), Google location 21.3, Google Billing 9.2.1

## Permissions

| Permission | Why |
|---|---|
| INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE | maps, search, roads; the Wi-Fi one comes from the map library |
| ACCESS_FINE/COARSE_LOCATION | show the user's real position |
| ACCESS_MOCK_LOCATION | lists the app under "Select mock location app" |
| FOREGROUND_SERVICE, _LOCATION, _SPECIAL_USE | keep the chosen location on |
| POST_NOTIFICATIONS | show that it is on, with a Stop button |
| SCHEDULE_EXACT_ALARM | start schedules on time; the user turns it on |
| RECEIVE_BOOT_COMPLETED | keep schedules after a restart |
| WAKE_LOCK | keep moving with the screen off |
| BILLING | optional support page |

## Online services

| Service | For | What it receives |
|---|---|---|
| OpenFreeMap | map tiles | map area, IP address |
| Esri World Imagery | satellite map, if chosen | map area, IP address |
| Photon (komoot) | search | typed words, map position rounded to 2 decimals (about 1 km) |
| routing.openstreetmap.de (FOSSGIS) | roads | start and end of the route |
| Android geocoder | addresses | map point or typed address |
| Google Play services | phone location | under the phone's own settings |
| Google Play Billing | optional support page | payment, handled by Google |

## Problems found and fixed

| Problem | Severity | Fix |
|---|---|---|
| Release was signed with the shared debug key | High | New upload key, kept outside the project |
| USE_EXACT_ALARM is only allowed for alarm and calendar apps | High | Replaced by SCHEDULE_EXACT_ALARM, which the user turns on |
| Asked directly to skip battery saving, which Google Play restricts | Medium | Permission removed; the app opens its own settings page instead |
| Targeted Android 15 | High | Targets Android 16 (API 36) |
| No privacy text in the app | High | About page with the full policy |
| Unencrypted traffic was not forbidden in writing | Low | usesCleartextTraffic="false" |
| Everyday log lines in the release | Low | Removed by R8 |
| No About page or open-source licences | Low | Added |

## Left as it is

- People who have the old app keep it as a separate app, because the ID changed. Their saved data does not move over.
- `MainActivity`, `Journal` and the `AndroidManifest.xml` in the top folder are an old prototype. They are not in the build and can be deleted.
- Newer major versions of some libraries exist. They were left out because they bring changes without fixing a known problem here.
