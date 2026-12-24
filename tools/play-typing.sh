#!/bin/bash
# Tries suggested words and swipe typing with a real finger, on the cover screen and unfolded.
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

maybe() { XY=$(where "$1"); [ -n "$XY" ] && adb shell input tap $XY; sleep 2; }
middle() { grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
edit() { XY=$(dump | grep 'class="android.widget.EditText"' | tail -1 | middle); echo "Text box at ${XY:-nowhere}"; adb shell input tap ${XY:-$1 $2}; sleep 3; }
adb root; adb wait-for-device; sleep 3
adb shell settings put global auto_time 0; adb shell date 122415402026.00
adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme
sleep 15; adb shell am start -n $P/.SetupActivity >/dev/null; sleep 5
tap "3. Turn on the pointer"; tap "Agree"; tap "Palmrest pointer"; tap "Use Palmrest pointer"; tap 'Allow"'


adb emu sms send 5550104477 "Are you still coming to the library?"; sleep 3
sms() { adb shell am start -a android.intent.action.SENDTO -d "smsto:5550104477" >/dev/null; sleep 6; }
said() { echo "$1: [$(dump | grep 'class="android.widget.EditText"' | tail -1 | grep -oP ' text="\K[^"]*')]" | tee -a shots/said.txt; }
play() { echo "$4" > /tmp/s.txt; python3 tools/finger.py $1 $2 /tmp/s.txt >> shots/film.txt 2>&1; sleep 1.2; shot "$3"; said "$3"; }
find() { for n in 1 2 3 4 5 6; do [ -n "$(where "$1")" ] && break; adb shell input swipe 540 1700 540 1100 500; sleep 1; done; tap "$1"; }

adb shell wm size 1080x2520; sleep 5
sms; maybe "Use Messages without"; maybe "OK"; sms
edit 520 2350; shot c0-off
play 1080 2520 c1-off-swipe "glide 900 645 2032 271 1890 966 2032 913 1890"
adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 4
find "Suggest words while I type"; find "Swipe to type"; shot settings
sms; edit 520 2350; shot c2-on
c() { play 1080 2520 "$@"; }
c c3-hello "glide 1000 645 2032 271 1890 966 2032 913 1890"
c c4-there "glide 1100 485 1890 645 2032 271 1890 378 1890 271 1890"
c c5-backspace "tap 990 2171"
c c6-world "glide 1200 164 1890 913 1890 378 1890 966 2032 324 2032"
c c7-other "tap 180 1530"
c c8-helo "tap 645 2032 271 1890 966 2032 913 1890"
c c9-picked "tap 540 1530"
c c10-letters "tap 485 1890 645 2032"
c c11-space "tap 636 2317"
c c12-keyboard "glide 1800 859 2032 271 1890 592 1890 645 2171 913 1890 110 2032 378 1890 324 2032"
(echo "glide 3000 485 1890 645 2032 271 1890 378 1890 271 1890 110 2032 966 2032" > /tmp/t.txt; python3 tools/finger.py 1080 2520 /tmp/t.txt >> shots/film.txt) & T=$!
sleep 1.6; shot c13-trail; wait $T; sleep 1; said c13
adb shell input tap 847 1638; sleep 2; shot c14-pad; adb shell input tap 847 1638; sleep 1
adb shell wm size 1968x2184; sleep 6
sms; edit 1400 2000; sleep 2; shot u0
u() { play 1968 2184 "$@"; }
u u1-hello "glide 1000 690 1726 289 1595 1020 1726 952 1595"
u u2-going "glide 1100 580 1726 952 1595 841 1595 731 1857 580 1726"
u u3-tomo "tap 510 1595 952 1595 841 1857 952 1595"
u u4-picked "tap 620 1340"
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 4; shot u5-other
adb logcat -d -b crash > shots/crash.txt
if grep -q $P shots/crash.txt; then cat shots/crash.txt; BAD=1; fi
exit $BAD
