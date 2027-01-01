package dev.skramer.dashcam;
import java.io.File;
import java.nio.file.*;
import java.util.List;
public final class PortTest {
    static final Path D = Paths.get(System.getenv("FAKE"));
    static void set(String f, String v) throws Exception { Files.write(D.resolve(f), v.getBytes()); }
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "ok    " : "FAIL  ") + what); if (!ok) failed++; }
    static boolean marker() { return new File(D.toFile(), "guidelines-hidden").exists(); }
    public static void main(String[] a) throws Exception {
        GuideLines g = new GuideLines(new Config());
        set("mode", "ok"); set("lines", "2");
        check("lines on: hidden for recording", g.hide() && Car.guideLines() == 1 && marker());
        long t = System.nanoTime(); g.restore(); long ms = (System.nanoTime() - t) / 1000000;
        check("restore doesn't hold up the camera handover (" + ms + " ms)", ms < 100);
        Thread.sleep(1500);
        check("lines back on for reverse, without a direct request", Car.guideLines() == 2 && !marker() && Car.direct == 0);
        set("mode", "drop"); // the car ignores the restore request
        set("lines", "2"); set("mode", "ok"); g.hide(); set("mode", "drop"); g.restore(); Thread.sleep(2000);
        check("a dropped restore is noticed and the lines still come back", Car.guideLines() == 2 && !marker() && Car.direct > 0);
        set("mode", "ok"); set("lines", "1");
        check("lines off in the car's settings: left alone", !g.hide() && !marker()); g.restore(); Thread.sleep(700);
        check("... and not turned on afterwards", Car.guideLines() == 1);
        set("lines", "2"); g.hide(); g.restore(); g.hide(); Thread.sleep(1500);
        check("restore then hide at once: recording wins", Car.guideLines() == 1); g.restore(); Thread.sleep(1500);
        check("... and they come back after", Car.guideLines() == 2);
        set("mode", "deny");
        check("owner said no to guide lines: recording goes on with them", !g.hide() && Car.guideLines() == 2);
        check("owner said no to the camera: not opened", !CameraTurn.take() && !CameraTurn.take());
        check("... and told once", Notify.toasts == 1);
        set("mode", "hang"); t = System.nanoTime();
        check("HMG-API doesn't answer: not opened, and bounded", !CameraTurn.take() && (System.nanoTime() - t) / 1e9 < 4);
        set("mode", "ok"); check("allowed: opened", CameraTurn.take());
        CameraTurn.release(); check("release then take, in order", CameraTurn.take()); 
        List<String> l = Files.readAllLines(D.resolve("calls"));
        check("the last calls are take, release, take", l.subList(l.size() - 3, l.size()).toString().equals("[rear_camera take, rear_camera release, rear_camera take]"));
        System.exit(failed == 0 ? 0 : 1);
    }
}
