package t.s;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;

import java.util.HashMap;

/**
 * Bookmarks and colours of the Android app, on a device or emulator. No AndroidX: a bare Instrumentation.
 * It erases the app's preferences, so run it on a test device only.
 */
public class UiTest extends Instrumentation {
    interface Case { void run() throws Throwable; }

    private final StringBuilder log = new StringBuilder();
    private int passed, failed;
    private M a;

    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }

    @Override public void onStart() {
        test("put: newest first, no duplicates", new Case() { public void run() throws Throwable {
            open(1, 0);
            a.put("bm", "gemini://a/", "A", 9999);
            a.put("bm", "gemini://b/", "B", 9999);
            a.put("bm", "gemini://a/", "A2", 9999);
            eq("=> gemini://a/ A2\n=> gemini://b/ B\n", a.lst("bm", "=> ", "\n"));
        } });
        test("put: title without line breaks, URL when there is none, limit", new Case() { public void run() throws Throwable {
            open(1, 0);
            a.put("bm", "gemini://a/", "two\nlines", 2);
            eq("gemini://a/ two lines;", a.lst("bm", "", ";"));
            a.put("bm", "gemini://b/", null, 2);
            a.put("bm", "gemini://c/", "C", 2);
            eq("gemini://c/ C;gemini://b/ gemini://b/;", a.lst("bm", "", ";"));
        } });
        test("del: only the exact URL", new Case() { public void run() throws Throwable {
            open(1, 0);
            a.put("bm", "gemini://a/", "A", 9999);
            a.put("bm", "gemini://a/x", "X", 9999);
            a.del("bm", "gemini://a/");
            eq("gemini://a/x X;", a.lst("bm", "", ";"));
            a.del("bm", "gemini://a/x");
            eq("(empty)\n", a.lst("bm", "", ";"));
        } });
        test("the star button toggles the bookmark", new Case() { public void run() throws Throwable {
            open(1, 0);
            onUi(new Case() { public void run() {
                a.cur.url = "gemini://star.example/";
                a.cur.ttl = "Star";
                a.st.performClick();
                truth(a.has("bm", "gemini://star.example/"), "not saved");
                eq("★\uFE0E", a.st.getText().toString());
                a.st.performClick();
                truth(!a.has("bm", "gemini://star.example/"), "not removed");
                eq("☆\uFE0E", a.st.getText().toString());
            } });
        } });
        test("bookmarks page and home page list them", new Case() { public void run() throws Throwable {
            open(1, 0);
            onUi(new Case() { public void run() {
                a.put("bm", "gemini://a.example/", "Capsule A", 9999);
                String[] fin = new String[5];
                truth(a.about("about:bookmarks", fin).toString().contains("Capsule A"), "about:bookmarks");
                eq("Bookmarks", fin[1]);
                truth(a.about("about:home", fin).toString().contains("Capsule A"), "home page");
            } });
        } });
        test("bookmarks survive a restart", new Case() { public void run() throws Throwable {
            open(1, 0);
            a.put("bm", "gemini://keep.example/", "Keep", 9999);
            close();
            launch();
            truth(a.has("bm", "gemini://keep.example/"), "lost");
        } });
        for (int i = 0; i < 6; i++) { // 5 wraps round to the first accent
            final int ac = i;
            test("light and dark colours, accent " + i, new Case() { public void run() throws Throwable {
                open(1, ac);
                colours(false, 0xfffffdf8, 0xff1b1e22, B.AD[ac % 5], 0xffefe8d8);
                close();
                open(2, ac);
                colours(true, 0xff15191f, 0xffd8dde4, B.AN[ac % 5], 0xff252b33);
            } });
        }
        test("Gemstyle colours follow the theme", new Case() { public void run() throws Throwable {
            final HashMap<String, String> gs = t.c.Util.pst("~ dark-font-color: #112233\n~ light-font-color: #445566\n~ ## dark-font-color: #abc\n");
            for (int th = 1; th <= 2; th++) {
                open(th, 0);
                SpannableStringBuilder sb = new SpannableStringBuilder("text");
                a.sty(sb, 0, "", gs);
                eq(th == 2 ? 0xff112233 : 0xff445566, sb.getSpans(0, sb.length(), ForegroundColorSpan.class)[0].getForegroundColor());
                if (th == 2) {
                    sb = new SpannableStringBuilder("head");
                    a.sty(sb, 0, "##", gs);
                    eq(0xffaabbcc, sb.getSpans(0, sb.length(), ForegroundColorSpan.class)[0].getForegroundColor());
                }
                close();
            }
        } });

        Bundle r = new Bundle();
        r.putString("stream", "\n" + log + "\n" + (failed == 0 ? "TSUBU_UI_OK " : "TSUBU_UI_FAILED ") + passed + " passed, " + failed + " failed\n");
        finish(failed == 0 ? Activity.RESULT_OK : Activity.RESULT_CANCELED, r);
    }

    private void test(String name, Case c) {
        try {
            c.run();
            passed++;
            log.append("ok   ").append(name).append('\n');
        } catch (Throwable e) {
            failed++;
            log.append("FAIL ").append(name).append(": ").append(android.util.Log.getStackTraceString(e)).append('\n');
        }
        try { close(); } catch (Throwable e) { log.append("close: ").append(e).append('\n'); }
    }

    private SharedPreferences prefs() { return getTargetContext().getSharedPreferences("t.s.M", Context.MODE_PRIVATE); }

    /** a fresh app with theme th (1 light, 2 dark) and accent ac */
    private void open(int th, int ac) throws Throwable {
        close();
        prefs().edit().clear().putInt("th", th).putInt("ac", ac).commit();
        launch();
    }

    private void launch() throws Throwable {
        Intent i = new Intent(getTargetContext(), M.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        a = (M) startActivitySync(i);
        // the first page loads on another thread: wait, so that it cannot overwrite what a test sets
        long end = SystemClock.uptimeMillis() + 10000;
        final boolean[] ready = {false};
        while (!ready[0]) {
            truth(SystemClock.uptimeMillis() < end, "the first page never loaded");
            SystemClock.sleep(50);
            onUi(new Case() { public void run() { ready[0] = a.cur != null && a.cur.body != null && !a.cur.busy; } });
        }
        waitForIdleSync();
    }

    private void close() {
        if (a == null) return;
        final M m = a;
        a = null;
        runOnMainSync(new Runnable() { public void run() { m.finish(); } });
        long end = SystemClock.uptimeMillis() + 10000;
        while (!m.isDestroyed() && SystemClock.uptimeMillis() < end) SystemClock.sleep(50);
        waitForIdleSync();
    }

    private void onUi(final Case c) throws Throwable {
        final Throwable[] t = {null};
        runOnMainSync(new Runnable() { public void run() { try { c.run(); } catch (Throwable e) { t[0] = e; } } });
        if (t[0] != null) throw t[0];
    }

    private void colours(boolean night, int bg, int fg, int ac, int chip) throws Throwable {
        truth(a.nt == night, "night = " + a.nt);
        eq(bg, a.bg);
        eq(fg, a.fg);
        eq(ac, a.ac);
        eq(chip, a.chip);
        onUi(new Case() { public void run() {
            eq(a.fg, a.tv.getCurrentTextColor());
            eq(a.fg, a.bar.getCurrentTextColor());
            eq(a.ac, a.st.getCurrentTextColor());
            eq(a.ac, a.bk.getCurrentTextColor());
        } });
    }

    private static void truth(boolean b, String what) { if (!b) throw new AssertionError(what); }

    private static void eq(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("expected " + show(want) + " but was " + show(got));
    }

    private static String show(Object o) { return o instanceof Integer ? "#" + Integer.toHexString((Integer) o) : "<" + o + ">"; }
}
