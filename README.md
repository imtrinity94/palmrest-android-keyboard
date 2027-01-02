# Palmrest

**[Try it in your browser](https://palmrest-keyboard.vercel.app)**

An Android keyboard for foldables and tablets with a trackpad beside the keys, so the mouse and the keyboard are on screen together.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/imtrinity94/palmrest-android-keyboard"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="60" alt="Add to Obtainium"></a>

![The trackpad moves the pointer to the Start button of a Windows desktop on a Galaxy Z Fold 7, and a click opens the Start menu](docs/windows.webp)

![The unfolded keyboard with the trackpad on the right](docs/layout.png)

Unfolded, the row below the keys has emoji, the clipboard, Cut, Copy, Paste, voice typing, settings, the small trackpad and hide.

The trackpad can also sit on the left, or in the middle with the keys split for two thumbs:

![The trackpad in the middle](docs/layout-middle.png)

On the cover screen, one key swaps the keys for the trackpad:

<img src="docs/layout-cover.png" width="420" alt="The keyboard on the cover screen">

## A Windows PC on your phone

Open a Windows desktop in Microsoft's Windows App and use it like a laptop: point and click with the trackpad and type on the keys, with the desktop still in view. It is a real Windows Server desktop on a Galaxy Z Fold 7. The grey row above the keys belongs to the Windows App. The moving picture at the top is made from two screenshots of it.

## Number pad

In a box that only takes numbers, such as an amount, a code or a phone number, a phone-style number pad opens by itself. ABC brings the letters back.

<img src="docs/number-pad.png" width="640" alt="The number pad for amounts and for phone numbers">

## Float or split the screen

The key with two windows, next to the gear key, moves the keyboard.

- **Float** makes it a small keyboard over the app, which keeps the whole screen. Drag it by its top bar, pull the corner to resize it, tap the half-filled circle to see through it, and the first button to put it back at the bottom.
- **Split screen** gives Palmrest its own half, so the app beside it really gets smaller. Handy for apps that run a whole desktop, where a keyboard would cover the taskbar. What you type and the trackpad go to that app. Drag Android's line between the halves to share the room, and hide the keyboard to end it. Needs Android 12L or newer; on older phones the key floats the keyboard right away.

## Space bar and emoji key

Slide a finger from the space bar to move the cursor through the text: left and right by letter, up and down by line. The keyboard goes dark and says Cursor while you do, and your finger can go anywhere on it. Hold the emoji key to change keyboards. Terminal mode and the number pad have no emoji key, so there you hold the hide key (the down arrow) instead.

## Emoji for what you type

Type a word in your message and emoji that match it appear on the keyboard, while you type it and just after you finish it. Tap one to put it after the word, or press × to bring the tools back. Folded, they are above the keys, beside the suggested words if you use those. Unfolded, they are in the strip below the keys, or in the top row when that strip is switched off. The emoji key and the grid button open the emoji page with the ones for your last word first.

It understands English words, works without internet and does not remember what you type. It stays out of passwords, addresses and terminal mode. **Show emoji for the word I type** in the settings switches it off.

## Word suggestions and swipe typing

Both are off until you switch them on in Palmrest's settings.

- **Suggest words while I type** shows up to three English words in place of the arrows bar while you type a word, for finishing it or fixing a slip. The arrows come back after the word, or when you press ×. Unfolded, the words use the bar with Cut, Copy and Paste, so they only show when the strip below the keys is off. Nothing changes unless you tap one.
- **Swipe to type** writes a word when you slide a finger from letter to letter and lift it. Other readings of the swipe appear in the same place. Backspace right after a swipe removes the whole word.

They use a word list inside the app, so they work without internet, and do not remember what you type. They stay out of passwords, addresses and terminal mode.

## Your own details and one-time codes

- **Remember and suggest my details** (off until you switch it on) offers your name, email address or phone number in boxes that ask for one, from the second time you use it. One tap fills it in, and × brings the tools back.
- Palmrest learns only from boxes marked as a name, email address or phone number. It never learns from passwords, codes, messages, contacts and mail apps, or private browsing. Everything stays on the device, and **My details** in the settings shows the list, where you can delete any of it.
- **One-time codes** appear in a row above the keys when your phone's own autofill offers them (Android 11 or later). Palmrest cannot read your messages, so it depends on that autofill. A code you copy is offered too, even while the keyboard is open, unless it was marked as sensitive.

## Terminal mode

A PC keyboard for terminals, SSH and remote desktops, only in the apps you choose. Tick them in the settings, or hold the gear key while typing in one. The normal keyboard leaves these keys out, so it stays simple.

![Terminal mode unfolded, with F1 to F12 and the symbols where a PC has them](docs/layout-terminal.png)

On the cover screen the letters keep their size, and two rows of extra keys sit above them. Swipe the second row for more: symbols, Home and End, then F1 to F12.

<img src="docs/layout-terminal-cover.png" width="420" alt="Terminal mode on the cover screen">

- Tap Ctrl, Alt or Shift for the next key only, or twice to keep it on. They combine, as in Ctrl+Shift+C.
- Tap Win and then a key for a Windows shortcut, or Win twice for the Windows key by itself.
- No automatic capitals, and no full stop from a double space.

Which shortcuts work is up to the app: some ignore Alt, the Windows key or the F keys.

## Devices

| Device | Layout | Tested |
|---|---|---|
| Samsung Galaxy Z Fold 7 | Trackpad beside the keys when unfolded, one key to swap on the cover screen | Yes |
| Other foldables that open like a book | Same as above | Not yet |
| Tablets | Trackpad beside the keys | Not yet |
| Ordinary and flip phones | One key swaps the keys for the trackpad | Not yet |

It needs Android 9 or later. The trackpad sits beside the keys on any screen at least 560 dp wide, which includes many phones held sideways. If you try it on another device, please [open an issue](../../issues) and say how it went.

## Install

1. Download the APK from [Releases](../../releases/latest), install it and open Palmrest.
2. Do the three steps on its screen: turn on the keyboard, choose it, turn on the pointer in Accessibility. You can skip the pointer: unfolded, the keys then use the trackpad's room, and a thin "Trackpad off" bar takes you back to the setup.
3. If Palmrest pointer is grey, tap it once so Android shows its message. Then open App info for Palmrest, tap the three dots, choose Allow restricted settings, and turn the pointer on.

## On the pad

| Do this | It does |
|---|---|
| Slide one finger | Moves the pointer |
| Tap, or press Click | Clicks |
| Two-finger tap, or press Hold | Long press |
| Flick two fingers | Scrolls when you let go |
| Slide one finger on the strip at the right edge | Scrolls when you let go |
| Keep Click pressed and move | Swipes or drags |
| Keep Hold pressed and move | Selects text, moves icons |
| Point at a key and tap | Presses that key; a long press types its small symbol |
| Drag the bar at the top of the pad | Moves the pad to the left, middle or right |
| Drag the bar between pad and keys | Resizes |

The key with a trackpad on it (hold it on the cover screen) leaves just a small pad, which you can drag anywhere by its top bar. The pad also stays if a click closes the keyboard, and it comes back after the keyboard if you were using it before. Its **Keys** button brings the keyboard back, even with no text box. Drag the arrow in its corner to resize it. Shrunk all the way, only **Back** and **Keys** are left, and a tap on the arrow switches between that and the size you had. Each screen remembers its own size.

Android cancels an app's own touches while a real finger is on the screen. That is why scrolls and drags happen when you let go, not live.

## Keyboard height

Press the gear key to open the settings. The height has five sizes, set separately for the cover screen (or an ordinary phone) and for the unfolded screen, so a tall keyboard on one does not take up the other. A phone held sideways uses the unfolded size.

## Key sound

Keys make a low, soft thump, a little deeper for space, Enter and backspace. It follows the phone's system volume and stays quiet on silent and vibrate. Switch it off with **Sound on key press** in the settings.

## Floating button

A small round button opens the trackpad from any app. In the Palmrest app you choose whether a tap opens just the trackpad or the whole keyboard with it; holding the button opens the other one. The trackpad works with any keyboard, but the keyboard option needs Palmrest to be the one in use.

## Fonts

Pick the font on the keys in the settings: your phone's own, Inter, Rubik, Space Grotesk or Martian Mono.

## Themes

Auto, Light, Dark, AMOLED dark and Graphite. Auto follows the phone and uses Light or Dark.

## Privacy

The app has no internet permission. The pointer service does not ask to read the screen. Nothing you type is stored.

Copied text is kept in memory only, 12 items at most, and is gone when the keyboard restarts. Items that password managers mark as sensitive are never kept. Copied pictures stay in the app's private cache until they are replaced or cleared. Photo access is optional and only used to find a screenshot from the last 3 minutes.

## Build

The emoji list comes from Unicode through [unicode-emoji-json](https://github.com/muan/unicode-emoji-json) (MIT); `tools/make-emoji.py` rebuilds it. The words for each emoji come from the Unicode CLDR and [emojilib](https://github.com/muan/emojilib) (MIT); `tools/make-emoji-words.py` rebuilds them.

`gradle assembleRelease`, or `tools/build-offline.sh` on Ubuntu without access to Google's servers. Both give a test build. Released versions are signed on GitHub with a private key that is not in this repo.

## Licence

[MIT](LICENSE). The emoji list is from unicode-emoji-json, copyright (c) 2019 Mu-An Chiou, also MIT. The words for each emoji are from emojilib, copyright (c) 2014 Mu-An Chiou, MIT, and from the Unicode CLDR, copyright (c) Unicode, Inc., under the [Unicode License](https://www.unicode.org/license.txt). The word list is made from the English lists of the Android Open Source Project's keyboard, under the [Apache License 2.0](app/src/main/assets/words-license.txt). The fonts are under the [SIL Open Font License](app/src/main/assets/fonts/license.txt).
