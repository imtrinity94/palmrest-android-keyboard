#!/bin/bash
# Raw footage for the demo video: one made-up conversation on the cover screen and unfolded, and a clean picture of each layout.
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

# A made-up conversation, long enough to scroll.
NOW=$(adb shell date +%s | tr -d '\r'); AGO=10800
say() { AGO=$((AGO - 240)); adb shell "content insert --uri content://sms --bind address:s:5550104477 --bind type:i:$1 --bind read:i:1 --bind seen:i:1 --bind date:l:$((NOW - AGO))000 --bind body:s:'$2'"; }
say 1 "The book club starts at four today"
say 2 "Great, I finished the last chapter on the train"
say 1 "No spoilers please, I have ten pages left"
say 2 "My lips are sealed"
say 1 "We are in the big reading room upstairs"
say 2 "I will bring the coffee"
say 1 "One with milk for me, thank you"
say 2 "Noted"
adb emu sms send 5550104477 "Are you still coming to the library?"; sleep 2
adb emu sms send 5550104477 "I have kept you the seat by the window"; sleep 4

adb shell settings put system show_touches 1
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command $* >/dev/null; }
tidy() { demo enter; demo clock -e hhmm 1542; demo battery -e level 100 -e plugged false; demo notifications -e visible false; }
sms() { adb shell am start -a android.intent.action.SENDTO -d "smsto:5550104477" >/dev/null; sleep 6; }

# Runs on the device. curve: a finger that follows points at an even pace, whatever a single event costs.
cat > /tmp/lib.sh <<'LIB'
S0=${EPOCHREALTIME%.*}
ms() { E=$EPOCHREALTIME; F=1${E#*.}; T=$(( (${E%.*} - S0) * 1000 + (F - 1000000) / 1000 )); }
curve() {
  D=$1; shift; set -A PT -- "$@"; N=$(( $# / 2 )); C=0
  input motionevent DOWN ${PT[0]} ${PT[1]}
  ms; B=$T
  while :; do
    ms; I=$(( (T - B) * (N - 1) / D )); [ $I -ge $N ] && break
    input motionevent MOVE ${PT[$((I * 2))]} ${PT[$((I * 2 + 1))]}; C=$((C + 1))
  done
  input motionevent MOVE ${PT[$((N * 2 - 2))]} ${PT[$((N * 2 - 1))]}
  input motionevent UP ${PT[$((N * 2 - 2))]} ${PT[$((N * 2 - 1))]}
  echo "curve: $C events in $D ms"
}
keys() { while [ $# -gt 0 ]; do input tap $1 $2; sleep .22; shift 2; done; }
LIB
# points x y dx dy r: from x y, drifting by dx dy, with one round loop of size r on the way
points() { awk -v x=$1 -v y=$2 -v dx=$3 -v dy=$4 -v r=$5 'BEGIN{n=160;for(i=0;i<n;i++){t=i/(n-1);e=t*t*(3-2*t);a=2*3.14159265*e;printf "%d %d ",x+dx*e+r*sin(a),y+dy*e+r*.6*(1-cos(a))}}'; }
film() { # name, scene
  cat /tmp/lib.sh "$2" > /tmp/run.sh; adb push /tmp/run.sh /data/local/tmp/run.sh >/dev/null
  adb shell screenrecord --time-limit 60 --bit-rate 16000000 /sdcard/$1.mp4 & REC=$!
  sleep 2; adb shell sh /data/local/tmp/run.sh | tee -a shots/film.txt; sleep 1
  adb shell pkill -INT screenrecord; wait $REC; sleep 2; adb pull /sdcard/$1.mp4 shots/$1.mp4
}

# The cover screen: letters, then the trackpad in their place, then the letters again.
adb shell wm size 1080x2520; sleep 5
sms; maybe "Use Messages without"; maybe "OK"; sms
if [ -n "$(where 'Save (555)')" ]; then
  XY=$(dump | grep -iE 'content-desc="(dismiss|close)' | head -1 | middle); echo "Banner closes at $XY"; adb shell input tap ${XY:-1006 362}; sleep 2
fi
tidy; edit 520 2350; sleep 2; shot cover-empty
cat > /tmp/a.sh <<SCENE
sleep 1
keys 915 1890 753 2171 636 2317 859 2171 595 1890 636 2317
sleep .8
input tap 847 1638; sleep 1
curve 2600 $(points 560 1800 120 40 170)
sleep .4
curve 1800 $(points 640 1830 -270 130 60)
sleep .7
input tap 500 2000; sleep 1.8
input tap 847 1638; sleep .9
keys 164 1890 110 2032 595 1890
sleep 1.5
SCENE
film cover /tmp/a.sh; shot cover-after
sleep 8; shot cover-letters
adb shell input tap 847 1638; sleep 1; adb shell input swipe 400 1900 520 1860 900; sleep .5; shot cover-trackpad
adb shell input tap 847 1638; sleep 2

# Unfolded: keys and trackpad side by side.
adb shell wm size 1968x2184; sleep 6; tidy
sms; edit 1400 2000; adb shell input keyevent 123; sleep 7; shot unfolded-start
cat > /tmp/b.sh <<SCENE
sleep 1.2
keys 561 1988 726 1857 946 1595 179 1595
sleep 1
curve 3000 $(points 1420 1600 190 -40 120)
sleep .4
curve 2200 $(points 1450 1640 230 -10 50)
sleep .7
input tap 1550 1700; sleep 1.8
input swipe 1907 1500 1907 1800 1100; sleep 2
input swipe 1907 1800 1907 1500 1100; sleep 2
SCENE
film unfolded /tmp/b.sh; shot unfolded-after
sleep 8; shot unfolded-both
adb shell input swipe 1298 2107 1298 2107 1000; sleep 7; shot unfolded-terminal
adb logcat -d -b crash > shots/crash.txt
if grep -q $P shots/crash.txt; then cat shots/crash.txt; BAD=1; fi
exit $BAD
