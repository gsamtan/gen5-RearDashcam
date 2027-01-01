#!/bin/sh
# The port's own logic on a PC: guide lines, camera permission, the watchdog. Not the camera: that needs a car.
set -eu
H=$(cd "$(dirname "$0")" && pwd); W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
mkdir -p "$W/bin" "$W/fake" "$W/c"
cat > "$W/bin/hmgapid" <<'F'
#!/bin/sh
echo "$2 $3" >> "$FAKE/calls"
case $(cat "$FAKE/mode") in
    deny) echo "refused: the owner hasn't allowed $2 for rear-dashcam yet"; exit 1 ;;
    hang) exec sleep 8 ;;
    drop) echo "ok"; exit 0 ;;
esac
case "$2 $3" in "guide_lines off") echo 1 > "$FAKE/lines" ;; "guide_lines restore") echo 2 > "$FAKE/lines" ;; esac
echo "ok $2 $3"
F
chmod +x "$W/bin/hmgapid"
S=$H/src/dev/skramer/dashcam
javac -nowarn -d "$W/c" $(find "$H/test" -name '*.java') "$S/HmgApi.java" "$S/CameraTurn.java" "$S/GuideLines.java" "$S/Log.java"
FAKE=$W/fake PATH=$W/bin:$PATH java -cp "$W/c" dev.skramer.dashcam.PortTest
# the watchdog: a live recorder is left alone, a wedged one is killed, another program never
mkdir -p "$W/run/recorder" "$W/run/watchdog"
cp "$(command -v sleep)" "$W/bin/dashcam"
start() { (cd "$W/bin" && PATH=$W/bin:$PATH exec dashcam 30) & R=$!; }
start
HMGAPI_DATA=$W/run/watchdog WATCHDOG_INTERVAL=0.2 sh "$H/../../svc/watchdog.sh" > "$W/dog" & DOG=$!
i=0; while [ $i -lt 12 ]; do i=$((i + 1)); echo "$R $i" > "$W/run/recorder/heartbeat"; sleep 0.15; done
kill -0 $R && echo "ok    watchdog leaves a live recorder alone"
sleep 1.5; if kill -0 $R 2>/dev/null; then echo "FAIL  wedged recorder still alive"; kill $DOG; exit 1; fi
echo "ok    watchdog kills a wedged recorder"
sleep 30 & O=$!; echo "$O 1" > "$W/run/recorder/heartbeat"; sleep 1.5
kill -0 $O && echo "ok    watchdog never kills another program"; kill $O $DOG
