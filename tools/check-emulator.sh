#!/usr/bin/env bash
# Run only on an empty Android Studio tablet emulator. Never use a release keystore.
set -euo pipefail
cd "$(dirname "$0")/.."
serial=${1:-}
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || { echo "Usage: bash tools/check-emulator.sh emulator-NNNN" >&2; exit 2; }
export ANDROID_SERIAL="$serial"
bt="$ANDROID_HOME/build-tools/35.0.0"
api="$ANDROID_HOME/platforms/android-35/android.jar"
root="$PWD"
tmp=$(mktemp -d)
cleanup() {
    if [[ -n ${server:-} ]]; then kill "$server" 2>/dev/null || true; fi
    if [[ -e "$tmp/reverse" ]]; then adb reverse --remove tcp:8006 || true; fi
    if [[ -e "$tmp/installed-test" ]]; then adb uninstall test.proxboard.android || true; fi
    if [[ -e "$tmp/installed-app" ]]; then adb uninstall space.calisil.proxboard || true; fi
    rm -rf "$tmp"
}
trap cleanup EXIT
[[ "$(adb shell -n getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || { echo "Emulator required"; exit 2; }
packages=$(adb shell -n pm list packages)
if grep -Eq '^package:(test.proxboard.android|space.calisil.proxboard)[[:space:]]*$' <<<"$packages"; then
    echo "Use a fresh AVD without ProxBoard installed." >&2
    exit 2
fi
# Build the app in isolation so that a signed local build cannot be overwritten.
mkdir -p "$tmp/project/tools" "$tmp/project/app" "$tmp/classes"
cp -R app/src app/build.gradle "$tmp/project/app/"
cp tools/build-apk.sh "$tmp/project/tools/"
env -u PROXBOARD_KEYSTORE -u PROXBOARD_PASSWORD HOME="$tmp" bash "$tmp/project/tools/build-apk.sh"
cd "$tmp"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$api:$bt/core-lambda-stubs.jar" -d classes "$root/tools/instrumentation/Verify.java"
(cd classes && zip -qr ../bytecode.jar .)
"$bt/d8" --min-api 26 --lib "$api" --output . bytecode.jar
"$bt/aapt2" link -I "$api" --manifest "$root/tools/instrumentation/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 35 -o probe.apk
zip -q probe.apk classes.dex
"$bt/zipalign" -f -p 4 probe.apk ready.apk
"$bt/apksigner" sign --ks "$tmp/.android/proxboard-test.keystore" --ks-pass pass:android --out test.apk ready.apk
openssl req -x509 -nodes -newkey rsa:2048 -days 1 -subj '/CN=localhost' -keyout test.key -out test.crt 2>/dev/null
pin=$(openssl x509 -in test.crt -noout -fingerprint -sha256 | cut -d= -f2)
echo totp > mode
python3 -B "$root/tools/mock_pve.py" --cert test.crt --key test.key --state mode 2>requests.log &
server=$!
sleep 1
kill -0 "$server" || { cat requests.log; exit 1; }
adb reverse --no-rebind tcp:8006 tcp:8006
touch reverse
adb install project/build/local/ProxBoard-*.apk
touch installed-app
adb install test.apk
touch installed-test
run_test() {
    adb shell -n am instrument -w -e pin "$pin" -e extended "$1" test.proxboard.android/.Verify | tee result.log |
        while IFS= read -r line; do
            line=${line%$'\r'}
            printf '%s\n' "$line"
            if [[ "$line" == *"result=MODE "* ]]; then
                echo "${line##* }" > mode.tmp
                mv mode.tmp mode
            fi
        done
}
run_test 2
grep -q 'result=ALL PROTECTION TESTS PASSED' result.log
run_test 3
grep -q 'result=ALL SESSION TESTS PASSED' result.log
if grep -Eq '"(POST|DELETE|PUT) /api2/json/nodes/' requests.log; then
    echo "Unexpected PVE mutation during protection checks" >&2
    exit 1
fi
adb shell -n pm clear space.calisil.proxboard
run_test 0
grep -q 'result=ALL TESTS PASSED' result.log
# Assert ordering at the HTTP boundary too. A cancelled, stale or failed action must not send a start.
python3 - <<'PY'
from pathlib import Path
import re
log = Path("requests.log").read_text()
actions = re.findall(r'POST /api2/json/nodes/atlas/lxc/101/status/(\w+) HTTP', log)
expected = ["reboot","suspend","resume","stop","stop","start","shutdown","start","stop","start"]
if actions != expected:
    raise SystemExit(f"Unexpected CT requests: {actions}")
for line in ["POST /api2/json/nodes/orion/qemu HTTP", "POST /api2/json/nodes/atlas/lxc HTTP",
             "POST /api2/json/nodes/atlas/qemu/103/status/reset HTTP"]:
    if log.count(line) != 1:
        raise SystemExit(f"Missing or repeated write: {line}")
print("Verified node selection and command order")
PY

# Start from the original guest inventory for the bilingual and deletion checks.
kill "$server"
wait "$server" || true
server=''
echo totp > mode
python3 -B "$root/tools/mock_pve.py" --cert test.crt --key test.key --state mode 2>extended.log &
server=$!
sleep 1
kill -0 "$server" || { cat extended.log; exit 1; }
run_test 1
grep -q 'result=ALL EXTENDED TESTS PASSED' result.log
python3 - <<'PY'
from pathlib import Path
import re
log = Path("extended.log").read_text()
deletions = re.findall(r'DELETE /api2/json/(\S+) HTTP/\S+" (\d+)',log)
expected = [("nodes/atlas/lxc/101","200"), ("nodes/atlas/qemu/105","403"),
            ("nodes/atlas/qemu/105","200"), ("nodes/atlas/lxc/101","200")]
if deletions != expected or log.count('"DELETE ') != len(expected):
    raise SystemExit(f"Unexpected delete attempts: {deletions}")
saves = re.findall(r'PUT /api2/json/(\S+) HTTP',log)
expected = ["nodes/atlas/lxc/101/config"]*5 + ["nodes/atlas/"+k for k in ("config","dns","time")]
if saves != expected:
    raise SystemExit(f"Unexpected settings updates: {saves}")
print("Verified guest and node writes, cancellation, stale settings, access denial and deletion")
PY
