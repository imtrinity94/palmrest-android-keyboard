#!/bin/bash
# Films what Google asks to see for the accessibility form: opening the app, the disclosure, both answers, the permission, and the pointer in use.
# marks.txt says when each caption starts.
P=com.imtrinity94.palmrest; mkdir -p shots; BAD=0
A=app/build/outputs/apk/play/release/app-play-release.apk
"$(ls -d $ANDROID_HOME/build-tools/*/ | tail -1)aapt2" dump badging $A | grep -E "^package|targetSdk|uses-permission" | tee shots/badging.txt
adb install -r $A
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell cmd uimode night yes
adb shell wm size 1080x1920; adb shell wm density 420; sleep 4
shot() { adb exec-out screencap -p > shots/$1.png; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
where() { dump | grep "text=\"$1" | head -1 | grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
tap() {
  for n in 1 2 3; do XY=$(where "$1"); [ -n "$XY" ] && break; [ $n = 2 ] && adb shell input swipe 540 1450 540 750 400; sleep 1; done
  [ -n "$XY" ] && adb shell input tap $XY || { echo "No \"$1\" on screen"; shot "missing-$(echo "$1" | tr -dc A-Za-z)"; dump > "shots/missing-$(echo "$1" | tr -dc A-Za-z).txt"; BAD=1; }; sleep 2
}

adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme
# Rehearse opening the list of apps, because the home screen needs a while to load on a new emulator.
drawer() { [ $1 = keys ] && adb shell input keyevent 284 || adb shell input swipe 540 1500 540 400 300; sleep 3; }
WAY=
for i in $(seq 1 12); do
  adb shell input keyevent HOME; sleep 3
  [ -n "$(where Gmail)" ] || { sleep 8; continue; }
  for w in swipe keys; do adb shell input keyevent HOME; sleep 2; drawer $w; [ -n "$(where 'Palmrest"')" ] && { WAY=$w; break 2; }; done
done
echo "List of apps opens with: $WAY"; shot drawer; dump > shots/drawer.txt
[ -z "$WAY" ] && { echo "Palmrest is not in the list of apps"; exit 1; }
adb shell input keyevent HOME; sleep 4
adb logcat -c
adb shell screenrecord --time-limit 178 --bit-rate 8000000 /sdcard/v.mp4 & REC=$!
sleep 1; T0=$(date +%s.%N)
mark() { echo "$(echo "$(date +%s.%N) - $T0" | bc)|$1" | tee -a shots/marks.txt; }
mark "Opening Palmrest from the home screen"; sleep 2
drawer $WAY
tap 'Palmrest"'; sleep 1; shot v1
mark "Step 3 turns on the trackpad pointer. Palmrest first explains it."; sleep 2; tap "3. Turn on the pointer"; sleep 6; shot v2
mark "The user declines with \"Not now\". Nothing is switched on."; tap "Not now"; sleep 1; shot v3
mark "Tapping step 3 again shows the same explanation"; tap "3. Turn on the pointer"; sleep 3; shot v4
mark "The user chooses \"Agree\". Android's Accessibility settings open."; tap "Agree"; sleep 1; shot v5
mark "The user switches on Palmrest pointer and allows it"; tap "Palmrest pointer"; tap "Use Palmrest pointer"; tap 'Allow"'; sleep 1; shot v6
adb shell input keyevent HOME; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 3
mark "The pointer in use: the floating button opens the trackpad in any app"; sleep 2; adb shell input tap 1040 1040; sleep 3; shot v7
mark "Sliding a finger on the trackpad moves the pointer"
for i in 1 2; do adb shell input swipe 480 1380 700 1540 900; sleep .4; adb shell input swipe 700 1540 480 1380 900; sleep .4; done; shot v8
mark "Tapping the trackpad clicks: the item under the pointer opens"; sleep 2; adb shell input tap 600 1480; sleep 4; shot v9
mark "Back on the trackpad goes back"; sleep 1; adb shell input tap 353 1780; sleep 3; shot v10
mark "Sliding along the trackpad's right edge scrolls the page"; sleep 1
adb shell input swipe 1008 1640 1008 1420 500; sleep 3; shot v11; adb shell input swipe 1008 1420 1008 1640 500; sleep 3; shot v12
mark "END"
adb shell pkill -INT screenrecord; wait $REC; sleep 2; adb pull /sdcard/v.mp4 shots/video.mp4
adb logcat -d -b crash > shots/crash.txt
if grep -q $P shots/crash.txt; then cat shots/crash.txt; BAD=1; fi
exit $BAD
