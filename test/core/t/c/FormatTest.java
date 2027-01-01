package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.*;

/** Scroll (scrollmenu, Scrolldoc, Scrolltext, redirects), Spartan and Nex document rules */
@Timeout(40)
class FormatTest {
    static final String B = "\uE001", I = "\uE002", C = "\uE003", Z = "\u200B";
    final TestNet net = new TestNet();
    static String at(String scheme, Fake f, String path) { return scheme + "://127.0.0.1:" + f.port + path; }

    // ---- inline markup ----
    @Test void inlineToggles() {
        assertEquals("a " + B + "b" + B + " c", Util.inl("a *b* c"));
        assertEquals(I + "x" + I + " " + C + "y*z" + C, Util.inl("_x_ `y*z`"));
        assertEquals("2 * 3 * 4", Util.inl("2 * 3 * 4"), "a toggle must touch a non-space");
        assertEquals("**", Util.inl("**"), "the same toggle twice is no markup");
        assertEquals("(*)", Util.inl("(*)"), "symbols on both sides: literal");
        assertEquals("*not*", Util.inl("\\*not\\*"));
        assertEquals(B + "open" + B, Util.inl("*open"), "closes at the line end");
        assertEquals("\u7d75" + I + "\u6587\u5b57" + I + "\u200B", Util.inl("\u7d75_\u6587\u5b57_\u200B"));
        assertEquals("a\\b", Util.inl("a\\b"), "a backslash is only an escape before a delimiter");
    }

    // ---- Scrolltext ----
    @Test void scrolltextLines() {
        String g = Util.stext("# T\n#: sub\n## A\n#### Four\n##### Five\n---\n> q *s*\n>> deep\n* one\n** two\n* 1. first\n** a. inner\n```js\n*x*\n```\n\\* not a list\n\\=> no link\n=>scroll://h/x  X [Citation]\n=: ?q Ask\nplain _e_\n", "scroll://h/d/doc", null, false);
        String[] l = g.split("\n", -1);
        assertEquals("# T", l[0]);
        assertEquals(Z + I + "sub" + I, l[1]);
        assertEquals("## A", l[2]);
        assertEquals("### Four", l[3]);
        assertEquals("### Five", l[4]);
        assertEquals(Z + "\u2014\u2014\u2014", l[5]);
        assertEquals("> q " + B + "s" + B, l[6]);
        assertEquals("> \u203a deep", l[7]);
        assertEquals("* one", l[8]);
        assertEquals(Z + "\u2003\u25e6 two", l[9]);
        assertEquals(Z + "1. first", l[10]);
        assertEquals(Z + "\u2003a. inner", l[11]);
        assertEquals("```js", l[12]);
        assertEquals("*x*", l[13], "code is not marked up");
        assertEquals("```", l[14]);
        assertEquals(Z + "* not a list", l[15]);
        assertEquals(Z + "=> no link", l[16]);
        assertEquals("=> scroll://h/x X [Citation]", l[17]);
        assertEquals("=: scroll://h/d/doc?q Ask", l[18]);
        assertEquals("plain " + I + "e" + I, l[19]);
    }

    @Test void escapedLinesKeepInlineMarkup() {
        String g = Util.stext("\\* a *b* c\n\\```js", "scroll://h/d", null, false);
        assertEquals("\u200B* a \uE001b\uE001 c\n\u200B```js\n", g);
    }
    @Test void hashLinksInScrolldocAreLinks() {
        String g = Util.stext("=> #3.2 Section", "scroll://h/d", new java.util.HashMap<>(), false);
        assertEquals("=> scroll://h/d#3.2 Section\n", g);
    }

