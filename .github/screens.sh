set -e
P=com.merqace.moneymanager
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
mkdir -p shots
(adb logcat -s Walkthrough:I AndroidRuntime:E DEBUG:F libc:F > shots/live.txt) &
timeout 420 adb shell am instrument -w -e notClass app.moneymanager.ShotsTest $P.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt || true
mkdir -p shots
timeout 60 adb pull /sdcard/Android/data/$P/files/shots/. shots/ || true
timeout 60 adb exec-out screencap -p > shots/zz-last.png || true
timeout 60 adb shell run-as $P kill -3 $(adb shell pidof $P) || true; sleep 2; timeout 60 adb logcat -d | grep -A60 "\"main\" prio" | tail -90 > shots/stack.txt || true
timeout 60 adb logcat -d -s Walkthrough AndroidRuntime TestRunner ActivityManager:E | tail -n 200 > shots/log.txt || true
cp result.txt shots/result.txt
tail -n 15 shots/live.txt
OK=$(grep -c "^OK" result.txt || true)

timeout 60 adb uninstall $P.test
timeout 60 adb uninstall $P
keytool -genkeypair -keystore test.keystore -storepass android -keypass android -alias test -keyalg RSA -validity 30 -dname CN=test
SIGNER=$(ls -d $ANDROID_HOME/build-tools/*/apksigner | tail -1)
$SIGNER sign --ks test.keystore --ks-pass pass:android --out release.apk app/build/outputs/apk/release/app-release-unsigned.apk
timeout 60 adb install release.apk
adb logcat -c
open() { adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 6; }
snap() { adb exec-out screencap -p > "shots/release-$1.png"; }
open; snap 1
for i in 1 2 3 4 5 6 7; do adb shell input tap 540 2157; sleep 2; done
snap 2
adb shell input tap 540 2211; sleep 1
adb shell input tap 400 1721; sleep 2
adb shell input tap 540 1740; adb shell input tap 540 2027; sleep 1
snap 3
adb shell input tap 540 2187; sleep 3
snap 4
adb shell am force-stop $P
open; snap 5
sleep 7; snap 6
adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 5; adb shell dumpsys gfxinfo $P | grep -E 'Total frames|50th|90th' > shots/frames.txt
adb shell dumpsys jobscheduler | grep -E "JOB .*$P|JOB .*workmanager|Minimum latency|PERIODIC" | head -n 12 > shots/jobs.txt || true
adb shell cmd appops get $P >/dev/null || true
ID=$(adb shell dumpsys jobscheduler | grep -oE "JOB [^ ]*$P[^ ]*|JOB .*: [0-9a-f]+ .*$P.*" | head -n 1); echo "$ID" >> shots/jobs.txt
adb logcat -d -s AndroidRuntime:E > shots/release-log.txt
adb shell pidof $P
! grep -q "FATAL" shots/release-log.txt

which mogrify || sudo apt-get install -y imagemagick >/dev/null
mogrify -format jpg -resize 540x -quality 88 shots/*.png && rm shots/*.png
[ "$OK" = 1 ]
