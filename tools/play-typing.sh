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
# the shadow in every theme, folded and then unfolded: picture taken while the finger is down
theme() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 2; find "$1"; }
mid() { play "$2" & sleep 2; shot $1; wait; }
half() { # name, words, slide, themes
  H=$1; W=$2; L=$3; shift 3
  for t in "$@"; do theme "$t"; sms; adb shell input tap 537 1025; sleep 2
    play "$W"; mid $H-${t%% *} "$L"; done; }
half a "$HEL" "swipe 640 2317 340 2317 4000" "Light" "Dark" "AMOLED dark" "Graphite"
adb shell dumpsys vibrator_manager | grep -i palmrest | grep -oE 'constant=[0-9]+' | sort | uniq -c > shots/buzz0.txt
p() { play "$2"; sleep 1; shot $1; }
p p1-usual "swipe 844 1638 845 1638 900"; p p2-mini "swipe 308 1900 900 2400 900"; p p3-open "swipe 754 2273 154 1500 900"
size 1968x2184; sleep 6
sms; maybe "First name"; sleep 2; play "tap 690 1726 289 1595 1020 1726"; mid b-Graphite "swipe 640 1978 340 1978 4000"
p q1-usual "tap 1487 2105"; p q2-big "swipe 1196 1564 700 1100 900"; p q3-mini "swipe 700 1100 1700 1950 900"
p q4-tap "tap 1642 1937"; p q5-left "swipe 1300 1080 500 1080 900"; p q6-smaller "swipe 1160 1100 760 1500 900"
p q7-tap "tap 760 1500"; adb shell dumpsys window windows | grep -A12 'Palmrest pad' | grep -oE 'frame=.*' | head -1 > shots/frame.txt
adb shell dumpsys vibrator_manager | grep -i palmrest | tail -12 > shots/buzz.txt
adb logcat -d -b crash > shots/crash.txt
exit 0
