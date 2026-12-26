# Mock Location 1.1: release readiness

26 December 2026. **The app file is ready for internal testing. It is not ready for production.**

10 of 19 requirements that apply are done (53%). The rest need your Play Console account, your website or real testers.

| Requirement | Status | Evidence or next step |
|---|---|---|
| Target API 36 | PASS | release.py |
| 64-bit code | PASS | arm64-v8a |
| 16 KB pages | PASS | release.py and the emulator |
| Signed app bundle | PASS | artifacts/release.aab |
| Edge to edge and Back on Android 16 | PASS | TEST_REPORT.md |
| Known security holes in libraries | PASS | osv.dev, by release.py |
| Billing Library 8 or newer | PASS | 9.2.1 |
| Payment handling | PASS | 16 unit tests |
| Payments with Google Play | PENDING | needs the products in Play Console |
| Privacy policy text | PASS | legal/ |
| Privacy policy online | PENDING | https://sqube.in/privacy/mock-location/ |
| Working support email | PENDING | hello@sqube.in is on the Sqube website, but the domain had no mail server on 26 December 2026. Set up mail and send a test message first, or use another address. |
| Store texts and graphics | PASS | STORE_LISTING.md, assets/ |
| Play licence key in the app | PENDING | SUPPORT_PAYMENTS.md, step 4 |
| Console forms | PENDING | PLAY_CONSOLE_DECLARATIONS.md |
| Closed test, 12 people for 14 days | PENDING | CLOSED_TESTING_PLAN.md |
| Memory limits from 15 February 2027 | PENDING | measured by Google on real users' phones; own figures in TEST_REPORT.md |
| 25% code shrinking from 15 February 2027 | NOT APPLICABLE | applies above 10 MB of code; this app has 2.3 MB |
| Foreground service form and video | PENDING | you record the video |
| Permission to use Esri satellite tiles | PENDING | see POLICY_COMPLIANCE.md |

## What you need to do, in order

1. Finish identity verification in Play Console.
2. Put the website with the privacy pages online, so that https://sqube.in/privacy/mock-location/ opens without a login.
3. Make a support email address that works.
4. Create the app in Play Console (name, free, app or game). Upload `artifacts/release.aab` to **Internal testing**.
5. Set up payments and the four products (SUPPORT_PAYMENTS.md), then build again with the licence key.
6. Record the short video for Google and decide about the satellite map.
7. Fill in the forms (PLAY_CONSOLE_DECLARATIONS.md) and the listing (STORE_LISTING.md).
8. Run the closed test: at least 12 people for 14 days in a row.
9. Apply for production access (PRODUCTION_ACCESS_GUIDE.md).

## Main risks

- **High:** Google may question a location-changing app under Device and Network Abuse or Deceptive Behavior. Similar apps are on Google Play, but that is no guarantee. The listing presents it as a testing tool, says apps can detect it, and claims no bypass. Never advertise it for games, attendance, delivery or dating apps.
- **Medium:** The special-use foreground service is reviewed by hand and needs a video. The text for the form and the video steps are in PLAY_CONSOLE_DECLARATIONS.md.
- **High:** The satellite map uses Esri's public tile address without an Esri account. Esri's terms summary asks for a subscription when no Esri software is used. Google's Device and Network Abuse policy forbids using a service against its terms, so this could also become a Google Play violation. Get an ArcGIS developer account and key (it has a free tier), or remove the satellite map before production.
- **Medium:** The free map servers are for light use. Photon throttles heavy use, and FOSSGIS allows at most one request a second and no heavy use. If they block the app, search or roads stop working. Watch usage in closed testing. Before a large launch, rent or run your own servers.
- **Medium:** It keeps the phone awake while a location is set. Google counts more than 2 hours of this a day in the background against an app. It only happens while the user keeps a location on. Watch "Excessive partial wake locks" in Android vitals.
- **Medium:** Selling anything, also the support payments, makes Google show your full address on Google Play. Decide before you create the payments profile. You can publish without the four products; the support page then says it is not available.

## Files

- `artifacts/release.aab`: upload this to Google Play
- `artifacts/release.apk`: install it directly for testing
- `artifacts/mapping.txt`: keep it; it makes crash reports readable (the bundle already contains it)
- `artifacts/checksums.sha256`

The app files stay on your computer. Git ignores them.

## Please confirm

- The app ID `com.sqube.mocklocation`. It can never change after the first upload.
- The support email address.
- Ages 13 and over as the audience.
- All countries, or only some.
- Keep or remove the satellite map.

## How long it takes

| Step | Time |
|---|---|
| Identity check, website, email | depends on Google and your host |
| Internal testing | can start the day the app is created |
| Forms, listing, videos | about a day of your time |
| Closed test | at least 14 days with 12 people |
| Production access review | Google decides; plan for a week or more |
