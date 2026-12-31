package t.c;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.*;

/** edge cases for Old.java: DICT commands/errors, NNTP groups/XOVER/pagination, article folding and MIME */
@Timeout(40)
class OldTest {
    final TestNet net = new TestNet();
    static String at(String scheme, Fake f, String path) { return scheme + "://127.0.0.1:" + f.port + path; }

    // ---- DICT ----
    @Test void dictHelpers() {
        assertEquals("\"a\\\"b\\\\c\"", Old.dq("a\"b\\c"));
        assertEquals(" => x", Old.txt("=> x"));
        assertEquals(" # h", Old.txt("# h"));
        assertEquals(" * i", Old.txt("* i"));
        assertEquals(" ```", Old.txt("```"));
        assertEquals("plain", Old.txt("plain"));
    }

    @Test void dictQueryMatchNthAndSanitization() throws Exception {
        Map<String, String> a = new HashMap<>();
        a.put("CLIENT tsubu", "250 ok\r\n");
        a.put("DEFINE * \"grain\"", "150 2 found\r\n151 \"grain\" db1 \"First\"\r\none\r\n.\r\n151 \"grain\" db2 \"Second\"\r\ntwo\r\n.\r\n250 ok\r\n");
        a.put("DEFINE wn \"grain\"", "150 2 found\r\n151 \"grain\" wn \"One\"\r\nfirst\r\n.\r\n151 \"grain\" wn \"Two\"\r\nsecond\r\n.\r\n250 ok\r\n");
        a.put("DEFINE ! \"bad\"", "150 1 found\r\n151 \"bad\" wn \"DefaultDB\"\r\n# heading\r\n.\r\n250 ok\r\n");
        a.put("MATCH wn prefix \"gr\"", "152 2 found\r\nwn \"grain\"\r\nwn \"grass\"\r\n.\r\n250 ok\r\n");
        a.put("MATCH ! . \"zz\"", "552 no match\r\n");
        a.put("DEFINE ! \"err\"", "501 syntax error\r\n");
        try (Fake f = ProtocolTest.session("220 dict\r\n", a)) {
            String q = net.get(at("dict", f, "/?grain"));
            assertTrue(q.contains("## First") && q.contains("## Second"), q);

            String nth = net.get(at("dict", f, "/d:grain:wn:2"));
            assertTrue(nth.contains("## Two") && !nth.contains("## One"), nth);

            String san = net.get(at("dict", f, "/d:bad:in$valid"));
            assertTrue(san.contains("## DefaultDB") && san.contains(" # heading"), san);

            String m = net.get(at("dict", f, "/m:gr:wn:prefix:2"));
            assertTrue(m.contains("grass") && !m.contains("grain"), m);

            String miss = net.get(at("dict", f, "/m:zz"));
            assertTrue(miss.contains("Nothing found for \"zz\"."), miss);

            String err = net.get(at("dict", f, "/d:err"));
            assertTrue(err.contains("501 syntax error"), err);

            assertNull(net.get(at("dict", f, "/d:")));
            assertNull(net.get(at("dict", f, "/bad")));
        }
    }

    @Test void dictBadGreetingAndLongWord() throws Exception {
        try (Fake f = ProtocolTest.session("421 busy\r\n", Map.of())) {
            assertTrue(net.get(at("dict", f, "/d:hi")).contains("421 busy"));
        }
        String longWord = "a".repeat(950);
        String expected = "a".repeat(900);
        Map<String, String> a = new HashMap<>();
        a.put("CLIENT tsubu", "250 ok\r\n");
        a.put("DEFINE ! \"" + expected + "\"", "552 none\r\n");
        a.put("MATCH ! . \"" + expected + "\"", "552 none\r\n");
        try (Fake f = ProtocolTest.session("220 hi\r\n", a)) {
            String p = net.get(at("dict", f, "/d:" + longWord));
            assertEquals(expected, net.fin[1]);
            assertTrue(p.contains("Nothing found"), p);
        }
    }

    // ---- NNTP / Usenet ----
    @Test void newsGreetingAndQueryErrors() throws Exception {
        try (Fake f = ProtocolTest.session("400 down\r\n", Map.of())) {
            assertTrue(net.get(at("nntp", f, "")).contains("400 down"));
        }
        Map<String, String> a = new HashMap<>();
        a.put("MODE READER", "200 ok\r\n");
        a.put("LIST ACTIVE *java*", "215 list\r\n.\r\n");
        a.put("LIST ACTIVE", "503 denied\r\n");
        try (Fake f = ProtocolTest.session("201 read-only\r\n", a)) {
            assertNull(net.get(at("nntp", f, "/?")), "empty query prompts for a group");
            assertTrue(net.get(at("nntp", f, "/?ja$va")).contains("No groups."));
            assertTrue(net.get(at("nntp", f, "")).contains("503 denied"));
            assertTrue(net.get(at("nntp", f, "/bad$group")).contains("Not a newsgroup name"));
        }
    }

