package dev.skramer.dashcam;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Whose turn it is with the rear camera, among HMG-API's mods, and whether the owner has allowed
 * this one to use it at all: no "ok" means the camera isn't opened. The car's own reverse view
 * doesn't ask; Guard gives way to it.
 */
final class CameraTurn {
    private CameraTurn() {}

    private static final long TIMEOUT_MS = 2500;
    /** One at a time, in order, so a release can't overtake a later take. */
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "camera turn");
            t.setDaemon(true);
            return t;
        }
    });
    private static String lastRefusal;
    private static boolean told;

    /** Before opening the camera, never while holding it: this can take a moment. */
    static boolean take() {
        String answer;
        try {
            answer = QUEUE.submit(new java.util.concurrent.Callable<String>() {
                @Override
                public String call() {
                    return HmgApi.vehicle(TIMEOUT_MS, "rear_camera", "take");
                }
            }).get();
        } catch (Exception e) {
            answer = "failed: " + e;
        }
        if (HmgApi.ok(answer)) {
            lastRefusal = null;
            return true;
        }
        if (!answer.equals(lastRefusal)) Log.w("not opening the camera: " + answer);
        lastRefusal = answer;
        if (!told && answer.contains("owner")) {
            told = true;
            Notify.toast("Rear Dashcam isn't recording: allow its rear camera command in HMG-API, Mods");
        }
        return false;
    }

    /** After letting go of the camera. Doesn't wait. */
    static void release() {
        QUEUE.execute(new Runnable() {
            @Override
            public void run() {
                HmgApi.vehicle(TIMEOUT_MS, "rear_camera", "release");
            }
        });
    }
}
