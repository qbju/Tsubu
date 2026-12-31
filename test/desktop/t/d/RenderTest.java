package t.d;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;

/** what a server sends is shown as text, never read as HTML */
class RenderTest {
    static Main app;
    static final String EVIL = "<script>x</script><img src='http://e/'>";

    @BeforeAll static void start() { app = new Main(); W.theme(true, 0); }
    @AfterAll static void stop() { app.f.dispose(); }

    static void safe(String html) {
        assertFalse(html.contains("<script") || html.contains("<img"), html);
        assertTrue(html.contains("&lt;script&gt;"), html);
    }

    @Test void everyGemtextLineType() {
        for (String start : new String[]{"", "# ", "## ", "### ", "* ", "> ", "=> gemini://a/ "})
            safe(app.gemHtml(start + EVIL, "gemini://a/", false, null, null));
        safe(app.gemHtml("```\n" + EVIL + "\n```", "gemini://a/", false, null, null));
    }

    @Test void linkAddressesCannotLeaveTheAttribute() {
        String h = app.gemHtml("=> x'><script> label", "gemini://a/", false, null, null);
        assertFalse(h.contains("<script"), h);
    }

    @Test void plainTextMenusAndListings() {
        safe(app.text(EVIL));
        safe(app.mono(EVIL));
        safe(app.gophermenu("i" + EVIL + "\t\tx\t70\r\n"));
        safe(app.gophermenu("1" + EVIL + "\t/s\thost\t70\r\n"));
        safe(app.nexdir(EVIL + "\n=> a " + EVIL + "\n", "nex://a/"));
    }

    @Test void structure() {
        String[] fin = new String[5];
        String h = app.gemHtml("# Title\n=> /a A\n=: /b Send\n```\n# not a heading\n", "spartan://h/", true, null, fin);
        assertEquals("Title", fin[1]);
        assertTrue(h.contains("href='spartan://h/a'"), h);
        assertEquals("Send", t.c.Util.INP.get("spartan://h/b"));
        assertEquals(1, h.split("<h1", -1).length - 1, h);
        assertTrue(h.contains("</pre>"), "an open block is closed");
    }
}
