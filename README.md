# Palmrest

An Android keyboard for Samsung Fold phones with a trackpad beside the keys, so the mouse and the keyboard are on screen together.

## Install

1. Install the APK and open Palmrest.
2. Do the three steps on its screen: turn on the keyboard, choose it, turn on the pointer in Accessibility.
3. If Palmrest pointer is grey, tap it once so Android shows its message. Then open App info for Palmrest, tap the three dots, choose Allow restricted settings, and turn the pointer on.

## On the pad

| Do this | It does |
|---|---|
| Slide one finger | Moves the pointer |
| Tap, or press Click | Clicks |
| Two-finger tap, or press Hold | Long press |
| Flick two fingers | Scrolls when you let go |
| Keep Click pressed and move | Swipes or drags |
| Keep Hold pressed and move | Selects text, moves icons |
| Drag the bar at the top of the pad | Moves the pad to the other side |
| Drag the bar between pad and keys | Resizes |

The down arrow in the top row leaves just a small pad, which you can drag anywhere by its top bar. The pad also stays if a click closes the keyboard. Its **Keys** button brings the keyboard back, even with no text box.

Android cancels an app's own touches while a real finger is on the screen. That is why scrolls and drags happen when you let go, not live.

## Privacy

The app has no permissions, so no internet. The pointer service does not ask to read the screen. Nothing you type is stored.

## Build

`gradle assembleRelease`, or `tools/build-offline.sh` on Ubuntu without access to Google's servers. The signing key in `signing/` is for personal builds: make a private one before publishing the app or this repo.
