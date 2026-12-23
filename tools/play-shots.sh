#!/bin/bash
# Goes through the setup and the keyboard of the Google Play version, and saves pictures and a film of the pointer's consent.
P=com.imtrinity94.palmrest; mkdir -p shots; BAD=0
A=app/build/outputs/apk/play/release/app-play-release.apk
"$(ls -d $ANDROID_HOME/build-tools/*/ | tail -1)aapt2" dump badging $A | grep -E "^package|targetSdk|uses-permission" | tee shots/badging.txt
adb install -r $A
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell cmd uimode night yes
adb shell wm size 1080x2520; adb shell wm density 420; sleep 4
shot() { adb exec-out screencap -p > shots/$1.png; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
where() { dump | grep "text=\"$1" | head -1 | grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
tap() { XY=$(where "$1"); [ -n "$XY" ] && adb shell input tap $XY || { echo "No \"$1\" on screen"; shot "missing-$(echo "$1" | tr -dc A-Za-z)"; BAD=1; }; sleep 2; }
app() { adb shell am start -n $P/.SetupActivity "$@" >/dev/null; sleep 3; }
adb logcat -c
adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme
adb shell screenrecord --time-limit 170 --bit-rate 6000000 /sdcard/v.mp4 & REC=$!
sleep 2; app; shot 01-setup
tap "3. Turn on the pointer"; sleep 4; shot 02-consent
tap "Not now"; shot 03-declined
tap "3. Turn on the pointer"; sleep 3; tap "Agree"; shot 04-android-settings
tap "Palmrest pointer"; shot 05-service; tap "Use Palmrest pointer"; shot 06-warning; tap "Allow\""; shot 07-on
app; shot 08-back
tap "Type here"; sleep 3; shot 09-keyboard
adb shell input tap 830 1700; sleep 2; shot 10-pad
adb shell input swipe 300 2000 500 1900 500; sleep 1; shot 11-pointer
adb shell pkill -INT screenrecord; wait $REC; sleep 2; adb pull /sdcard/v.mp4 shots/consent.mp4
# The pictures for the store page. A picture may be at most twice as long as it is wide.
frames() { adb shell dumpsys window InputMethod | grep -iE "mFrame|frame=|touchable" | head -4; }
scene() { # name
  adb shell am force-stop $P; app; tap "Type here"; sleep 3; echo "== $1"; frames; shot $1-box
  adb shell am start -a android.intent.action.SENDTO -d "smsto:5550104477" --es sms_body "Running\ ten\ minutes\ late" >/dev/null; sleep 6; shot $1-sms
  adb shell input tap 400 $2; sleep 2; shot $1-sms2
  adb shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact --es name "Asha" >/dev/null; sleep 5; shot $1-contact; tap "Phone"; shot $1-contact2
  adb shell am start -a android.intent.action.VIEW -d "https://palmrest-keyboard.vercel.app" >/dev/null; sleep 7; shot $1-web
}
adb shell wm size 1080x1920; adb shell wm density 420; sleep 5; scene 30-phone 1780
adb shell wm size 2560x1440; adb shell wm density 320; sleep 5; scene 40-tablet 1300
adb shell wm size 1968x2184; adb shell wm density 420; sleep 5; app; tap "Type here"; sleep 3; shot 50-fold
adb shell pm list packages | grep -iE 'termin|calc|docs|calendar|chrome|messag|contact'
adb shell dumpsys input_method | grep -iE "mCurMethodId|mInputShown" | head; adb shell settings get secure enabled_accessibility_services
adb logcat -d -b crash > shots/crash.txt
if grep -q $P shots/crash.txt; then cat shots/crash.txt; BAD=1; fi
exit $BAD
