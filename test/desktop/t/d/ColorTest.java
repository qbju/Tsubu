package t.d;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Util.*;

import java.awt.Color;
import java.util.HashMap;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** themes, accent colours, Gemstyle and ANSI colours of the desktop window */
class ColorTest {
    static Main app;

    @BeforeAll static void start() { app = new Main(); }
    @AfterAll static void stop() { app.f.dispose(); }
    @BeforeEach void reset() { app.set.clear(); W.theme(true, 0); }

    /** WCAG contrast ratio */
    static double contrast(Color a, Color b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }
    static double luminance(Color c) { return 0.2126 * lin(c.getRed()) + 0.7152 * lin(c.getGreen()) + 0.0722 * lin(c.getBlue()); }
    static double lin(int v) { double s = v / 255.0; return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4); }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3, 4})
    void everyAccentInBothThemes(int a) {
        W.theme(true, a);
        assertEquals(new Color(W.AN[a]), W.AC);
        assertEquals("#141a22", W.hex(W.BG));
        assertEquals("#d9d2c0", W.hex(W.FG));
        assertTrue(contrast(W.FG, W.BG) >= 4.5 && contrast(W.AC, W.BG) >= 4.5, "dark " + W.ACN[a]);
        W.theme(false, a);
        assertEquals(new Color(W.AD[a]), W.AC);
        assertEquals("#fbf8f1", W.hex(W.BG));
        assertEquals("#2a2a2a", W.hex(W.FG));
        assertTrue(contrast(W.FG, W.BG) >= 4.5 && contrast(W.AC, W.BG) >= 3, "light " + W.ACN[a]);
    }

    @Test void accentIndexIsClamped() {
        W.theme(true, -1);
        assertEquals(new Color(W.AN[0]), W.AC);
        W.theme(true, 99);
        assertEquals(new Color(W.AN[4]), W.AC);
    }

    @Test void themeSetting() {
        assertTrue(app.night(), "dark by default");
        assertEquals("dark-", app.pfx());
        app.set.setProperty("th", "1");
        assertFalse(app.night());
        assertEquals("light-", app.pfx());
    }

    @Test void pageColours() {
        assertTrue(app.page("x", null).startsWith("<html><body bgcolor='#141a22' text='#d9d2c0'>"));
        HashMap<String, String> gs = pst("~ dark-back-color: #010203\n~ dark-font-color: #040506\n~ light-back-color: #070809\n");
        assertTrue(app.page("x", gs).contains("bgcolor='#010203' text='#040506'"));
        app.set.setProperty("th", "1");
        assertTrue(app.page("x", gs).contains("bgcolor='#070809'"));
        app.set.setProperty("cl", "1");
        assertTrue(app.page("x", gs).contains("bgcolor='#ffffff' text='#000000'"), "the classic look ignores Gemstyle");
    }

    @Test void linkAndHeadingColours() {
        assertEquals("<font color='#f2c46b'>a</font>", app.lk("a", null));
        HashMap<String, String> gs = pst("~ => dark-font-color: #ff0000\n~ # dark-font-color: #00ff00\n~ # weight: bold\n~ # slant: italic\n~ # align: center\n");
        assertEquals("<font color='#ff0000'>a</font>", app.lk("a", gs));
        String st = app.st(gs, "#");
        for (String part : new String[]{"color:#00ff00;", "font-weight:bold;", "font-style:italic;", "text-align:center;"}) assertTrue(st.contains(part), st);
        app.set.setProperty("cl", "1");
        assertEquals("a", app.lk("a", gs));
        assertEquals("", app.st(gs, "#"));
    }

    @Test void gemstyleCannotBreakOutOfAnAttribute() {
        String p = app.page("x", pst("~ dark-back-color: '><script>\n"));
        assertFalse(p.contains("<script>"), p);
    }

    @Test void ansiColours() {
        assertEquals("&lt;a&gt;", Main.ansi("<a>"));
        assertEquals("<font color='#cd3131'>red</font> plain", Main.ansi("\u001b[31mred\u001b[0m plain"));
        assertTrue(Main.ansi("\u001b[38;5;196mx").contains("#ff0000"));
        assertTrue(Main.ansi("\u001b[38;2;1;2;3mx").contains("#010203"));
        assertTrue(Main.ansi("\u001b[44mx").contains("background-color:#2472c8"));
    }

    @Test void homePageHasItsOwnStyle() {
        String[] fin = new String[5];
        app.about("about:home", fin);
        assertEquals("#10151c", fin[2]);
        app.set.setProperty("th", "1");
        app.about("about:home", fin);
        assertEquals("#fbf7ec", fin[2]);
    }

    @Test void bookmarkStarUsesTheAccent() {
        W.Btn b = new W.Btn("\u2606", null);
        assertEquals(W.AC, b.getForeground());
        b.live(false);
        assertEquals(W.DIM.darker(), b.getForeground());
    }
}
