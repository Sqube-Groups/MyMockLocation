# Mock Location: Google Play policies

Checked on 26 December 2026 against Google's pages. PASS is our own reading. Only Google's review can approve the app.

| Policy | Status | Notes |
|---|---|---|
| Target API | PASS | [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878) |
| Payments | PASS | Only Google Play Billing. No other payment links. Called optional support, not a donation. [Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738) |
| Privacy policy | PENDING | In the app and ready for https://sqube.in/privacy/mock-location/ |
| User data | PASS | matches DATA_SAFETY_DECLARATION.md |
| Ads | NOT APPLICABLE | none |
| Accounts and account deletion | NOT APPLICABLE | no accounts |
| Families | NOT APPLICABLE | if you choose ages 13 and over |
| Intellectual property | PASS | own icons; map credits shown on the map and in About; library licences in About |
| Health, finance, news, government, AI content | NOT APPLICABLE | none |
| Foreground services | PENDING | form and video needed. [Foreground services](https://support.google.com/googleplay/android-developer/answer/13392821) |
| Exact alarms | PASS | Uses the permission the user turns on. [Permissions policy](https://support.google.com/googleplay/android-developer/answer/9888170) |
| Battery saving | PASS | no direct request any more |
| Device and network abuse, deceptive behaviour | PENDING | Google decides. The app uses the official Android feature, stays marked as mock, and says so. |

## Risks

| Risk | What can happen | What to do |
|---|---|---|
| High | Google may question a location-changing app under Device and Network Abuse or Deceptive Behavior. Similar apps are on Google Play, but that is no guarantee. | The listing presents it as a testing tool, says apps can detect it, and claims no bypass. Never advertise it for games, attendance, delivery or dating apps. |
| Medium | The special-use foreground service is reviewed by hand and needs a video. | The text for the form and the video steps are in PLAY_CONSOLE_DECLARATIONS.md. |
| High | The satellite map uses Esri's public tile address without an Esri account. Esri's terms summary asks for a subscription when no Esri software is used. Google's Device and Network Abuse policy forbids using a service against its terms, so this could also become a Google Play violation. | Get an ArcGIS developer account and key (it has a free tier), or remove the satellite map before production. |
| Medium | The free map servers are for light use. Photon throttles heavy use, and FOSSGIS allows at most one request a second and no heavy use. If they block the app, search or roads stop working. | Watch usage in closed testing. Before a large launch, rent or run your own servers. |
| Medium | It keeps the phone awake while a location is set. Google counts more than 2 hours of this a day in the background against an app. | It only happens while the user keeps a location on. Watch "Excessive partial wake locks" in Android vitals. |
| Low | Android's backup may copy saved places to the user's own Google account. | Said in the privacy policy. Kept so that people do not lose places on a new phone. |
| Medium | Selling anything, also the support payments, makes Google show your full address on Google Play. | Decide before you create the payments profile. You can publish without the four products; the support page then says it is not available. |
| Low | Google now asks for verified developers and registered app IDs also for apps shared outside Google Play. It began in four countries on 30 September 2026 and becomes worldwide during 2027. | After your identity check, register the app ID and the signing key you use for APKs on GitHub, when Play Console offers it. |

## Rules that changed or will change

- 31 August 2026: new apps must target API 36. [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
- 1 February 2027: updates without 16 KB page support are blocked. [16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- 15 February 2027: memory limits, and code shrinking for large apps. [Quality requirements from 15 February 2027](https://support.google.com/googleplay/android-developer/answer/19029379)
- 31 August 2028: Billing Library 9 must be replaced by then. [Billing Library versions](https://developer.android.com/google/play/billing/deprecation-faq)
- 27 January 2027: geofencing is no longer an allowed foreground-service use. [Foreground services](https://support.google.com/googleplay/android-developer/answer/13392821)
