#!/system/bin/sh
# The recorder (dashcam.jar under app_process). It starts as root, to read the steering wheel's
# keys, then switches itself to the system user (Main.dropRoot). hmgapid starts it again when it
# exits, and stops it when the mod is turned off.
sleep 2   # don't spin if it keeps failing at startup
# This service's folder is made for root alone. The recorder writes its state here as the system
# user, and the Dashcam app reads the status and heartbeat files (711: it can't list the folder).
chown 1000:1000 "$HMGAPI_DATA" || echo "can't hand over $HMGAPI_DATA"
chmod 711 "$HMGAPI_DATA" || echo "the Dashcam app won't see the recorder's status"
# The overlay helper first, so the camera's picture doesn't show over Android Auto at the start.
tries=0
while [ $tries -lt 12 ]; do
    grep -q '@dev.skramer.dashcam.overlay' /proc/net/unix && break
    tries=$((tries + 1))
    sleep 1
done
export CLASSPATH="$HMGAPI_MOD_DIR/dashcam.jar"
exec app_process /system/bin dev.skramer.dashcam.Main
