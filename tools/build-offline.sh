#!/bin/bash
# Builds a TEST APK, signed with a throwaway key made on this machine. It will not install over a released version.
# Works with Ubuntu's own packages, for machines that cannot reach Google's servers:
# apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 android-framework-res
set -e
cd "$(dirname "$0")/.."
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
VN=$(grep -oP "versionName = \"\K[^\"]+" app/build.gradle.kts); VC=$(grep -oP "versionCode = \K[0-9]+" app/build.gradle.kts)
O=build/offline; rm -rf $O; mkdir -p $O/classes $O/stubs $O/gen dist
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar; FW=/usr/share/android-framework-res/framework-res.apk
sed "s|<manifest |<manifest package=\"com.imtrinity94.palmrest\" android:versionCode=\"$VC\" android:versionName=\"$VN\" |" app/src/main/AndroidManifest.xml | sed "s|<queries>|$(grep uses-permission app/src/direct/AndroidManifest.xml \| tr -d '\n')<queries>|" > $O/AndroidManifest.xml
aapt package -f -m -A app/src/main/assets -J $O/gen -M $O/AndroidManifest.xml -S app/src/main/res -I $FW --min-sdk-version 28 --target-sdk-version 36 -F $O/raw.apk
javac -nowarn -source 8 -target 8 -bootclasspath $JAR -d $O/stubs $(find tools/stubs -name '*.java') 2>&1 | grep -v -i "warning\|^Note" || true
javac -nowarn -source 8 -target 8 -bootclasspath $O/stubs:$JAR -d $O/classes $(find app/src/main/java -name '*.java') 2>&1 | grep -v -i "warning\|^Note" || true
[ -f $O/classes/com/imtrinity94/palmrest/PalmrestIme.class ]
dalvik-exchange --dex --min-sdk-version=26 --output=$O/classes.dex $O/classes
(cd $O && aapt add raw.apk classes.dex > /dev/null)
zipalign -f 4 $O/raw.apk $O/aligned.apk
K=build/test-key.jks
[ -f $K ] || keytool -genkeypair -keystore $K -alias test -keyalg RSA -keysize 2048 -validity 12000 -storepass testing -keypass testing -dname "CN=Palmrest test" 2>/dev/null
apksigner sign --ks $K --ks-pass pass:testing --min-sdk-version 28 --v2-signing-enabled true --v4-signing-enabled false --out dist/Palmrest-$VN-test.apk $O/aligned.apk
apksigner verify --verbose --min-sdk-version 28 dist/Palmrest-$VN-test.apk | head -5
ls -la dist
