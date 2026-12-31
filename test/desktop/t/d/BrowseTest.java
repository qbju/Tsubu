package t.d;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import org.junit.jupiter.api.*;
import t.c.Fake;
import t.c.Net;

/** the real window against a local capsule: navigation, tabs, history, subscriptions, settings */
@Timeout(60)
class BrowseTest {
    static final String[] FILES = {"bookmarks", "history", "sub", "tabs", "settings", "pins"};
    Fake s;
    String base;
    Main app;
    final List<Main> apps = new ArrayList<>();

    @BeforeEach void start() throws Exception {
        assertTrue(Main.DIR.getPath().contains("home-desktop"), "refusing to touch a real ~/.tsubu");
        Main.DIR.mkdirs();
        for (String n : FILES) new File(Main.DIR, n).delete();
        s = Fake.tls("a", (so, in, o) -> {
            String u = s.req(in), path = u.substring(u.indexOf('/', 9));
            Fake.send(o, "20 text/gemini\r\n" + (path.equals("/log")
                ? "# Log\n=> old 2026-01-02 - Older post\n=> new 2026-03-04 Newer post\n=> about.gmi About\n"
                : "# Page " + path + "\n"));
        });
        base = "gemini://127.0.0.1:" + s.port;
    }

    @AfterEach void stop() throws Exception {
        for (Main m : apps) SwingUtilities.invokeAndWait(() -> m.f.dispose());
        s.close();
    }

    static void ui(Runnable r) throws Exception { SwingUtilities.invokeAndWait(r); }

    static void until(BooleanSupplier c) throws Exception {
        AtomicBoolean ok = new AtomicBoolean();
        for (long end = System.currentTimeMillis() + 10000; System.currentTimeMillis() < end; Thread.sleep(20)) {
            ui(() -> ok.set(c.getAsBoolean()));
            if (ok.get()) return;
        }
        fail("timed out");
    }

    Main open(String start) throws Exception {
        Main[] m = new Main[1];
        ui(() -> {
            if (Main.BASE == null) Main.BASE = new javax.swing.text.html.HTMLEditorKit().getStyleSheet(); // main() does this
            m[0] = new Main();
            m[0].open(start);
        });
        apps.add(m[0]);
        return m[0];
    }

    void shows(Main m, String url) throws Exception { until(() -> m.t != null && !m.t.busy && url.equals(m.t.url) && m.t.html != null); }

    void go(String path) throws Exception {
        ui(() -> app.go(base + path));
        shows(app, base + path);
    }

    static String file(String n) throws Exception { return new String(Files.readAllBytes(new File(Main.DIR, n).toPath()), "UTF-8"); }

    @Test void addressBarInput() {
        assertEquals("gemini://example.org/x", Main.fix("example.org/x"));
        for (String u : new String[]{"gopher://a/", "about:home", "mailto:a@b"}) assertEquals(u, Main.fix(u));
    }

    @Test void backAndForwardDoNotAskTheServerAgain() throws Exception {
        app = open(base + "/1");
        shows(app, base + "/1");
        go("/2");
        go("/3");
        assertEquals(3, s.got.size());
        ui(app::back);
        shows(app, base + "/2");
        ui(app::back);
        shows(app, base + "/1");
        ui(app::fwd);
        shows(app, base + "/2");
        assertEquals(3, s.got.size());
        assertEquals(List.of(base + "/3"), app.t.fwd);
        go("/4");
        assertTrue(app.t.fwd.isEmpty(), "a new page drops the forward list");
        ui(app::reload);
        until(() -> !app.t.busy);
        assertEquals(5, s.got.size());
    }

    @Test void historyKeepsTheNewest300() throws Exception {
        app = open("about:home");
        shows(app, "about:home");
        ui(() -> { for (int i = 0; i < 300; i++) app.hi.put("gemini://old/" + i, "t"); });
        go("/new");
        assertEquals(300, app.hi.size());
        assertFalse(app.hi.containsKey("gemini://old/0"));
        assertFalse(app.hi.containsKey("about:home"));
        assertTrue(file("history").endsWith(base + "/new Page /new\n"), "newest last");
    }

    @Test void sensitiveAnswersStayOutOfHistoryAndTabs() throws Exception {
        String secret = base + "/login?hunter2";
        Net.SECRET.add(secret);
        try {
            app = open(base + "/1");
            shows(app, base + "/1");
            go("/login?hunter2");
            go("/after");
            ui(app::saveTabs);
            assertFalse(file("history").contains("hunter2"));
            assertFalse(file("tabs").contains("hunter2"));
            assertTrue(file("tabs").contains(base + "/login"));
        } finally { Net.SECRET.remove(secret); }
    }

