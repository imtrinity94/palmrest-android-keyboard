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
film() { adb shell screenrecord --time-limit 25 --bit-rate 16000000 /sdcard/$1.mp4 & REC=$!; sleep 3; play "$2"; sleep 1; adb shell pkill -INT screenrecord; wait $REC; sleep 2; adb pull /sdcard/$1.mp4 shots/$1.mp4; }
FAST="type 110 54 1890 1020 1890 110 2032 970 2032 270 1890 870 2172 54 1890 806 1890 378 2032 913 1890 160 1780 1020 1780 485 1780 810 1780"
for a in form; do adb install boxes/build/outputs/apk/$a/debug/boxes-$a-debug.apk; done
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
new() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10008000 -n com.example.boxes.form/com.example.boxes.Box --es k $1 >/dev/null; sleep 4; }
log() { echo "$1: $(adb logcat -d -s BOX:* | grep -v beginning | tail -${2:-1} | sed 's/.*BOX *: //' | tr '\n' ';')" | tee -a shots/said.txt; }
now() { sleep 1; shot "$1"; log "$1"; }
clip() { adb shell am start -n com.example.boxes.form/com.example.boxes.Box --es k message >/dev/null; }
look() { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 4; for n in 1 2 3 4 5 6 7 8 9 10 11 12 13 14; do [ -n "$(where "$1")" ] && break; adb shell input swipe 300 1500 300 700 400; sleep 1; done; sleep 1; tap "$1"; }
t() { while [ $# -gt 1 ]; do adb shell input tap $1 $2; shift 2; sleep .15; done; sleep .5; }
BIRTH="646 2172 806 1890 378 1890 485 1890 645 2032"; UBIRTH="686 1640 930 1380 437 1380 562 1380 756 1510"; HAPPY="645 2032 110 2032 1020 1890 1020 1890 592 1890"
foc() { adb shell dumpsys window | tr -d '\r' | grep -E 'mCurrentFocus|mFocusedApp' | head -2 | sed "s/^ */$1: /" >> shots/win.txt; adb shell dumpsys input_method | grep -m2 -E 'mInputShown|mServedView' | sed "s/^ */$1: /" >> shots/win.txt; }
see() { sleep 2; shot $1; foc $1; echo "$1: $(adb logcat -d -s BOX | tail -1)" >> shots/said.txt; }
where2() { dump > /tmp/u.txt; grep -oE 'text="[^"]{2,}".*bounds="[^"]*"' /tmp/u.txt | head -20 >> shots/win.txt; }
trial() { N=$1; K=$2; adb shell am force-stop com.example.boxes.form; adb shell am start -f 0x10008000 -n com.example.boxes.form/com.example.boxes.Box --es k $K >/dev/null; sleep 5; see $N-0-alone
  adb shell am start -f 0x10008000 -n $P/.SideActivity --es with com.example.boxes.form/com.example.boxes.Box >/dev/null; sleep 7; see $N-1-beside
  adb shell dumpsys activity activities | tr -d '\r' | grep -E 'mBounds=|ActivityRecord\{' | grep -A1 -B1 -E 'boxes|Side' | head -8 | sed "s/^ */$N split: /" >> shots/win.txt
}
taps() { for p in "$@"; do adb shell input tap $p; sleep .5; done; }

key() { adb logcat -d -s KEYS | tail -1 | grep -oE " $1=[0-9]+,[0-9]+" | head -1 | sed 's/.*=//;s/,/ /'; }
k() { for q in "$@"; do XY=$(key $q); [ -n "$XY" ] && adb shell input tap $XY || echo "no key $q" >> shots/said.txt; sleep .7; done; }
card() { adb logcat -d -s CARD | tail -1 | tr -d '\r' | sed 's/.*: //'; }
bar() { card | awk -v w=$1 '{x=w=="dock"?$1+63:w=="close"?$1+$3-63:w=="clear"?$1+$3-189:$1+$3/2-58; print int(x), int($2+45)}'; }
corner() { card | awk '{print int($1+$3-45), int($2+$4-29)}'; }
wins() { adb shell dumpsys activity activities | tr -d '\r' | grep -E 'mBounds=|ActivityRecord\{' | grep -A1 -B1 -E 'boxes|Side|Split' | head -8 | sed "s/^ */$1: /" >> shots/win.txt; }
start() { adb shell am force-stop com.example.boxes.form; new $1; }
float() { N=$1
  start message; see $N-0-start; k c58; see $N-1-chooser; k c59; see $N-2-float; echo "$N card $(card)" >> shots/said.txt
  k h i c4 t; see $N-3-typed
  set -- $(bar move); adb shell input swipe $1 $2 $(($1+${DX:-0})) $(($2-500)) 600; sleep 1; echo "$N moved $(card)" >> shots/said.txt; k t h; see $N-4-moved
  set -- $(corner); adb shell input swipe $1 $2 $(($1-${RX:-150})) $(($2-120)) 600; sleep 1; echo "$N smaller $(card)" >> shots/said.txt; k t h; see $N-5-smaller
  set -- $(corner); adb shell input swipe $1 $2 $(($1+220)) $(($2+220)) 600; sleep 1; echo "$N bigger $(card)" >> shots/said.txt; k t h; see $N-6-bigger
  adb shell input tap $(bar clear); adb shell input tap $(bar clear); see $N-7-clear; adb shell input tap $(bar clear); adb shell input tap $(bar clear)
  k c8; see $N-8-emoji; k c7; k c21; see $N-9-pad; k c21
  adb shell input tap $(bar close); see $N-a-closed; start message; see $N-b-again; adb shell input tap $(bar dock); see $N-c-docked; k h i; see $N-d-typed
}
beside() { N=$1; KIND=$2; start $KIND; see $N-0-start; k c58 c9; sleep 7; see $N-1-split; wins $N; k h i t; see $N-2-typed
  set -- $(key pad); adb shell input swipe $1 $2 $(($1-100)) $(($2+60)) 400; sleep 1; adb shell input tap $1 $2; see $N-3-click; k h i; see $N-4-typed
  [ $N = tall ] && { adb shell input swipe 984 1092 984 1350 900; see $N-4b-divider; k t; see $N-4c-typed; adb shell input swipe 984 1350 984 800 900; see $N-4d-divider; k h; see $N-4e-typed; }
  k c29; sleep 2; see $N-5-closed; start $KIND; k t; see $N-6-after; }
for n in 1 2 3; do adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme; sleep 3; done
size 1080x2400; sleep 6
[ $DEV = a11 ] && { adb shell am start -f 0x10008000 -n $P/.SetupActivity >/dev/null; sleep 3; for n in 1 2 3 4 5 6; do [ -n "$(where Float)" ] && break; adb shell input swipe 540 1700 540 900 500; sleep 1; done; shot settings; DX=0 RX=150 float old; }
[ $DEV = a13 ] && { beside phone message; DX=0 RX=150 float mid; }
[ $DEV = a16 ] && beside phone message
adb logcat -d -b crash > shots/crash.txt; adb logcat -d | grep -E 'SPLIT|djacent|START u0|logEnter|logExit|Toast' > shots/split.txt
exit 0
