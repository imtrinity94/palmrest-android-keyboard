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
c() { N=$1; shift; for l in "$@"; do play "$l"; done; sleep 1; shot $N; said $N; }
HEL="tap 645 2032 271 1890 966 2032"; HELLO="glide 900 645 2032 271 1890 966 2032 913 1890"

# Does the small pad come back after the keyboard?
frame() { adb shell dumpsys window windows | tr -d '\r' | awk -v t="$1" '/Window #/{on=index($0,t)>0} on&&match($0,/ frame=\[[-0-9]+,[-0-9]+\]\[[-0-9]+,[-0-9]+\]/){print substr($0,RSTART,RLENGTH);exit}' | tr -c '0-9\n-' ' '; }
at() { frame "Palmrest $1" | awk -v a="$2" -v b="$3" -v c="$4" -v e="$5" '{print int($1+($3-$1)*a+b), int($2+($4-$2)*c+e)}'; }
is() { K=no; adb shell dumpsys input_method | grep -q 'mInputShown=true' && K=yes; D=no; [ -n "$(frame "Palmrest pad")" ] && D=yes; F=no; [ -n "$(frame "Palmrest keys")" ] && F=yes
  G="keyboard=$K pad=$D"; [ "$G" = "keyboard=$2 pad=$3" ] && R=PASS || R=FAIL; echo "$R $S $1: $G floating=$F" | tee -a shots/said.txt; shot "$S-$(echo $1 | tr ' ' -)"; }
page() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3; for n in 1 2 3; do [ -n "$(box)" ] && break; adb shell input swipe 400 1500 400 1000 600; sleep 1; done
  Y=$(box | cut -d' ' -f2); [ -n "$Y" ] && adb shell input swipe 400 $Y 400 $1 1500; sleep 2; BX=$(box); sleep 4; }
box() { dump | grep 'class="android.widget.EditText"' | head -1 | middle; }
pad() { adb shell input tap $(at button .5 0 .5 0); sleep 2; }
field() { adb shell input tap $BX; sleep 3; }
back() { adb shell input keyevent 4; sleep 2; }
hidekey() { adb shell input tap $HK; sleep 2; }
x() { adb shell input tap $(at pad 1 -58 0 55); sleep 2; }
run() { S=$1; HK=$2; T=$3
  page $T; is "0 start" no no
  field; is "1 keyboard, no pad before" yes no; back; is "2 closed, still no pad" no no
  pad; is "3 pad opened" no yes; field; is "4 keyboard over pad" yes no; back; is "5 back gesture, pad returns" no yes
  field; hidekey; is "6 hide key, pad returns" no yes
  adb shell input tap $(at pad .4 0 .4 0); sleep 3; is "7 pad click on the box" yes no; back; is "8 closed again, pad returns" no yes
  adb shell input tap $(at pad .87 0 1 -55); sleep 3; is "9 Keys button" yes no; back; sleep 1; is "10 closed after Keys, pad returns" no yes
  field; adb shell input keyevent 3; sleep 3; is "11 went home, pad returns" no yes
  page $T; pad; x; is "12 pad closed with its x" no no; field; back; is "13 pad stays closed" no no
  field; hidekey; is "14 hide key, no pad" no no
  page $T; pad; field; adb shell input keyevent 26; sleep 3; adb shell input keyevent 224; sleep 2; adb shell wm dismiss-keyguard; sleep 3; is "15 after the screen was off" no no
  page $T; field; back; is "16 later, no pad" no no; }
for a in form fill; do adb install boxes/build/outputs/apk/$a/debug/boxes-$a-debug.apk; done
new() { adb shell am start -f 0x10008000 -n com.example.boxes.form/com.example.boxes.Box --es k $1 >/dev/null; sleep 4; }
log() { echo "$1: $(adb logcat -d -s BOX:* | grep -v beginning | tail -${2:-1} | sed 's/.*BOX *: //' | tr '\n' ';')" | tee -a shots/said.txt; }
now() { sleep 1; shot "$1"; log "$1"; }
clip() { adb shell am start -n com.example.boxes.form/com.example.boxes.Box --es k message >/dev/null; }
look() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 4; for n in 1 2 3 4 5 6 7 8 9 10 11 12 13 14; do [ -n "$(where "$1")" ] && break; adb shell input swipe 300 1500 300 700 400; sleep 1; done; sleep 1; tap "$1"; }
size 1080x2400; sleep 5; look "Remember and suggest my details"; shot a0-settings
size 1080x2520; sleep 6
adb shell settings put secure autofill_service com.example.boxes.fill/com.example.boxes.Fill; sleep 3
new code; sleep 2; adb shell dumpsys activity service $P/.PalmrestIme > shots/view.txt; now c1-code-unfolded; log c1 4; size 1080x2520; sleep 6; new code; sleep 2; now c2-code-cover; adb shell input tap 540 1330; now c3-code-tapped
adb shell settings delete secure autofill_service
# cover: tsv px = x*2.625, y = 2520-(361-y)*2.625
q() { L="tap"; for w in "$@"; do L="$L $(echo $w | awk -F, '{printf "%d %d", $1*2.625, 2520-(361-$2)*2.625}')"; done; play "$L"; }
A=43,175; H=246,175; E=104,121; L=368,175; AT=144,283; DOT=340,283; C=165,228; O=348,121; M=328,228
mail() { q $H $E $L $AT $H $DOT $C $O $M; }
new email; now a1-email-empty; for n in 1 2 3; do adb shell input tap 966 2032; sleep 1; done; log a1-slow-l-three-times; q $L; sleep 1; q $L $A $L $A; sleep 1; log a1-finger-l; new email; mail; now a2-email-typed-once
new email; now a3-second-visit; mail; now a4-typed-twice
new email; now a5-offered; q $H; now a6-narrowed; q 95,25; now a7-picked
new email; q 389,25; now a8-tools-back
new message; now a9-message; mail; new message; mail; new email; now a10-email-still-one
new password; mail; new password; mail; now a11-password
new email-private; now a12-private-offers; q $A; mail; new email-private; q $A; mail; new email; now a13-nothing-from-private
new name; q $H $E $L; now a14-name; new name; q $H $E $L; new name; now a15-name-offered; q 95,25; now a16-name-picked
num() { q 256,197 155,197 53,197 256,120 155,120 53,120 256,44 155,44 53,44 155,273; }
new phone; num; now a17-phone; new phone; num; new phone; now a18-phone-offered; q 85,25; now a19-phone-picked
adb shell am start -f 0x10008000 -n $P/.DetailsActivity >/dev/null 2>&1; sleep 2
size 1968x2184; sleep 6
u() { L="tap"; for w in "$@"; do L="$L $(echo $w | awk -F, '{printf "%d %d", $1*2.3654, 2184-(306-$2)*2.625}')"; done; play "$L"; }
new email; now b1-email; u 216,276; now b2-picked; new name; now b3-name; new phone; now b4-phone
new email; u 736,276; now b5-tools-back
adb shell settings delete secure autofill_service
adb shell am force-stop com.example.boxes.form; size 1080x2520
adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 4; sleep 1; look "My details"; sleep 1; shot d1-list; tap "Delete"; shot d2-deleted; tap "Delete all"; shot d3-empty
adb logcat -d -b crash > shots/crash.txt; adb logcat -d | grep -iE 'inline' | tail -40 > shots/inline.txt
exit 0
