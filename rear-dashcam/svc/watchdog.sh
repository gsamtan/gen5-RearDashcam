#!/system/bin/sh
# Kills the recorder if its heartbeat stops. While it holds the camera the car's reverse view
# can't open, so a hung recorder must not stay alive. The recorder handles a slow camera release
# itself; this is the backstop. hmgapid starts it again.
BEAT="${HMGAPI_DATA%/*}/recorder/heartbeat"
last=
same=0
while true; do
    sleep ${WATCHDOG_INTERVAL:-2}
    beat=$(cat "$BEAT" 2>/dev/null) || continue
    if [ "$beat" != "$last" ]; then
        last=$beat
        same=0
        continue
    fi
    same=$((same + 1))
    [ $same -ge 3 ] || continue
    pid=${beat%% *}
    case "$pid" in ''|*[!0-9]*) continue ;; esac
    # It names itself "dashcam", so a pid used again isn't mistaken for it.
    case "$(cat /proc/$pid/cmdline 2>/dev/null)" in dashcam*) ;; *) continue ;; esac
    echo "no heartbeat from recorder $pid; killing it"
    kill -9 $pid
    same=0
done