    // ---- Scrollmenu ----
    @Test void scrollmenuFields() {
        String m = "junk before the title\n# Menu\nAbout it.\n\n=: search/ Search\n## G\nGroup text\n:: \"Issues\" string | \"TPB\" number\n=> c/sw/ Star \\| Wars | 3 || 2026-01-14T00:00:00Z | Fri 2027-01-22 9:00 AM JST (UTC+09:00) | en(.pdf, text/gemini), es\nThe first.\n## H\n=> plain Plain | Wed 2026-12-16 5:43 PM JST (UTC+09:00) | | en(text/gemini)\n";
        String g = Util.stext(m, "scroll://h/m/", null, true);
        String[] l = g.split("\n", -1);
        assertEquals("# Menu", l[0]);
        assertEquals(Z + "About it.", l[1]);
        assertEquals("", l[2]);
        assertEquals("=: scroll://h/m/search/ Search", l[3]);
        assertEquals("## G", l[4]);
        assertEquals(Z + "Group text", l[5]);
        assertEquals("=> scroll://h/m/c/sw/ Star | Wars", l[6], "fields stay out of the title");
        assertEquals(Z + I + "Issues: 3 \u00b7 2027-01-22" + I, l[7]);
        assertEquals(Z + "The first.", l[8]);
        assertEquals("## H", l[9]);
        assertEquals("=> scroll://h/m/plain Plain", l[10], "a new group has no columns");
        assertEquals(Z + I + "2026-12-16" + I, l[11]);
    }

    // ---- Scrolldoc ----
    static byte[] zip(int method, String... nv) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int i = 0; i < nv.length; i += 2) {
            byte[] n = nv[i].getBytes("UTF-8"), d = nv[i + 1].getBytes("ISO-8859-1");
            java.util.zip.CRC32 c = new java.util.zip.CRC32();
            c.update(d);
            o.write(new byte[]{0x50, 0x4b, 3, 4, 10, 0, 0, 0, (byte) method, 0, 0, 0, 0, 0});
            le(o, (int) c.getValue(), 4); le(o, d.length, 4); le(o, d.length, 4); le(o, n.length, 2); le(o, 0, 2);
            o.write(n);
            o.write(d);
        }
        o.write(new byte[]{0x50, 0x4b, 5, 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
        return o.toByteArray();
    }
    static void le(OutputStream o, int v, int n) throws IOException { for (int i = 0; i < n; i++) o.write(v >> 8 * i); }

    static final String PNG = "\u0089PNG\r\n\u001a\nfake";

    @Test void scrolldocPackage() throws Exception {
        boolean[] bad = {false};
        String g = Util.sdoc(zip(0, "index.scroll", "# D\n=>< pic.png A cat\n=> notes.txt Notes\n=> ./sib Sibling\n=> ../up Up\n=> sub/x Bad\n=> gone.png Gone\n", "pic.png", PNG, "notes.txt", "hi"), "scroll://h/a/b/doc", bad);
        assertFalse(bad[0], g);
        String[] l = g.split("\n");
        assertEquals("\uE004scroll://h/a/b/doc#pic.png A cat", l[1]);
        assertArrayEquals(PNG.getBytes("ISO-8859-1"), Util.PKG.get("scroll://h/a/b/doc#pic.png"), "the picture comes from the package");
        assertTrue(l[2].contains("Notes") && l[2].startsWith(Z), l[2]);
        assertEquals("=> scroll://h/a/b/sib Sibling", l[3]);
        assertEquals("=> scroll://h/a/up Up", l[4]);
        assertEquals(Z + "\u25a1 Bad (sub/x)", l[5], "other relative paths are not links");
        assertEquals(Z + "\u25a1 Gone (gone.png)", l[6], "a missing file is not a link");
    }

    @Test void brokenScrolldocs() throws Exception {
        boolean[] bad = {false};
        Util.sdoc(zip(8, "index.scroll", "# D"), "u", bad);
        assertTrue(bad[0], "deflate is not allowed");
        bad[0] = false; Util.sdoc(zip(0, "a/index.scroll", "# D"), "u", bad);
        assertTrue(bad[0], "no folders");
        bad[0] = false; Util.sdoc(zip(0, "index.scroll", "# D", "other.scroll", "x"), "u", bad);
        assertTrue(bad[0], "one .scroll file only");
        bad[0] = false; Util.sdoc(zip(0, "pic.png", PNG), "u", bad);
        assertTrue(bad[0], "index.scroll is required");
    }

    // ---- over the wire ----
    @Test void scrollHeadersMenusAndDocs() throws Exception {
        try (Fake f = Fake.tlsReply("a", "24 text/scrollmenu; lang=en\r\n\r\nThu\r\nSat\r\nen(text/scrollmenu)\r\n# M\n=> x X | 2026-12-16T00:00:00Z\n")) {
            String p = net.get(at("scroll", f, "/;lang=fr;view=.pdf"));
            assertEquals("GEM:# M\n=> " + at("scroll", f, "/x") + " X\n" + Z + I + "2026-12-16" + I + "\n", p, "the LanguageViews line is not part of the page");
            assertEquals(at("scroll", f, "/") + " fr," + Util.langs() + "\t.pdf", f.next(), "hints are stripped and go first");
        }
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\nA\r\n\r\n\r\nhello\n")) {
            assertEquals("BODY[text/gemini]:hello\n", net.get(at("scroll", f, "/g")), "a first line that is not LanguageViews stays");
        }
        try (Fake f = Fake.tls("a", (s, in, o) -> { f0(in); o.write("20 application/scrolldoc+zip\r\n\r\n\r\n\r\nen(application/scrolldoc+zip)\r\n".getBytes()); o.write(zip(0, "index.scroll", "# Doc\n*b*\n")); o.flush(); })) {
            assertEquals("GEM:# Doc\n" + B + "b" + B + "\n", net.get(at("scroll", f, "/d")));
        }
        try (Fake f = Fake.tls("a", (s, in, o) -> { f0(in); o.write("20 application/zip+scrolldoc\r\n\r\n\r\n\r\n".getBytes()); o.write(zip(8, "index.scroll", "x")); o.flush(); })) {
            assertTrue(net.get(at("scroll", f, "/d")).startsWith("TEXT:Broken Scrolldoc"));
        }
    }
    static void f0(InputStream in) throws Exception { Util.line(in); }

    @Test void scrollRedirectRules() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> {
            String r = f[0].req(in);
            send(o, r.contains("/one ") ? "30 /two?drop\r\n" : r.contains("/two ") ? "20 text/gemini\r\n\r\n\r\n\r\nok\n" : r.contains("/loop") ? "31 /loop;lang=de\r\n"
                : r.contains("/far") ? "30 scroll://elsewhere.example/\r\n" : r.contains("/chain") ? "30 /one\r\n" : "30 gemini://127.0.0.1/\r\n");
        })) {
            assertEquals("BODY[text/gemini]:ok\n", net.get(at("scroll", s, "/one;lang=fr")));
            s.next();
            assertEquals(at("scroll", s, "/two") + " fr," + Util.langs() + "\t", s.next(), "query dropped, languages kept");
            assertTrue(net.get(at("scroll", s, "/loop")).contains("Loop"));
            assertTrue(net.get(at("scroll", s, "/far")).contains("Other host"));
            assertTrue(net.get(at("scroll", s, "/chain")).contains("2nd hop"));
            assertTrue(net.get(at("scroll", s, "/scheme")).startsWith("GEM:# Redirect not followed\n\nOther protocol"), "another scheme waits for a tap");
        }
    }

    @Test void scrollFirstBodyLineIsKept() throws Exception {
        for (String body : new String[]{"print(x)\nrest\n", "f(a, b)\n", "\nafter a blank line\n"}) {
            try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\n\r\n\r\n\r\n" + body)) {
                assertEquals("BODY[text/gemini]:" + body, net.get(at("scroll", f, "/p")));
            }
        }
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\n\r\n\r\n\r\nen(text/gemini, .pdf), es\r\nhello\n")) {
            assertEquals("BODY[text/gemini]:hello\n", net.get(at("scroll", f, "/v")), "a LanguageViews line is still skipped");
        }
    }

    @Test void scrollRedirectWithQuery() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> {
            String r = f[0].req(in);
            send(o, r.contains("/self?a ") ? "30 /self?a\r\n" : r.contains("/q?a ") ? "30 /q\r\n" : "20 text/gemini\r\n\r\n\r\n\r\nok\n");
        })) {
            assertTrue(net.get(at("scroll", s, "/self?a")).contains("Loop"), "same URI, query included");
            assertEquals("BODY[text/gemini]:ok\n", net.get(at("scroll", s, "/q?a")), "dropping the query gives another URI");
        }
    }

    // ---- Spartan ----
    @Test void spartanRequestsAndRedirects() throws Exception {
        try (Fake f = Fake.reply("3 //evil.example/x\r\n")) {
            assertTrue(net.get("spartan://anon@127.0.0.1:" + f.port + "/caf\u00e9 x.txt#frag").startsWith("GEM:# Redirect not followed\n\nOther host"));
            assertEquals("127.0.0.1 /caf%C3%A9%20x.txt 0", f.next(), "userinfo and fragment dropped, path %-encoded");
        }
        try (Fake f = Fake.reply("5 busy\r\n")) {
            assertEquals("TEXT:Spartan 5 busy", net.get(at("spartan", f, "/")));
        }
    }

    // ---- Nex ----
    @Test void nexTypesByExtension() throws Exception {
        try (Fake f = Fake.reply("# not a heading\n* not a list\n=> a.txt\n")) {
            assertEquals("DIR:# not a heading\n* not a list\n=> a.txt\n", net.get(at("nex", f, "/d/")), "directories are plain text with => links");
            assertEquals("d/", f.next());
            assertEquals("BODY[text/plain]:# not a heading\n* not a list\n=> a.txt\n", net.get(at("nex", f, "/readme")), "no extension: plain text");
            f.next();
            assertTrue(net.get(at("nex", f, "/p.png")).startsWith("BODY[image/png]"));
            f.next();
            net.get(at("nex", f, "/my%20file.txt"));
            assertEquals("my file.txt", f.next(), "the path is sent decoded");
        }
    }

    // ---- Gemini-family requests ----
    @Test void requestsCarryNoFragmentOrUserinfoAndStayUnder1025Bytes() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\nok\n")) {
            net.get("gemini://me@127.0.0.1:" + f.port + "/p?q#frag");
            assertEquals(at("gemini", f, "/p?q"), f.next());
            net.get("scroll://me@127.0.0.1:" + f.port + "/s#x");
            assertEquals(at("scroll", f, "/s") + " " + Util.langs() + "\t", f.next());
            StringBuilder q = new StringBuilder();
            while (q.length() < 1100) q.append("x");
            assertEquals("TEXT:Address longer than 1024 bytes", net.get(at("gemini", f, "/?" + q)));
        }
    }

    @Test void spartanFileUpload() throws Exception {
        final Fake[] f = new Fake[1];
        final java.util.concurrent.BlockingQueue<byte[]> data = new java.util.concurrent.LinkedBlockingQueue<>();
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            String[] r = f[0].req(in).split(" ");
            data.add(in.readNBytes(Integer.parseInt(r[2])));
            send(o, "2 text/plain\r\ngot it\n");
        })) {
            Util.INP.put(at("spartan", s, "/up"), "Upload");
            net.tdata = new byte[]{0, 1, 2, (byte) 255};
            assertEquals("BODY[text/plain]:got it\n", net.get(at("spartan", s, "/up")), "a picked file is sent, not asked for");
            assertEquals("127.0.0.1 /up 4", s.next());
            assertArrayEquals(new byte[]{0, 1, 2, (byte) 255}, data.poll(5, java.util.concurrent.TimeUnit.SECONDS));
            assertNull(net.tdata, "the file is sent once");
        }
    }
}
