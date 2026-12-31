package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Util.*;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class UtilTest {
    static InputStream in(String s) throws Exception { return new ByteArrayInputStream(s.getBytes("UTF-8")); }

    @Test void hostAndPort() {
        assertEquals("example.org", host("gemini://example.org/a?b#c"));
        assertEquals("example.org", host("gemini://example.org:1970"));
        assertEquals("::1", host("gemini://[::1]:1970/x"));
        assertEquals("::1", host("gemini://[::1]/x"));
        assertEquals("日本_host", host("gemini://日本_host/"));
        assertEquals(1970, port("gemini://example.org:1970/", 1965));
        assertEquals(1965, port("gemini://example.org/", 1965));
        assertEquals(1965, port("gemini://[::1]/", 1965));
        assertEquals(70, port("gopher://example.org:/", 70));
    }

    @Test void relativeLinks() {
        assertEquals("gemini://a.org/x.gmi", res("gemini://a.org", "x.gmi"));
        assertEquals("gemini://a.org/d/x.gmi", res("gemini://a.org/d/y.gmi", "x.gmi"));
        assertEquals("gemini://a.org/x", res("gemini://a.org/d/", "../x"));
        assertEquals("gemini://a.org/d/y?q%20r", res("gemini://a.org/d/y?old", "?q r"));
        assertEquals("gemini://b.org/z", res("gemini://a.org/", "//b.org/z"));
        assertEquals("spartan://b.org/", res("gemini://a.org/", "spartan://b.org/"));
        assertEquals("gemini://a.org/a%20b", res("gemini://a.org/", "a b"));
    }

    @Test void percentCoding() {
        assertEquals("a%20b%2B%E6%97%A5", enc("a b+日"));
        assertEquals("a b+日", dec("a%20b+%E6%97%A5"));
        assertEquals("%zz", dec("%zz"));
    }

    @Test void linesAndRequests() throws Exception {
        InputStream i = in("one\r\ntwo\nlast");
        assertEquals("one", line(i));
        assertEquals("two", line(i));
        assertEquals("last", line(i));
        assertEquals("", line(i));
        assertNull(lb(i, 10));
        assertEquals(3, lb(in("abcdefgh\n"), 3).length);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        put(o, "hello");
        assertEquals("hello\r\n", o.toString("UTF-8"));
        assertThrows(Exception.class, () -> put(o, "a\r\nb"));
        assertThrows(Exception.class, () -> put(o, "a\nb"));
        assertEquals("hello\r\n", o.toString("UTF-8"), "a refused line must not be written");
    }

    @Test void readAllStopsAt8MB() throws Exception {
        assertEquals(8 << 20, readAll(new ByteArrayInputStream(new byte[8 << 20])).length);
        assertThrows(IOException.class, () -> readAll(new ByteArrayInputStream(new byte[(8 << 20) + 1])));
    }

    @Test void base64PemAndDer() {
        assertArrayEquals("hello".getBytes(), b64("aGVs\nbG8="));
        assertArrayEquals("hello".getBytes(), pem("x\n-----BEGIN CERTIFICATE-----\naGVsbG8=\n-----END CERTIFICATE-----\n", "CERTIFICATE"));
        assertNull(pem("nothing here", "CERTIFICATE"));
        assertArrayEquals(new byte[]{6, 3, 0x55, 4, 3}, hx("0603550403"));
        assertArrayEquals(new byte[]{4, 1, 9}, der(4, new byte[]{9}));
        assertArrayEquals(new byte[]{4, (byte) 0x81, (byte) 200}, Arrays.copyOf(der(4, new byte[200]), 3));
        assertArrayEquals(new byte[]{4, (byte) 0x82, 1, 44}, Arrays.copyOf(der(4, new byte[300]), 4));
        assertArrayEquals(new byte[]{4, (byte) 0x83, 1, 0, 0}, Arrays.copyOf(der(4, new byte[65536]), 5));
    }

    @Test void gopherMenuLines() {
        assertNull(gopher(".\r"));
        assertNull(gopher(""));
        assertNull(gopher("iinfo\t\tx\t70")[1]);
        String[] dir = gopher("1Docs\t/docs\texample.org\t70\r");
        assertEquals("Docs", dir[0]);
        assertEquals("gopher://example.org/1/docs", dir[1]);
        assertEquals("gopher://example.org:7070/0/a%20b", gopher("0f\t/a b\texample.org\t7070")[1]);
        assertEquals("https://example.org/", gopher("hWeb\tURL:https://example.org/\tx\t70")[1]);
        assertEquals("telnet://example.org:23", gopher("8BBS\t\texample.org\t23")[1]);
        String[] ask = gopher("1F\t/f\texample.org\t70\t?");
        assertEquals("gopher://example.org/1/f%09%09%3F", ask[1]);
        assertEquals("gopher://example.org/1/f%09%09!", ask[3]);
    }

    @Test void imageLinks() {
        assertTrue(isImg("gemini://a/b.PNG?x"));
        assertTrue(isImg("a.webp"));
        assertFalse(isImg("a.gmi?x=.png"));
        assertTrue(gimg("gopher://a.org/I/pic"));
        assertFalse(gimg("gopher://a.org/1/dir"));
        assertFalse(gimg("gemini://a.org/I/pic"));
    }

    @Test void colours() {
        assertEquals(0xff112233, col("#112233"));
        assertEquals(0xffaabbcc, col("#abc"));
        assertEquals(0x80112233, col("#11223380"));
        assertEquals(0xddaabbcc, col("#abcd"));
        for (String bad : new String[]{null, "", "red", "#12", "#zzzzzz", "#1234567"}) assertEquals(0, col(bad), bad);
    }

    @Test void xterm256() {
        assertEquals(B16[1], x256(1));
        assertEquals(0x000000, x256(16));
        assertEquals(0xff0000, x256(196));
        assertEquals(0x5f87af, x256(67));
        assertEquals(0xffffff, x256(231));
        assertEquals(0x080808, x256(232));
        assertEquals(0xeeeeee, x256(255));
    }

    @Test void gemstyleSheet() {
        HashMap<String, String> m = pst("~ Dark-Back-Color: #ABCDEF\n~ ## size: 0.85\n~ => dark-font-color: #f00\nplain: no\n");
        assertEquals("#abcdef", m.get("dark-back-color"));
        assertEquals("0.85", m.get("##size"));
        assertEquals("#f00", g(m, "=>", "dark-font-color"));
        assertEquals("#abcdef", g(m, "#", "dark-back-color"), "falls back to the page-wide value");
        assertFalse(m.containsKey("plain"));
    }

    @Test void declaredStylesheet() throws Exception {
        assertEquals("a.gmi.style", decl("# t\n=> a.gmi.style look\n".getBytes()));
        assertNull(decl("see a.gmi.style in text\n".getBytes()));
        assertNull(decl(null));
    }
}
