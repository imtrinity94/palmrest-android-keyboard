# Play Console answers for Palmrest

They match version 0.19.0. Check them again if the app ever gets internet access, ads, analytics or a new permission.

| Form | Answer |
|---|---|
| Privacy policy | https://palmrest-keyboard.vercel.app/privacy |
| Ads | No |
| Sign-in details | Everything works without signing in |
| Target age | 18 and over |
| Advertising ID | No |
| Government app | No |
| Financial features | None |
| Health features | None |
| News app | No |

## Data safety

- Does the app collect or share any of the listed user data? **No.** Google counts only data that leaves the device, and Palmrest has no internet permission.
- Typed text, the clipboard list and settings stay on the device. So do the names, email addresses and phone numbers it remembers when "Remember and suggest my details" is on (off at first, from 0.24.0).

## Content rating

- Category: utility, productivity, communication or other (not a game, not a social app).
- Violence, fear, sexual content, language, drugs, gambling: **No.**
- Users can talk to each other or share content through the app: **No.** It is a keyboard; the messages belong to the app you type in.
- Shares location, sells digital goods, web browser or search engine: **No.**

## Accessibility declaration

- Is it an accessibility tool, made mainly for people with disabilities? **No.** (`isAccessibilityTool` is not set.)
- Purpose: **App functionality.**
- Does it collect or share personal or sensitive data through the API? **No.**
- Why the API is needed:

> Palmrest is a keyboard with a built-in trackpad. Its core feature is a mouse pointer that the user moves with the trackpad. The Accessibility Service is needed to draw the pointer and a floating trackpad button over other apps, to perform the tap, long press, scroll or drag at the pointer when the user clicks, and to perform Back when the user presses Back on the trackpad. Android offers no other API that lets a trackpad inside a keyboard touch other apps. The service acts only on the user's own finger movements. It does not request window content (canRetrieveWindowContent is false), ignores accessibility events, and collects, stores or shares no data. The app has no internet permission. Before the setting is opened, the app shows a full-screen disclosure with "Agree" and "Not now".

- Video: `accessibility-video.mp4`. Upload it to YouTube as unlisted and paste the link.

## Notes for the reviewer (if a box is offered)

> 1. Open Palmrest and follow steps 1 and 2 to turn on and choose the keyboard. 2. Tap step 3, read the disclosure and tap Agree. Turn on "Palmrest pointer" in the Accessibility settings that open. 3. Return to Palmrest and tap the "Type here" box. On a phone, tap the trackpad key in the top row. Slide a finger on the trackpad to move the pointer, and tap it to click. No account is needed.

## Closed test, needed for newer personal accounts

Google asks personal accounts created after 13 November 2023 for a closed test with at least 12 testers, who stay opted in for 14 days in a row. After that, "Apply for production" appears.

Message for testers:

> I'm testing Palmrest, a free Android keyboard with a built-in trackpad. Please open this link on your phone with the Google account you gave me, tap "Become a tester" and install it from Google Play: [link]. Keep it installed and stay in the test for at least 14 days, and tell me anything that feels wrong. It has no ads and no internet access.
