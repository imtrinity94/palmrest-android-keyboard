#!/bin/bash
# Google's checks for foldables, on Palmrest's own pages: fold, unfold and turn without losing text or place, Tab and Esc.
P=com.imtrinity94.palmrest; mkdir -p shots; BAD=0
adb install -r app/build/outputs/apk/play/release/app-play-release.apk
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell settings put system accelerometer_rotation 0
adb shell cmd uimode night yes
adb root; adb wait-for-device; sleep 3
shot() { adb exec-out screencap -p > shots/$1.png; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
size() { adb shell wm size $1; adb shell wm density $2; sleep 5; }
folded() { size 1080x2520 420; }
open() { size 1968x2184 420; }
page() { adb shell am start -f 0x10008000 -n $P/.$1 >/dev/null; sleep 4; }
# sees NAME TEXT: TEXT has to be on the screen
sees() { if dump | grep -q "$2"; then echo "PASS $1"; else echo "FAIL $1: no \"$2\" on screen"; shot "FAIL-$1"; BAD=1; fi; }
top() { dump | grep -oE 'text="[^"]{3,40}' | head -4 | tr '\n' ' '; echo; }
box() { dump | grep 'class="android.widget.EditText"' | head -1 | grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
adb logcat -c
(
folded; page SetupActivity; shot 01-folded
open; shot 02-unfolded
size 2048x1536 320; shot 03-wide
size 2560x1600 320; shot 04-tablet
adb shell cmd uimode night no; sleep 3; open; shot 05-unfolded-light; adb shell cmd uimode night yes; sleep 3

# Typed text
folded; page SetupActivity
for i in 1 2 3; do [ -n "$(box)" ] || adb shell input swipe 500 1800 500 1100 600; sleep 1; done
adb shell input tap $(box); sleep 2; adb shell input text "keepme"; sleep 1; sees typed keepme; shot 10-typed
open; sees text-after-unfolding keepme; shot 11-typed-unfolded
folded; sees text-after-folding keepme
adb shell settings put system user_rotation 1; sleep 4; shot 12-typed-sideways; adb shell settings put system user_rotation 0; sleep 4; sees text-after-turning keepme

# Place on the page
page SetupActivity; for i in 1 2 3 4 5 6; do adb shell input swipe 500 1900 500 900 500; sleep 1; done; sleep 1
M=$(dump | grep -oE 'text="(Theme|Pointer speed|Trackpad when unfolded|Swipe to type|Privacy policy|Floating button)' | head -1); echo "Marker: $M"; shot 13-scrolled
open; sees place-after-unfolding "$M"; shot 14-scrolled-unfolded; folded; sees place-after-folding "$M"; shot 15-scrolled-folded

# A connected keyboard
open; page SetupActivity; for i in 1 2 3; do adb shell input keyevent 61; sleep 1; done; shot 20-tab
F=$(dump | grep -c 'focused="true"'); [ "$F" -gt 0 ] && echo "PASS tab-focus" || { echo "FAIL tab-focus"; BAD=1; }
for i in $(seq 1 7); do adb shell input keyevent 61; done; sleep 1; shot 21-tab-further

# The list of apps
page TermAppsActivity; shot 30-apps
adb shell input tap $(box); sleep 2; adb shell input text "set"; sleep 1; folded; sees search-after-folding 'text="set"'; shot 31-apps-search
adb shell input keyevent 111; sleep 2; shot 32-esc-1   # the first Esc goes to the open keyboard, which closes
adb shell input keyevent 111; sleep 2; shot 33-esc-2; dump | grep -q 'text="set"' && { echo "FAIL esc-clears-search"; BAD=1; } || echo "PASS esc-clears-search"
adb shell dumpsys window | grep mCurrentFocus | grep -q TermApps && echo "PASS esc-page-still-open" || { echo "FAIL esc-page-still-open"; BAD=1; }
adb shell input keyevent 111; sleep 2; adb shell dumpsys window | grep mCurrentFocus | grep -q TermApps && { echo "FAIL esc-closes"; BAD=1; } || echo "PASS esc-closes"
open; page ConsentActivity; shot 40-consent; adb shell input keyevent 111; sleep 2; adb shell dumpsys window | grep mCurrentFocus | grep -q Consent && { echo "FAIL esc-consent"; BAD=1; } || echo "PASS esc-consent"
echo "BAD=$BAD"
) 2>&1 | tee shots/result.txt
adb logcat -d -b crash > shots/crash.txt; grep -q $P shots/crash.txt && { cat shots/crash.txt; exit 1; }
grep -q '^FAIL' shots/result.txt && exit 1; exit 0
