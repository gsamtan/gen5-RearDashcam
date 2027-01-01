package dev.skramer.dashcam;
import java.nio.file.*;
/** The car's guide-line switch is a file, which the fake hmgapid changes too. */
final class Car {
    static final int GUIDE_LINES_OFF = 1, GUIDE_LINES_ON = 2;
    static int direct;
    static Path f() { return Paths.get(System.getenv("FAKE"), "lines"); }
    static Integer guideLines() { try { return Integer.parseInt(new String(Files.readAllBytes(f())).trim()); } catch (Exception e) { return null; } }
    static boolean setGuideLines(int s) { direct++; try { Files.write(f(), ("" + s).getBytes()); } catch (Exception e) { return false; } return true; }
}
