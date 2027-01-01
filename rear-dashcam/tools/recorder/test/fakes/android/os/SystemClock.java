package android.os;
public final class SystemClock { public static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } } }
