package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Util.*;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** edge cases for Util helpers, Gopher menu lines, Gemstyle parsing, Scrolltext and Scrolldoc */
class UtilMoreTest {
    static final String B = "\uE001", I = "\uE002", C = "\uE003", Z = "\u200B";

    static byte[] zipEntry(int flags, int method, String name, byte[] data, int claimedSize) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] n = name.getBytes("UTF-8");
        java.util.zip.CRC32 c = new java.util.zip.CRC32();
        c.update(data);
        o.write(new byte[]{0x50, 0x4b, 3, 4, 10, 0});
        FormatTest.le(o, flags, 2);
        FormatTest.le(o, method, 2);
        FormatTest.le(o, 0, 4);
        FormatTest.le(o, (int) c.getValue(), 4);
        FormatTest.le(o, claimedSize, 4);
        FormatTest.le(o, claimedSize, 4);
        FormatTest.le(o, n.length, 2);
        FormatTest.le(o, 0, 2);
        o.write(n);
        o.write(data);
        return o.toByteArray();
    }

    @Test void lowKeepsStringLength() {
        assertEquals("abc", low("ABC"));
        String dotted = "\u0130X"; // Turkish capital I with dot above: String.toLowerCase() changes length
        assertEquals(dotted.length(), low(dotted).length());
    }

    @Test void timedOutMessage() {
        String p = timedOut("gemini://slow.example:1965/path?q#f");
        assertTrue(p.startsWith("# Timed out\n\nslow.example:1965 didn't answer within 5 seconds."), p);
        assertTrue(p.contains("=> gemini://slow.example:1965/path?q#f Try again"), p);
    }

    @Test void resHandlesQueryOnlyBaseAndBadUri() {
        assertEquals("gemini://a.org/x", res("gemini://a.org?q", "x"));
        assertEquals("gemini://a.org/?r", res("gemini://a.org?q", "?r"));
        assertEquals("http://[::1", res("gemini://a.org/", "http://[::1"));
    }

    @Test void gopherErrorShortPlusAndGlyphs() {
        String[] err = gopher("3not found\t\tx\t70");
        assertEquals("\u26a0\uFE0E not found", err[0]);
        assertNull(err[1]);
        String[] shortLine = gopher("0only\ttwo\tfields");
        assertEquals("  only", shortLine[0]);
        assertNull(shortLine[1]);
        String[] plus = gopher("0Doc\t/d\texample.org\t70\t+");
        assertEquals("gopher://example.org/0/d%09%09+", plus[1]);
        assertEquals("gopher://example.org/0/d%09%09!", plus[3]);
        assertEquals("telnet://example.org:23", gopher("TTN\t\texample.org\t23")[1]);
        assertEquals("\u2197\uFE0E", gopher("hH\t/h\tx\t70")[2]);
        assertEquals("\u25b8", gopher("1D\t/d\tx\t70")[2]);
        assertEquals("\u2261", gopher("0F\t/f\tx\t70")[2]);
        assertEquals("\u2315", gopher("7S\t/s\tx\t70")[2]);
        assertEquals("\u25a3", gopher("gG\t/g\tx\t70")[2]);
        assertEquals("\u25a3", gopher("II\t/i\tx\t70")[2]);
        assertEquals("\u25a3", gopher("pP\t/p\tx\t70")[2]);
        assertEquals("\u2328\uFE0E", gopher("8T\t\tx\t23")[2]);
        assertEquals("+", gopher("+M\t/m\tx\t70")[2]);
        assertEquals("\u2b07\uFE0E", gopher("9B\t/b\tx\t70")[2]);
    }

    @Test void declSkipsPlainMentionsAndNonStyleSuffix() {
        String doc = "mention a.gmi.style here\n=> wrong.gmi.style.bak not it\n=> real.gmi.style\n";
        assertEquals("real.gmi.style", decl(doc.getBytes()));
        assertNull(decl("=> a.gmi.style.bak nope\n".getBytes()));
    }

    @Test void pstAllPrefixesAndIgnoredLines() {
        HashMap<String, String> m = pst("~\n~ nocolon\n~ ### size: 1.2\n~ > weight: bold\n~ * slant: italic\n");
        assertEquals("1.2", m.get("###size"));
        assertEquals("bold", m.get(">weight"));
        assertEquals("italic", m.get("*slant"));
        assertFalse(m.containsKey("nocolon"));
        assertFalse(m.containsKey(""));
    }

    @Test void langsUsesDefaultLocale() {
        Locale prev = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);
            assertEquals("en", langs());
            Locale.setDefault(Locale.ROOT);
            assertEquals("en", langs());
            Locale.setDefault(Locale.JAPANESE);
            assertEquals("ja,en", langs());
        } finally {
            Locale.setDefault(prev);
        }
    }

    @Test void lkSplitsUrlAndOptionalLabel() {
        assertArrayEquals(new String[]{"gemini://a/", ""}, lk("=>   gemini://a/  ", 2));
        assertArrayEquals(new String[]{"/x", "Label  text"}, lk("=>\t/x\t Label  text ", 2));
    }

    @Test void inlNestedAndCodeProtection() {
        assertEquals(B + I + "hi" + I + B, inl("*_hi_*"));
        assertEquals(C + "*not* _bold_" + C, inl("`*not* _bold_`"));
        assertEquals(B + I + "open" + B + I, inl("*_open"));
    }

    @Test void stextNestedCodeAndEmptyLabels() {
        String doc = "```\n```inner\n```\n=> scroll://h/only\n=: /ask\n";
        String[] l = stext(doc, "scroll://h/p", null, false).split("\n", -1);
        assertEquals("```", l[0]);
        assertEquals(Z + "```inner", l[1], "nested fence stays inside code block");
        assertEquals("```", l[2]);
        assertEquals("=> scroll://h/only scroll://h/only", l[3]);
        assertEquals("=: scroll://h/ask /ask", l[4]);
    }

    @Test void sdocRejectsDuplicateFlaggedAndTruncatedEntries() throws Exception {
        ByteArrayOutputStream dup = new ByteArrayOutputStream();
        dup.write(zipEntry(0, 0, "index.scroll", "# A".getBytes("UTF-8"), 3));
        dup.write(zipEntry(0, 0, "index.scroll", "# B".getBytes("UTF-8"), 3));
        boolean[] bad = {false};
        assertEquals("index.scroll", sdoc(dup.toByteArray(), "scroll://h/d", bad));
        assertTrue(bad[0], "duplicate entry");

        bad[0] = false;
        sdoc(zipEntry(8, 0, "index.scroll", "# A".getBytes("UTF-8"), 3), "scroll://h/d", bad);
        assertTrue(bad[0], "data descriptor flag");

        bad[0] = false;
        sdoc(zipEntry(0, 0, "index.scroll", "# A".getBytes("UTF-8"), 99), "scroll://h/d", bad);
        assertTrue(bad[0], "truncated entry");

        bad[0] = false;
        assertEquals("index.scroll", sdoc("not a zip".getBytes("UTF-8"), "scroll://h/d", bad));
        assertTrue(bad[0], "non-zip bytes");
    }

    @Test void sdocClearsPreviousPackageImages() throws Exception {
        PKG.put("old#pic.png", new byte[]{1});
        boolean[] bad = {false};
        sdoc(FormatTest.zip(0, "index.scroll", "# Fresh\n"), "scroll://h/new", bad);
        assertFalse(bad[0]);
        assertFalse(PKG.containsKey("old#pic.png"));
    }
}
