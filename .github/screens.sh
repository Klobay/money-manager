set -e
P=com.merqace.moneymanager
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
adb shell am instrument -w $P.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt || true
mkdir -p shots
adb pull /sdcard/Android/data/$P/files/shots/. shots/ || true
adb logcat -d -s Walkthrough AndroidRuntime | tail -n 200 > shots/log.txt || true
for f in shots/*.png; do convert "$f" -resize 540x "${f%.png}.jpg" && rm "$f"; done || true
ls -la shots
grep -q "^OK" result.txt
