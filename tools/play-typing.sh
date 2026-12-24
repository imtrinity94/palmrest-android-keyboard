#!/bin/bash
# Is the touch layer over the bottom strip where the strip is? Compares 0.19.0 with this version.
P=com.imtrinity94.palmrest; mkdir -p shots
adb root; adb wait-for-device; sleep 3
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 1; adb shell cmd uimode night yes
adb emu sms send 5550104477 "Are you still coming to the library?"
curl -fsSL -o /tmp/old.apk https://github.com/imtrinity94/palmrest-android-keyboard/releases/download/v0.19.0/Palmrest-0.19.0.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
middle() { grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
maybe() { XY=$(dump | grep "text=\"$1" | head -1 | middle); [ -n "$XY" ] && adb shell input tap $XY; sleep 2; }
edit() { XY=$(dump | grep 'class="android.widget.EditText"' | tail -1 | middle); adb shell input tap $XY; }
sms() { adb shell am start -a android.intent.action.SENDTO -d "smsto:5550104477" >/dev/null; sleep 5; }
where() { dump | grep "text=\"$1" | head -1 | middle; }
tap() { for n in 1 2 3; do XY=$(where "$1"); [ -n "$XY" ] && break; [ $n = 2 ] && adb shell input swipe 540 1450 540 750 400; sleep 1; done; [ -n "$XY" ] && adb shell input tap $XY || { echo "No $1"; shot "missing-$V-$(echo "$1" | tr -dc A-Za-z)"; }; sleep 2; }
layer() { adb shell dumpsys window windows > /tmp/win.txt; echo "$V $1: $(grep -A40 'Window #.*Palmrest tools' /tmp/win.txt | grep -oE '[fF]rames?[:=].*' | head -2 | tr '\n' ' ') on $(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+')" | tee -a shots/layer.txt; }
size() { adb shell wm size $1; }
top() { echo "$V $1: $(adb shell dumpsys activity activities | grep -m1 -oE 'topResumedActivity=.*' | grep -oE '[a-z.0-9]+/[A-Za-z.0-9]+')" | tee -a shots/layer.txt; }
play() { echo "$1" > /tmp/s.txt; python3 tools/finger.py 1080 2520 /tmp/s.txt >> shots/film.txt 2>&1; }
adb shell wm density 420
size 1968x2184; sleep 4; sms; maybe "Use Messages without"; maybe "OK"; size 1080x2520; sleep 4; sms; maybe "Use Messages without"; maybe "OK"
go() { # version, apk
  V=$1; adb uninstall $P >/dev/null; adb install -r $2; size 1080x1920; sleep 4
  adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme; sleep 3
  adb shell am start -n $P/.SetupActivity >/dev/null; sleep 4
  tap "3. Turn on the pointer"; tap "Agree"; tap "Palmrest pointer"; tap "Use Palmrest pointer"; tap 'Allow"'
  own() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3; tap "Type here"; sleep 2; }
  size 1080x2520; sleep 4; own; layer cover; shot $V-1
  size 1968x2184; sleep 4; layer unfolded; tap "Type here"; layer "unfolded, box tapped"; shot $V-2
  size 1080x2520; sleep 1; layer "folded, 1 s"; sleep 3; layer "folded, 4 s"; shot $V-3
  tap "Type here"; layer "folded, box tapped"; shot $V-4
  sms; adb shell input tap 520 2350; sleep 3; layer "messages"; adb shell input text "abc"; adb shell input keycombination 113 29; adb shell input keycombination 113 31; sleep 1
  adb shell input keyevent 4; sleep 2; adb shell input tap 520 2350; sleep .3; layer "copied, opening"; sleep 2; layer "copied, open"; shot $V-5
  adb shell input tap 1010 1525; sleep .5; layer "offer closed"; sleep 2; layer "offer closed, later"; shot $V-6
  play "tap 595 1890 785 2440"; sleep 2; top "gear right after a letter"; sms; adb shell input tap 520 2350; sleep 4
  play "tap 785 2440"; sleep 2; top "gear alone"; shot $V-7
}
go old /tmp/old.apk
go new app/build/outputs/apk/play/release/app-play-release.apk
adb logcat -d -b crash > shots/crash.txt
adb shell dumpsys window windows | grep -A40 Palmrest > shots/windows.txt
exit 0
