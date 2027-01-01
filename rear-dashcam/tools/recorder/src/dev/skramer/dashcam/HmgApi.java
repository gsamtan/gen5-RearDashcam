package dev.skramer.dashcam;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * HMG-API's daemon, through its command-line client. It knows this process (and what it runs) by
 * its session as the mod's service, also after Main.dropRoot.
 */
final class HmgApi {
    private HmgApi() {}

    static final String MOD = "rear-dashcam";

    /** Runs hmgapid with args. Its output, trimmed; or "failed: ..." if it can't run or takes over timeoutMs. */
    static String run(long timeoutMs, String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add("hmgapid");
        cmd.addAll(Arrays.asList(args));
        final Process p;
        try {
            p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        } catch (Exception e) {
            return "failed: " + e;
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final CountDownLatch done = new CountDownLatch(1);
        Thread t = new Thread("hmgapid") {
            @Override
            public void run() {
                try (InputStream in = p.getInputStream()) {
                    byte[] b = new byte[1024];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                    p.waitFor();
                } catch (Exception e) {
                    // destroyed after a timeout
                }
                done.countDown();
            }
        };
        t.setDaemon(true);
        t.start();
        boolean finished = false;
        try {
            finished = done.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!finished) {
            p.destroy();
            return "failed: no answer in " + timeoutMs + " ms";
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    /** A car command (mod.json "vehicle"). HMG-API refuses it until the owner allows it. */
    static String vehicle(long timeoutMs, String command, String arg) {
        return run(timeoutMs, "vehicle-do", command, arg);
    }

    static boolean ok(String answer) {
        return answer.equals("ok") || answer.startsWith("ok ");
    }
}
