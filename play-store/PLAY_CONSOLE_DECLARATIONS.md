# Mock Location: Play Console forms

Under **App content**. You sign these answers, so read them first.

| Form | Answer |
|---|---|
| Privacy policy | https://sqube.in/privacy/mock-location/ |
| Ads | No, the app has no ads |
| App access | All functionality is available without special access. Add a note: "Turn on Developer options and choose this app under Select mock location app." |
| Content rating | Category: Utility, productivity, communication or other. No violence, sexual content, bad language, drugs or gambling. No contact between users. Location is not shared with other users. **Digital purchases: Yes.** |
| Target audience | 13 and over. Appeal to children: No. **Please confirm.** |
| Data safety | DATA_SAFETY_DECLARATION.md |
| Government app | No |
| Financial features | My app does not provide any financial features. (Buying the optional support item is an in-app purchase, not a financial service.) |
| Health | No health features |
| News | No |
| Advertising ID | No |
| Account deletion | The app has no accounts |
| In-app purchases | Yes. Google shows this on the listing by itself once products are active. |
| Trader status (EU) | **Your decision.** People who earn money from an app regularly are often traders. If you choose trader, Google shows your name, address and contact details to people in the EU. Ask a tax or legal adviser if unsure. |

## Foreground services

**location**

- What it does: Provides the location the user chose, to test apps that use GPS.
- If it is delayed or stopped: If delayed or stopped, apps see the real location again in the middle of a test.
- Video: Open the app, choose a place, tap "Set location here", show the notification, open a map app at the new place, tap Stop.

**specialUse**

- What it does: A schedule the user made starts the test location at the chosen minute while the app is closed. Android does not allow the location type to start from the background without background location access.
- If it is delayed or stopped: If delayed, the test starts late or not at all.
- Video: Make a schedule one minute ahead, close the app, show the notification appear at that minute, tap Stop.

## Note for the reviewer

Mock Location uses Android's official "Select mock location app" setting, for testing apps that use GPS. Every location it sets is marked as mock by Android, and the app does not hide this. It needs no root and changes no other app.
