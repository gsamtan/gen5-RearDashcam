#!/system/bin/sh
# The helper that makes the camera's picture transparent while it records, so it doesn't cover
# Android Auto. It maps the display registers as root, drops to the system user, then sleeps on
# its socket. It puts the picture back when the recorder lets go or dies.
sleep 2   # don't spin if it keeps failing
cp "$HMGAPI_MOD_DIR/dashcam-overlay" "$HMGAPI_DATA/dashcam-overlay" || exit 1
chmod 755 "$HMGAPI_DATA/dashcam-overlay" || exit 1
exec "$HMGAPI_DATA/dashcam-overlay"
