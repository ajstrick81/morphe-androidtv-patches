package android.util;

import java.util.ArrayList;
import java.util.List;

/** Host stand-in for android.util.Log: records lines so tests can assert on them. */
public final class Log {
    public static final List<String> lines = new ArrayList<>();
    private static final boolean ECHO = System.getenv("PLUTO_TEST_VERBOSE") != null;

    private static int add(String level, String tag, String msg) {
        String line = level + "/" + tag + ": " + msg;
        lines.add(line);
        if (ECHO) System.out.println("    " + line);
        return 0;
    }

    public static int d(String tag, String msg) { return add("D", tag, msg); }
    public static int i(String tag, String msg) { return add("I", tag, msg); }
    public static int w(String tag, String msg) { return add("W", tag, msg); }
    public static int e(String tag, String msg) { return add("E", tag, msg); }
}
