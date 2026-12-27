set -e
P=com.merqace.moneymanager
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put global sysui_demo_allowed 1
sleep 4
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 0941
demo notifications -e visible false
demo network -e wifi show -e level 4 -e fully true
demo network -e mobile hide
demo battery -e level 100 -e plugged false
timeout 500 adb shell am instrument -w -e class app.moneymanager.ShotsTest $P.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt || true
mkdir -p raw docs/shots
timeout 60 adb pull /sdcard/Android/data/$P/files/site/. raw/ || true
which cwebp || sudo apt-get install -y webp >/dev/null
for f in raw/*.png; do
  n=$(basename "$f" .png)
  case $n in widget-*) cwebp -quiet -q 90 -alpha_q 100 "$f" -o "docs/shots/$n.webp" ;; *) cwebp -quiet -q 88 -resize 810 0 "$f" -o "docs/shots/$n.webp" ;; esac
done
ls -la docs/shots
grep -q "^OK" result.txt
