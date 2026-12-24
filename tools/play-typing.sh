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
layer() { echo "$V $1: $(adb shell dumpsys window windows | grep -A30 'Palmrest tools' | grep -oE ' frame=\[[^ ]*' | head -1) on $(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+')" | tee -a shots/layer.txt; }
size() { adb shell wm size $1; }
adb shell wm density 420; size 1080x2520; sleep 4; sms; maybe "Use Messages without"; maybe "OK"
go() { # version, apk
  V=$1; adb uninstall $P >/dev/null; adb install -r $2
  adb shell ime enable $P/.PalmrestIme; adb shell ime set $P/.PalmrestIme
  D=/data/data/$P; adb shell am force-stop $P
  U=$(adb shell stat -c %u $D | tr -d '\r')
  adb shell "mkdir -p $D/shared_prefs; echo '<?xml version=\"1.0\" encoding=\"utf-8\"?><map><boolean name=\"pointerAgreed\" value=\"true\" /></map>' > $D/shared_prefs/palmrest.xml; chown -R $U:$U $D/shared_prefs; restorecon -R $D/shared_prefs"
  adb shell settings put secure enabled_accessibility_services $P/$P.PointerService; adb shell settings put secure accessibility_enabled 1; adb shell ime set $P/.PalmrestIme; sleep 3
  size 1080x2520; sleep 3; sms; edit; sleep 3; layer cover; shot $V-1
  size 1968x2184; sleep 4; layer unfolded; shot $V-2
  size 1080x2520; sleep 1; layer "folded, 1 s"; sleep 3; layer "folded, 4 s"; shot $V-3
  edit; sleep 2; layer "folded, box tapped"; shot $V-4
  adb shell input text "abc"; adb shell input keycombination 113 29; adb shell input keycombination 113 31; sleep 1
  adb shell input keyevent 4; sleep 2; edit; sleep .3; layer "copied, opening"; sleep 2; layer "copied, open"; shot $V-5
  adb shell input keyevent 123; adb shell input tap 995 1525; sleep .5; layer "offer closed"; sleep 2; layer "offer closed, later"; shot $V-6
  adb shell input keyevent 67 67 67; adb shell input keyevent 4; sleep 1
}
go old /tmp/old.apk
go new app/build/outputs/apk/play/release/app-play-release.apk
adb logcat -d -b crash > shots/crash.txt
exit 0
