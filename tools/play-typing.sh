#!/bin/bash
# Is the touch layer over the bottom strip where the strip is? Compares 0.19.0 with this version.
P=com.imtrinity94.palmrest; mkdir -p shots
adb root; adb wait-for-device; sleep 3
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 1; adb shell cmd uimode night yes
# https://github.com/imtrinity94/palmrest-android-keyboard/releases/download/v0.19.0/Palmrest-0.19.0.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
middle() { grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
maybe() { XY=$(dump | grep "text=\"$1" | head -1 | middle); [ -n "$XY" ] && adb shell input tap $XY; sleep 2; }
edit() { XY=$(dump | grep 'class="android.widget.EditText"' | tail -1 | middle); adb shell input tap $XY; }
sms() { adb shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact >/dev/null; sleep 5; }
where() { dump | grep "text=\"$1" | head -1 | middle; }
tap() { for n in 1 2 3 4; do XY=$(where "$1"); [ -n "$XY" ] && break; [ $n = 2 ] && adb shell input swipe 540 1450 540 750 400; sleep 1; done; [ -n "$XY" ] && adb shell input tap $XY || { echo "No $1"; shot "missing-$V-$(echo "$1" | tr -dc A-Za-z)"; }; sleep 2; }
layer() { adb shell dumpsys window windows > /tmp/win.txt; echo "$V $1: $(grep -A40 'Window #.*Palmrest tools' /tmp/win.txt | grep -oE '[fF]rames?[:=].*' | head -2 | tr '\n' ' ') on $(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+')" | tee -a shots/layer.txt; }
size() { adb shell wm size $1; }
top() { echo "$V $1: $(adb shell dumpsys activity activities | grep -m1 -oE 'topResumedActivity=.*' | grep -oE '[a-z.0-9]+/[A-Za-z.0-9]+')" | tee -a shots/layer.txt; }
play() { echo "$1" > /tmp/s.txt; python3 tools/finger.py $(adb shell wm size | tail -1 | grep -oE "[0-9]+x[0-9]+" | tr x " ") /tmp/s.txt >> shots/film.txt 2>&1; }
adb shell wm density 420; adb shell settings put global hide_error_dialogs 1; sleep 12
said() { echo "$1: [$(dump | grep 'class="android.widget.EditText"' | grep -oP ' text="\K[^"]*' | head -${2:-1} | tail -1)] $(adb shell dumpsys input_method | grep -m1 -oE 'inputType=0x[0-9a-f]+')" | tee -a shots/said.txt; }
find() { for n in 1 2 3 4 5 6; do [ -n "$(where "$1")" ] && break; adb shell input swipe 540 1500 540 900 500; sleep 1; done; tap "$1"; }
# https://github.com/imtrinity94/palmrest-android-keyboard/releases/download/v0.20.0/Palmrest-0.20.0.apk
V=pub; adb install app/build/outputs/apk/play/release/app-play-release.apk; size 1080x1920; sleep 4
adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme; sleep 3
adb shell am start -n $P/.SetupActivity >/dev/null; sleep 4
tap "3. Turn on the pointer"; tap "Agree"; tap "Palmrest pointer"; tap "Use Palmrest pointer"; tap 'Allow"'
size 1080x2520; sleep 3; adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3
find "Suggest words while I type"; find "Swipe to type"; X="tap 324 2171"
c() { N=$1; shift; for l in "$@"; do play "$l"; done; sleep 1; shot $N; said $N; }
HEL="tap 645 2032 271 1890 966 2032"; HELLO="glide 900 645 2032 271 1890 966 2032 913 1890"
# folded: hello, three to the left, x, to the end, y, far left, z, held space, held emoji key
sms; maybe "First name"; sleep 2
c a1-hello "$HELLO"; c a2-left3 "swipe 640 2317 537 2317 700"; c a3-x "$X"; c a4-end "swipe 480 2317 1000 2317 900"; c a5-x "$X"; c a6-start "swipe 700 2317 60 2317 900"; c a7-x "$X"
c a8-heldspace "swipe 640 2317 641 2317 1200"; c a9-emoji "swipe 184 2317 185 2317 1200"; adb shell input keyevent 4; sleep 1
size 1968x2184; sleep 6; sms; maybe "First name"; sleep 2
c d1-hello "tap 690 1726 289 1595 1020 1726 1020 1726 948 1590"; c d2-left3 "swipe 640 1978 537 1978 700"; c d3-x "tap 289 1848"; c d4-end "swipe 400 1978 900 1978 900"; c d5-x "tap 289 1848"
c d6-select "tap 68 1848" "swipe 700 1978 597 1978 700"; c d7-heldspace "tap 948 1978" "swipe 560 1978 561 1978 1200"; c d8-emoji "swipe 370 2105 371 2105 1200"; adb shell input keyevent 4; sleep 1
adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3; find "Use the strip below the keys"
sms; maybe "First name"; sleep 2; c e1-hello "tap 690 1726 289 1595 1020 1726"; c e2-left "swipe 640 1978 537 1978 700"; c e3-emoji "swipe 85 1347 86 1347 1200"
adb logcat -d -b crash > shots/crash.txt
exit 0
