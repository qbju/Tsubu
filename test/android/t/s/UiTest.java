package t.s;

import android.app.Activity;
import android.app.Application;
import android.widget.EditText;
import java.io.ByteArrayInputStream;
import java.net.InetAddress;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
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
 * Bookmarks, colours, identities, navigation and settings of the Android app, on a device or emulator. No AndroidX: a bare Instrumentation.
 * It erases the app's preferences, so run it on a test device only.
 */
public class UiTest extends Instrumentation {
    interface Case { void run() throws Throwable; }

    private final StringBuilder log = new StringBuilder();
    private int passed, failed;
    private M a;

    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }

    @Override public void onStart() {
        ((Application) getTargetContext().getApplicationContext()).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityResumed(Activity x) { latest = x; }
            public void onActivityCreated(Activity x, Bundle b) { }
            public void onActivityStarted(Activity x) { }
            public void onActivityPaused(Activity x) { }
            public void onActivityStopped(Activity x) { }
            public void onActivitySaveInstanceState(Activity x, Bundle b) { }
            public void onActivityDestroyed(Activity x) { }
        });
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

        // ---- identities (AndroidKeyStore) ----
        test("create an identity, use it, delete it", new Case() { public void run() throws Throwable {
            open(1, 0);
            onUi(new Case() { public void run() {
                EditText e = new EditText(a);
                e.setText("me, too");
                a.createId(e, "127.0.0.1", "about:home");
            } });
            truth(B.ks().containsAlias("id:127.0.0.1"), "no key");
            eq("CN=me too", handshake());
            a.dlg(6, new Object[]{"127.0.0.1"}, 0);
            truth(!B.ks().containsAlias("id:127.0.0.1"), "not deleted");
            eq("", handshake());
        } });
        final String[][] pems = {{"EC PKCS8", Pem.EC}, {"EC SEC1", Pem.SEC1}, {"RSA PKCS8", Pem.RSA}, {"RSA PKCS1", Pem.PKCS1}};
        for (final String[] pem : pems) {
            test("import a PEM identity and use it: " + pem[0], new Case() { public void run() throws Throwable {
                open(1, 0);
                onUi(new Case() { public void run() {
                    a.importNow("id:127.0.0.1", pem[1]);
                    truth(a.tv.getText().toString().startsWith("Imported identity"), a.tv.getText().toString());
                } });
                eq("CN=imported", handshake());
            } });
        }

        // ---- navigation, history, tabs ----
        test("address bar adds gemini://", new Case() { public void run() throws Throwable {
            open(1, 0);
            serve();
            onUi(new Case() { public void run() {
                a.bar.setText("127.0.0.1:" + port + "/typed");
                a.onEditorAction(a.bar, 0, null);
            } });
            shows(base + "/typed");
        } });
        test("back and forward do not ask the server again", new Case() { public void run() throws Throwable {
            open(1, 0);
            serve();
            visit("/1");
            visit("/2");
            int asked = requests.size();
            onUi(new Case() { public void run() { a.onBackPressed(); } });
            shows(base + "/1");
            onUi(new Case() { public void run() { a.fw.performClick(); } });
            shows(base + "/2");
            eq(asked, requests.size());
        } });
        test("history keeps the newest 300", new Case() { public void run() throws Throwable {
            open(1, 0);
            for (int i = 0; i < 305; i++) a.put("hi", "gemini://h/" + i, null, 300);
            String h = a.lst("hi", "", "\n");
            eq(300, h.split("\n").length);
            truth(h.startsWith("gemini://h/304 ") && !h.contains("gemini://h/4 "), "wrong end dropped");
        } });
        test("sensitive answers stay out of history and saved tabs", new Case() { public void run() throws Throwable {
            open(1, 0);
            serve();
            t.c.Net.SECRET.add(base + "/login?hunter2");
            try {
                visit("/login?hunter2");
                visit("/after");
                close(); // onPause writes the tabs
                for (String k : new String[]{"hi", "tabs", "tabh", "tabf"})
                    truth(!prefs().getString(k, "").contains("hunter2"), "written to " + k);
                truth(prefs().getString("tabh", "").contains("/login"), "the page itself is kept");
            } finally { t.c.Net.SECRET.remove(base + "/login?hunter2"); }
        } });
        test("tabs come back after a restart", new Case() { public void run() throws Throwable {
            open(1, 0);
            serve();
            visit("/first");
            onUi(new Case() { public void run() { a.newTab(base + "/second"); } });
            shows(base + "/second");
            close();
            launch();
            eq(2, a.tabs.size());
            eq(base + "/first", a.tabs.get(0).url);
            eq(base + "/second", a.cur.url);
        } });
        test("forget and clear need the token", new Case() { public void run() throws Throwable {
            open(1, 0);
            final String pin = new String(new char[64]).replace('\0', '0');
            onUi(new Case() { public void run() {
                a.sp.edit().putString("h:1965", pin).putString("hi", "gemini://a/\tA").commit();
                a.about("about:forget?wrong&h:1965", new String[5]);
                a.about("about:clearhistory?wrong", new String[5]);
                eq(pin, a.sp.getString("h:1965", ""));
                truth(a.sp.contains("hi"), "history cleared without the token");
                a.about("about:forget?" + t.c.Net.TOKEN + "&h:1965", new String[5]);
                a.about("about:clearhistory?" + t.c.Net.TOKEN, new String[5]);
                truth(!a.sp.contains("h:1965") && !a.sp.contains("hi"), "not removed");
            } });
        } });

        // ---- subscriptions and settings ----
        test("subscribe, feeds, unsubscribe", new Case() { public void run() throws Throwable {
            open(1, 0);
            serve();
            final Object[] on = {base + "/log", "Log", false, true}, off = {base + "/log", "Log", true, true};
            onUi(new Case() { public void run() { a.dlg(1, on, 3); } });
            truth(a.has("sub", base + "/log"), "not subscribed");
            String f = a.feeds(); // network: not on the UI thread
            int newer = f.indexOf("Newer post"), older = f.indexOf("Older post");
            truth(newer > 0 && newer < older, f);
            onUi(new Case() { public void run() { a.dlg(1, off, 3); } });
            truth(!a.has("sub", base + "/log"), "still subscribed");
        } });
        test("a picked setting is saved", new Case() { public void run() throws Throwable {
            open(1, 0);
            final M before = a;
            onUi(new Case() { public void run() {
                a.settings();
                a.sdl.getWindow().getDecorView().findViewWithTag("ac2").performClick();
                a.sdl.dismiss();
            } });
            // a changed look recreates the activity: wait for the new one
            long end = SystemClock.uptimeMillis() + 10000;
            while ((latest == null || latest == before) && SystemClock.uptimeMillis() < end) SystemClock.sleep(50);
            truth(latest != null && latest != before, "not recreated");
            a = (M) latest;
            waitForIdleSync();
            eq(2, prefs().getInt("ac", -1));
            eq(B.AD[2], a.ac);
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
        try {
            close();
            removeIdentities();
            if (server != null) { server.close(); server = null; }
            requests.clear();
        } catch (Throwable e) { log.append("cleanup: ").append(e).append('\n'); }
    }

    private volatile Activity latest;
    private SSLServerSocket server;
    private int port;
    private String base;
    private final List<String> requests = Collections.synchronizedList(new ArrayList<String>());
    private final LinkedBlockingQueue<String> peers = new LinkedBlockingQueue<>();

    /** a small capsule on the device itself; remembers requests and client certificates */
    private void serve() throws Exception {
        if (server != null) return;
        KeyStore k = KeyStore.getInstance("PKCS12");
        k.load(null, null);
        PrivateKey key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(t.c.Util.pem(Pem.SERVER, "PRIVATE KEY")));
        Certificate cert = CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(t.c.Util.pem(Pem.SERVER, "CERTIFICATE")));
        k.setKeyEntry("s", key, new char[0], new Certificate[]{cert});
        KeyManagerFactory kf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kf.init(k, new char[0]);
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(kf.getKeyManagers(), new TrustManager[]{new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] x, String a) { }
            public void checkServerTrusted(X509Certificate[] x, String a) { }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }}, null);
        server = (SSLServerSocket) c.getServerSocketFactory().createServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        server.setWantClientAuth(true);
        port = server.getLocalPort();
        base = "gemini://127.0.0.1:" + port;
        final SSLServerSocket ss = server;
        new Thread() { public void run() {
            while (!ss.isClosed()) {
                try (SSLSocket so = (SSLSocket) ss.accept()) {
                    so.setSoTimeout(5000);
                    so.startHandshake();
                    String peer = "";
                    try { peer = ((X509Certificate) so.getSession().getPeerCertificates()[0]).getSubjectX500Principal().getName(); }
                    catch (SSLPeerUnverifiedException e) { }
                    String u = t.c.Util.line(so.getInputStream());
                    requests.add(u);
                    peers.add(peer);
                    String page = u.endsWith("/log") ? "# Log\n=> old 2026-01-02 Older post\n=> new 2026-03-04 Newer post\n" : "# Page\n";
                    so.getOutputStream().write(("20 text/gemini\r\n" + page).getBytes("UTF-8"));
                } catch (Exception e) { /* closed, or a client that hung up */ }
            }
        } }.start();
    }

    /** fetch a page from the test thread and return the client certificate's subject ("" = none) */
    private String handshake() throws Exception {
        serve();
        peers.clear();
        a.sp.edit().remove("127.0.0.1:" + port).commit();
        String r = String.valueOf(a.fetch(base + "/id", 0, new String[5]));
        String peer = peers.poll(5, TimeUnit.SECONDS);
        truth(peer != null, "no request arrived: " + r);
        return peer;
    }

    private void shows(final String url) throws Throwable {
        long end = SystemClock.uptimeMillis() + 10000;
        final boolean[] ok = {false};
        while (!ok[0]) {
            truth(SystemClock.uptimeMillis() < end, "never showed " + url);
            SystemClock.sleep(50);
            onUi(new Case() { public void run() { ok[0] = url.equals(a.cur.url) && !a.cur.busy && a.cur.body != null; } });
        }
    }

    private void visit(String path) throws Throwable {
        final String u = base + path;
        onUi(new Case() { public void run() { a.go(u); } });
        shows(u);
    }

    private void removeIdentities() throws Exception {
        for (String al : Collections.list(B.ks().aliases())) if (al.startsWith("id:")) B.ks().deleteEntry(al);
    }

    private SharedPreferences prefs() { return getTargetContext().getSharedPreferences("t.s.M", Context.MODE_PRIVATE); }

    /** a fresh app with theme th (1 light, 2 dark) and accent ac */
    private void open(int th, int ac) throws Throwable {
        close();
        removeIdentities();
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
