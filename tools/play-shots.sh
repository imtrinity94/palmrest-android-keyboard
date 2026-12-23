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
app() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3; }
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
adb shell input tap 847 1638; sleep 2; shot 10-pad
adb shell input swipe 300 2100 450 1850 900; sleep 1; adb shell input swipe 600 1850 420 2000 900; sleep 1; shot 11-pointer
adb shell input tap 450 1950; sleep 2; adb shell input swipe 1010 2050 1010 1800 500; sleep 3; shot 12-scrolled
adb shell pkill -INT screenrecord; wait $REC; sleep 2; adb pull /sdcard/v.mp4 shots/consent.mp4
# The pictures for the store page. Made-up people and messages only.
adb root; adb wait-for-device; sleep 3
adb shell 'echo "chrome --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome; adb shell pm grant com.android.chrome android.permission.POST_NOTIFICATIONS
V=$(curl -fsSL https://f-droid.org/api/v1/packages/com.termux | grep -oP '"suggestedVersionCode":\s*\K[0-9]+')
curl -fsSL -o /tmp/termux.apk "https://f-droid.org/repo/com.termux_$V.apk" && adb install -r -g /tmp/termux.apk
F=/data/data/$P/shared_prefs/palmrest.xml
adb shell cat $F
adb emu sms send 5550104477 "Are you still coming to the library?"; adb emu sms send 5550104477 "I have kept you the seat by the window"; sleep 3
edit() { XY=$(dump | grep 'class="android.widget.EditText"' | tail -1 | grep -oE 'bounds="[^"]*"' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'); adb shell input tap ${XY:-$1 $2}; sleep 3; }
swipe() { adb shell input swipe $1 $2 $3 $4 400; sleep 1; }
sms() { adb shell am start -a android.intent.action.SENDTO -d "smsto:5550104477" >/dev/null; sleep 5; }
web() { adb shell am start -a android.intent.action.VIEW -d "https://palmrest-keyboard.vercel.app" com.android.chrome >/dev/null; sleep 9; }
contact() { adb shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact --es name "Asha" >/dev/null; sleep 5; [ -n "$(where "More details")" ] && tap "More details"; sleep 2; tap "Add phone"; tap "Phone"; sleep 2; }
size() { adb shell wm size $1; adb shell wm density $2; sleep 5; }
size 1080x1920 420
sms; edit 520 1774; adb shell input text "On%smy%sway"; sleep 1; shot 30-phone-sms
contact; shot 32-phone-numbers; sms; edit 520 1774
adb shell input tap 845 1038; sleep 2; swipe 400 1300 300 1200; shot 31-phone-pad
web; shot 33-phone-web; adb shell input tap 1040 1040; sleep 2; shot 34-phone-float
app; shot 35-phone-app
size 2560x1440 320
sms; tap "Use Messages without"; sleep 3; sms; edit 1700 1340; shot 40-tablet-sms; swipe 2000 1100 1800 1000; shot 41-tablet-pointer
web; shot 42-tablet-web; adb shell input tap 2495 777; sleep 2; shot 43-tablet-float
contact; shot 44-tablet-numbers
size 1968x2184 420
sms; edit 1000 2000; shot 50-fold-sms; swipe 1650 1700 1500 1550; shot 51-fold-pointer
contact; shot 52-fold-numbers
web; shot 53-fold-web
size 1968x2184 420
adb shell am start -n com.termux/.app.TermuxActivity >/dev/null; sleep 25; shot 54-fold-termux0
adb shell input tap 900 1000; sleep 3; adb shell input text "uname%s-o"; adb shell input keyevent 66; sleep 2; shot 55-fold-termux
adb shell "sed -i 's|</map>|<set name=\"termApps\"><string>com.termux</string></set></map>|' $F"; adb shell am crash $P; sleep 4
adb shell settings put secure enabled_accessibility_services $P/$P.PointerService; adb shell settings put secure accessibility_enabled 1; adb shell ime set $P/.PalmrestIme; adb logcat -c; sleep 2
adb shell am start -n com.termux/.app.TermuxActivity >/dev/null; sleep 3; adb shell input tap 900 700; sleep 3; shot 56-fold-terminal
size 2560x1440 320; adb shell input tap 900 500; sleep 3; shot 57-tablet-terminal
adb shell pm list packages | grep -iE 'termin|calc|docs|calendar|chrome|messag|contact'
adb shell dumpsys input_method | grep -iE "mCurMethodId|mInputShown" | head; adb shell settings get secure enabled_accessibility_services
adb logcat -d -b crash > shots/crash.txt
if grep -q $P shots/crash.txt; then cat shots/crash.txt; BAD=1; fi
exit $BAD
