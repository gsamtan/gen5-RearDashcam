package dev.skramer.dashcam;

/**
 * Settings: from --key=value arguments (svc/recorder.sh), then the owner's, in the HMG-API app.
 * The defaults are what the original dashcam was tested with.
 */
final class Config implements Cloneable {
    /** Where segments go. Recording waits until this is on a mounted drive. */
    String outDir = "/storage/usb0/Dashcam";
    /** The mount point that must appear in /proc/mounts before recording starts. */
    String mount = "/storage/usb0";
    /** Writable by the recorder: heartbeat file and scratch files. */
    String stateDir = System.getenv("HMGAPI_DATA");
    /**
     * Recording size; the camera hardware scales its picture to it. 720x480 is the analog
     * camera's own (NTSC, two 720x240 fields): anything bigger is only upscaled, for more CPU and
     * no more detail.
     */
    int width = 720;
    int height = 480;
    /**
     * The camera delivers 60 fps; frames are dropped down to this rate. Each frame kept costs a
     * copy out of uncached memory (about 23 ms at 720x480), so this is what sets the CPU load.
     */
    int fps = 20;
    /** About 1.35 GB an hour. */
    int bitrate = 3_000_000;
    int segmentSeconds = 60;
    /** Oldest segments are deleted to keep at least this share of the drive free. */
    int minFreePercent = 5;
    /** Flip the picture left to right: the backup camera sends a mirror image. */
    boolean mirror = true;
    /** Set if recordings come out with red and blue swapped. */
    boolean swapUv = false;
    /** Turn off the camera's parking guide lines while recording (the camera draws them into its frames). */
    boolean hideGuideLines = true;
    /**
     * "Input device name:key code" of the button that saves the last saveSeconds when pressed
     * four times quickly (the steering wheel's mute); empty turns it off. "auto" is the head
     * unit's own key device, named daudio_ plus its model (daudio_wp_daudioplus_neev23_us).
     */
    String saveButton = "auto:37";
    int saveSeconds = 120;
    /** Recording turned on in the app. */
    boolean enabled = true;
    /**
     * The Dashcam app's on/off switch (enabled=true or false), which only the app can write. The
     * recorder keeps a copy in stateDir, for while the app's file is missing.
     */
    String appConf = "/data/data/dev.skramer.dashcam.player.hmgapi/files/recorder.conf";

    static Config parse(String[] args) {
        Config c = new Config();
        for (String a : args) {
            int eq = a.indexOf('=');
            if (!a.startsWith("--") || eq < 0) throw new IllegalArgumentException("bad argument: " + a);
            String k = a.substring(2, eq), v = a.substring(eq + 1);
            switch (k) {
                case "out": c.outDir = v; break;
                case "mount": c.mount = v; break;
                case "state": c.stateDir = v; break;
                case "width": c.width = Integer.parseInt(v); break;
                case "height": c.height = Integer.parseInt(v); break;
                case "fps": c.fps = Integer.parseInt(v); break;
                case "bitrate": c.bitrate = Integer.parseInt(v); break;
                case "segment": c.segmentSeconds = Integer.parseInt(v); break;
                case "min-free-percent": c.minFreePercent = Integer.parseInt(v); break;
                case "mirror": c.mirror = Boolean.parseBoolean(v); break;
                case "swap-uv": c.swapUv = Boolean.parseBoolean(v); break;
                case "hide-guide-lines": c.hideGuideLines = Boolean.parseBoolean(v); break;
                case "save-button": c.saveButton = v; break;
                case "save-seconds": c.saveSeconds = Integer.parseInt(v); break;
                default: throw new IllegalArgumentException("unknown setting: " + k);
            }
        }
        // The hardware encoder won't start at a width that isn't a multiple of 16.
        if (c.width < 64 || c.height < 64 || c.width % 16 != 0 || c.height % 2 != 0) {
            throw new IllegalArgumentException("bad size: " + c.width + "x" + c.height + " (width must be a multiple of 16)");
        }
        if (c.stateDir == null) throw new IllegalArgumentException("no HMGAPI_DATA and no --state");
        return c;
    }

    /** With the owner's settings (settings.json), from HMG-API's JSON. What's missing or out of range keeps its default. */
    Config withOwnerSettings(String json) {
        Config c = copy();
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            c.hideGuideLines = o.optBoolean("hide_guide_lines", c.hideGuideLines);
            if (!o.optBoolean("save_button", true)) c.saveButton = "";
            c.saveSeconds = inRange(o.optInt("save_seconds", c.saveSeconds), 60, 600, c.saveSeconds);
            c.minFreePercent = inRange(o.optInt("min_free_percent", c.minFreePercent), 5, 50, c.minFreePercent);
        } catch (org.json.JSONException e) {
            Log.w("can't read the settings, using the defaults: " + json);
        }
        return c;
    }

    private static int inRange(int v, int min, int max, int otherwise) {
        return v >= min && v <= max ? v : otherwise;
    }

    /**
     * Overrides with the app's settings file, if there is one. Out-of-range values are ignored:
     * the file is the app's, but a bad value shouldn't stop the dashcam.
     */
    Config withAppSettings() {
        Config c = copy();
        java.io.File f = new java.io.File(appConf);
        if (!f.isFile()) f = savedSettings();
        if (!f.isFile()) return c;
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f))) {
            // Older apps also saved fps, bitrate, segment and minfree; those are fixed now.
            for (String line; (line = r.readLine()) != null; ) {
                if (line.trim().startsWith("enabled=")) c.enabled = Boolean.parseBoolean(line.trim().substring(8).trim());
            }
        } catch (java.io.IOException e) {
            Log.w("can't read " + appConf + ": " + e);
        }
        return c;
    }

    /** The recorder's copy of the app's settings. */
    java.io.File savedSettings() {
        return new java.io.File(stateDir, "settings");
    }

    Config copy() {
        try {
            return (Config) clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public String toString() {
        return width + "x" + height + "@" + fps + " " + bitrate / 1000 + " kbit/s, " + segmentSeconds
                + " s segments in " + outDir + " (keep " + minFreePercent + "% free)" + (mirror ? ", mirrored" : "")
                + (swapUv ? ", swap-uv" : "")
                + (hideGuideLines ? "" : ", guide lines left on")
                + (enabled ? "" : ", turned off");
    }
}