    @Test void tabsComeBackAfterARestart() throws Exception {
        app = open(base + "/1");
        shows(app, base + "/1");
        go("/2");
        ui(() -> app.newTab(base + "/3"));
        shows(app, base + "/3");
        ui(() -> { app.show(app.tabs.get(0)); app.saveTabs(); });
        Main again = open(null);
        until(() -> again.tabs.size() == 2 && !again.tabs.get(0).busy && !again.tabs.get(1).busy);
        assertEquals(base + "/2", again.t.url);
        assertEquals(List.of(base + "/1"), again.t.back);
        assertEquals(base + "/3", again.tabs.get(1).url);
    }

    @Test void closingTabs() throws Exception {
        app = open(base + "/1");
        shows(app, base + "/1");
        ui(() -> app.newTab(base + "/2"));
        shows(app, base + "/2");
        ui(() -> app.close(app.t));
        assertEquals(base + "/1", app.t.url);
        ui(() -> app.close(app.t));
        shows(app, "about:home");
        assertEquals(1, app.tabs.size());
    }

    @Test void forgetAndClearNeedTheToken() throws Exception {
        app = open("about:home");
        shows(app, "about:home");
        ui(() -> {
            app.pins.setProperty("h:1965", "00");
            app.hi.put("gemini://a/", "A");
            app.about("about:forget?h:1965", new String[5]);
            app.about("about:forget?wrong&h:1965", new String[5]);
            app.about("about:clearhistory", new String[5]);
            app.about("about:clearhistory?wrong", new String[5]);
        });
        assertEquals("00", app.pins.getProperty("h:1965"));
        assertEquals(1, app.hi.size());
        ui(() -> {
            app.about("about:forget?" + Net.TOKEN + "&h:1965", new String[5]);
            app.about("about:clearhistory?" + Net.TOKEN, new String[5]);
        });
        assertNull(app.pins.getProperty("h:1965"));
        assertTrue(app.hi.isEmpty());
    }

    /** act on the next dialog, from inside its own event loop */
    static javax.swing.Timer onDialog(Predicate<JDialog> act) {
        javax.swing.Timer t = new javax.swing.Timer(50, null);
        t.addActionListener(e -> {
            for (Window w : Window.getWindows()) if (w instanceof JDialog && w.isShowing() && act.test((JDialog) w)) { t.stop(); return; }
        });
        t.start();
        return t;
    }

    @Test void subscribeFeedsAndUnsubscribe() throws Exception {
        app = open(base + "/log");
        shows(app, base + "/log");
        ui(() -> { onDialog(d -> { d.dispose(); return true; }); app.subscribe(); });
        assertTrue(file("sub").startsWith(base + "/log "));
        String[] feed = new String[1];
        ui(() -> feed[0] = app.feeds());
        int newer = feed[0].indexOf("Newer post"), older = feed[0].indexOf("Older post");
        assertTrue(newer > 0 && newer < older, feed[0]);
        assertTrue(feed[0].contains("=> " + base + "/new Newer post"), feed[0]);
        assertFalse(feed[0].contains("About"), "undated links are not entries");
        ui(() -> { onDialog(d -> { d.dispose(); return true; }); app.subscribe(); });
        assertTrue(app.sub.isEmpty());
        assertEquals("", file("sub"));
    }

    static <T extends Component> List<T> all(Container c, Class<T> type) {
        List<T> r = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (type.isInstance(x)) r.add(type.cast(x));
            if (x instanceof Container) r.addAll(all((Container) x, type));
        }
        return r;
    }

    @Test void settingsAreAppliedAndKept() throws Exception {
        app = open("about:home");
        shows(app, "about:home");
        ui(() -> {
            onDialog(d -> {
                if (!"Settings".equals(d.getTitle())) return false;
                for (JComboBox<?> b : all(d, JComboBox.class)) {
                    if ("Auto (dark)".equals(b.getItemAt(0))) b.setSelectedIndex(1);
                    if ("Amber".equals(b.getItemAt(0))) b.setSelectedIndex(2);
                }
                all(d, JSpinner.class).get(0).setValue(20);
                for (JTextField t : all(d, JTextField.class)) if (t.getColumns() == 26) t.setText("gemini://home.example/");
                for (JButton b : all(d, JButton.class)) if ("Save".equals(b.getText())) b.doClick();
                return true;
            });
            app.settings();
        });
        assertEquals(new Color(W.AD[2]), W.AC);
        Main again = open("about:bookmarks");
        assertEquals("1", again.set.getProperty("th"));
        assertEquals("2", again.set.getProperty("ac"));
        assertEquals(20, again.num("fs", 0));
        assertEquals("gemini://home.example/", again.home());
    }
}
