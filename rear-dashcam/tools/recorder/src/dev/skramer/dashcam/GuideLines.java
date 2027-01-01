package dev.skramer.dashcam;

import android.os.SystemClock;
import java.io.File;
import java.io.IOException;

/**
 * Keeps the rear camera's parking guide lines out of the recordings. The camera draws them into
 * its video itself, so they're switched off while recording (the camera settings' parking
 * guidance switch) and back on when the camera is handed to the reverse view.
 * <p>
 * The car's parking service sometimes drops a request that comes soon after another (on, then
 * off, on a quick restart), and still reports success. So nothing here trusts a request, or a
 * reading taken right after one: the marker file says the driver has the lines on and we're the
 * ones turning them off. It's made when we first find them on, and removed only once they've
 * been seen back on, which is checked, and asked again, in the background. It outlives a crash or
 * a kill, so the next recorder (Main) puts them back.
 * <p>
 * The changes go through HMG-API's guide_lines command, which needs the owner's OK once, and
 * keeps the lines' stock state itself: it puts them back when the mod is turned off or removed.
 * It sends the car one request and doesn't check, so restore does, and if the car dropped it,
 * asks the car directly: only ever for "on", what the driver had.
 */
final class GuideLines {
    /** After turning them back on: check every CHECK_MS, asking again, up to TRIES times. */
    private static final long CHECK_MS = 500;
    private static final int TRIES = 6;
    private static final long HIDE_TIMEOUT_MS = 2500, AGAIN_TIMEOUT_MS = 400;

    private final File marker;
    /** A session wants them off. */
    private volatile boolean hidden;
    /** Bumped by each hide and restore, which cancels the check of the one before. Guarded by this. */
    private int generation;
    private String lastRefusal;

    GuideLines(Config config) {
        marker = new File(config.stateDir, "guidelines-hidden");
    }

    /** Turns the lines off if the driver has them on. True if it did (the camera takes a few frames to follow). */
    synchronized boolean hide() {
        generation++;
        if (!marker.isFile()) {
            Integer state = Car.guideLines();
            if (state == null || state != Car.GUIDE_LINES_ON) {
                Log.i("guide lines " + (state == null ? "unknown" : "already off") + "; leaving them");
                return false;  // off in the car's settings, or the car can't say
            }
            try {
                if (!marker.createNewFile() && !marker.isFile()) throw new IOException("can't create " + marker);
            } catch (IOException e) {
                Log.e("not hiding the guide lines", e);  // they couldn't be put back after a crash
                return false;
            }
        }
        hidden = true;
        String answer = HmgApi.vehicle(HIDE_TIMEOUT_MS, "guide_lines", "off");
        if (HmgApi.ok(answer)) {
            Log.i("guide lines off");
            return true;
        }
        if (!answer.equals(lastRefusal)) Log.w("recording with the guide lines on: " + answer);
        lastRefusal = answer;
        hidden = false;
        return false;  // the marker stays: restore checks they're on
    }

    /** While hidden: if they read on again (a dropped request), asks again. True if it asked. */
    boolean keepOff() {
        if (!hidden || !marker.isFile()) return false;
        Integer state = Car.guideLines();
        if (state == null || state != Car.GUIDE_LINES_ON) return false;
        // The camera is ours here, and its release may not wait long: a short timeout.
        boolean ok = HmgApi.ok(HmgApi.vehicle(AGAIN_TIMEOUT_MS, "guide_lines", "off"));
        Log.i(ok ? "guide lines read on again; turned them off again" : "guide lines read on again; can't turn them off");
        return true;
    }

    /**
     * Turns them back on if we turned them off, in the background (this runs while the camera is
     * being handed over), and checks that they are, asking again if not; the marker goes once
     * they read on.
     */
    void restore() {
        final int gen;
        synchronized (this) {
            hidden = false;
            if (!marker.isFile()) return;
            gen = ++generation;
        }
        Thread check = new Thread("guide lines") {
            @Override
            public void run() {
                synchronized (GuideLines.this) {
                    if (generation != gen) return;
                    String answer = HmgApi.vehicle(1000, "guide_lines", "restore");
                    Log.i("guide lines back on: " + answer);
                }
                for (int i = 0; i < TRIES; i++) {
                    SystemClock.sleep(CHECK_MS);
                    Integer state = Car.guideLines();
                    synchronized (GuideLines.this) {
                        if (generation != gen) return;  // hidden again since
                        if (state != null && state == Car.GUIDE_LINES_ON) {
                            marker.delete();
                            if (i > 0) Log.i("guide lines confirmed back on");
                            return;
                        }
                        Log.i("guide lines still read off; turning them on again");
                        Car.setGuideLines(Car.GUIDE_LINES_ON);
                    }
                }
                Log.w("can't confirm the guide lines are back on; trying again next time");
            }
        };
        check.setDaemon(true);
        check.start();
    }
}
