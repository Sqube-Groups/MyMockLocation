# Mock Location 1.1: test report

26 December 2026. Only what was really run is marked PASS or FAIL.

| Test | Result | Notes |
|---|---|---|
| Unit tests | PASS | Trip and Schedule tests |
| Lint (code check) | PASS | release.py |
| Release bundle and APK build, signature, 16 KB alignment | PASS | release.py |
| Opens, and closes with Back | PASS | Android 16 emulator, 16 KB pages |
| Set one place | PASS | GPS, network and fused all reported the exact point |
| Search and address lookup | PASS | Cubbon Park, Lalbagh, Bangalore Palace |
| Trip along roads at 20 km/h | PASS | speed and direction reported by Android |
| Joystick moves the location | PASS | Android reported the new position |
| Schedule starts with the app closed | PASS | within 2 s of its time, with "Alarms and reminders" allowed |
| Schedule without "Alarms and reminders" | PASS | started 47 s late; the app explains this |
| Pin keeps its coordinates when the panel changes | PASS | was a bug, fixed in this version |
| Dark mode, 150% text | PASS | the main button cut off its label; fixed |
| Sideways phone | PASS | the app stays upright on phones |
| Offline: map seen before, set a place | PASS | flight mode |
| Install over the previous test build | PASS | schedules were kept |
| About, privacy and licences | PASS | all pages opened |
| Location permission refused in the system dialog | PASS | the app keeps working and asks again when needed |
| Trip or schedule running for hours | NOT RUN |  |
| Release APK on a real phone | NOT RUN | the emulator used the test build, because the release has ARM code only. **Do this before internal testing.** |
| Tablets, foldables, small phones | NOT RUN |  |
| Android 8 to 15 | NOT RUN | only Android 16 was used |
| Update from the older GitHub version | NOT APPLICABLE | the app ID and key are new, so both can be installed |

## Memory

138 MB (total PSS) with the map open, in the test build, measured once with `dumpsys meminfo` on the emulator. Google measures its own figures on real phones, so treat this as a rough guide.

## Payments

Payments are left out of this version. The payment code is kept for later. With payments turned on, its 16 unit tests passed on 26 December 2026. No real payment was made.

## Still to do by people

- Do the one-time setup using only what the app tells you
- Search a place in your city and set it; check it in a map app
- Make a 5 km trip along roads at 40 km/h, with a 1-minute stop
- Move with the joystick, with your finger held and let go
- Make a schedule 3 minutes ahead, close the app and lock the phone
- Tap Stop and check that your real location comes back
- Turn off internet and use a saved place
- Restart the phone with a daily schedule on