    @Test void newsGroupEmptyXoverFallbackAndOlderLink() throws Exception {
        Map<String, String> a = new HashMap<>();
        a.put("MODE READER", "200 ok\r\n");
        a.put("GROUP empty.grp", "211 0 1 0 empty.grp\r\n");
        a.put("GROUP miss.grp", "411 no such group\r\n");
        a.put("GROUP old.grp", "211 60 1 60 old.grp\r\n");
        a.put("OVER 11-60", "500 not implemented\r\n");
        a.put("XOVER 11-60", "224 ok\r\n60\tlatest\talice\t31 Dec 2026\t<60@x>\r\n.\r\n");
        a.put("OVER 1-10", "224 ok\r\n1\tearliest\tbob\t30 Dec 2026\t<1@x>\r\n.\r\n");
        try (Fake f = ProtocolTest.session("200 news\r\n", a)) {
            assertTrue(net.get(at("nntp", f, "/empty.grp")).contains("No articles."));
            assertTrue(net.get(at("nntp", f, "/miss.grp")).contains("411 no such group"));
            String g = net.get(at("nntp", f, "/old.grp"));
            assertTrue(g.contains("latest") && g.contains("?10 Older"), g);
            String older = net.get(at("nntp", f, "/old.grp?10"));
            assertTrue(older.contains("earliest") && !older.contains("Older"), older);
        }
    }

    @Test void articleFoldedHeadersUnclosedFenceAndErrors() throws Exception {
        Map<String, String> a = new HashMap<>();
        a.put("MODE READER", "200 ok\r\n");
        a.put("GROUP g.test", "211 1 1 1 g.test\r\n");
        a.put("ARTICLE 1", "220 1 <1@x>\r\nSubject: first line\r\n\tsecond line\r\nFrom: ann\r\n\r\n```java\nint x = 1;\n.\r\n");
        a.put("ARTICLE 99", "423 no such article\r\n");
        a.put("GROUP no.grp", "411 nope\r\n");
        try (Fake f = ProtocolTest.session("200 news\r\n", a)) {
            String art = net.get(at("nntp", f, "/g.test/1"));
            assertTrue(art.contains("# first line second line"), art);
            assertTrue(art.endsWith("```\n\n=> " + at("nntp", f, "/g.test") + " g.test\n"), art);
            assertTrue(net.get(at("nntp", f, "/g.test/99")).contains("423 no such article"));
            assertTrue(net.get(at("nntp", f, "/no.grp/1")).contains("411 nope"));
        }
    }

    @Test void mimeSkipsPgpSignatureAndHandlesNonTextParts() {
        String mixed = "--B\nContent-Type: text/plain\n\nhello\n--B\nContent-Type: application/pgp-signature\n\nSIG\n--B--";
        assertEquals("hello\n", Old.part("multipart/mixed; boundary=B", null, mixed, 0));

        String altOnlyHtml = "--B\nContent-Type: text/html\n\n<b>hi</b>\n--B--";
        assertEquals("[text/html]", Old.part("multipart/alternative; boundary=B", null, altOnlyHtml, 0));

        assertEquals("[image/png, 4 bytes]", Old.part("image/png; name=x.png", null, "1234", 0));
    }

    @Test void encodedWordsAndQuotedPrintableEdgeCases() throws Exception {
        assertEquals("foobar", Old.ew("=?UTF-8?Q?foo?=   =?UTF-8?Q?bar?="));
        assertEquals("=?NO_SUCH?B?YQ==?=", Old.ew("=?NO_SUCH?B?YQ==?="));
        assertEquals("ab=ZZ", new String(Old.qp("a=\nb=ZZ", false), "UTF-8"));
        assertEquals("hello world", new String(Old.qp("hello_world", true), "UTF-8"));
        assertEquals("hello_world", new String(Old.qp("hello_world", false), "UTF-8"));
        assertEquals("utf-8", Old.prm("text/plain; charset=\"utf-8\"; x=1", "charset"));
        assertNull(Old.prm(null, "charset"));
    }
}
