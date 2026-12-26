# Mock Location 1.1: test report

26 December 2026. Only what was really run is marked PASS or FAIL.

| Test | Result | Notes |
|---|---|---|
| Unit tests | PASS | Trip, Schedule and Support tests |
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
| About, privacy, licences button, Support page | PASS | all four pages opened |
| Location permission refused in the system dialog | PASS | the app keeps working and asks again when needed |
| Trip or schedule running for hours | NOT RUN |  |
| Release APK on a real phone | NOT RUN | the emulator used the test build, because the release has ARM code only. **Do this before internal testing.** |
| Tablets, foldables, small phones | NOT RUN |  |
| Android 8 to 15 | NOT RUN | only Android 16 was used |
| Update from the older GitHub version | NOT APPLICABLE | the app ID and key are new, so both can be installed |

## Memory

138 MB (total PSS) with the map open, in the test build, measured once with `dumpsys meminfo` on the emulator. Google measures its own figures on real phones, so treat this as a rough guide.

## Payments

| Case | Result | How |
|---|---|---|
| Successful payment | PASS | unit test with a pretend Google Play |
| Cancelled | PASS | unit test with a pretend Google Play |
| Waiting for the bank, then approved | PASS | unit test with a pretend Google Play |
| Waiting, then declined | PASS | unit test with a pretend Google Play |
| Failed | PASS | unit test with a pretend Google Play |
| Same amount paid again | PASS | unit test with a pretend Google Play |
| Network lost while finishing | PASS | unit test with a pretend Google Play |
| App closed during payment | PASS | unit test with a pretend Google Play |
| Same payment reported twice | PASS | unit test with a pretend Google Play |
| Refunded before it was finished | PASS | unit test with a pretend Google Play |
| Fake or foreign payment | PASS | unit test with a pretend Google Play |
| Google Play missing, or no products | PASS | unit test with a pretend Google Play |
| Support page without products | PASS | emulator |
| Real test purchases of all four amounts | PENDING | needs products and a licence tester |
| Refund after the payment was finished | PENDING | the badge stays, see SECURITY_AUDIT.md |

## Still to do by people

- Do the one-time setup using only what the app tells you
- Search a place in your city and set it; check it in a map app
- Make a 5 km trip along roads at 40 km/h, with a 1-minute stop
- Move with the joystick, with your finger held and let go
- Make a schedule 3 minutes ahead, close the app and lock the phone
- Tap Stop and check that your real location comes back
- Turn off internet and use a saved place
- Restart the phone with a daily schedule on
