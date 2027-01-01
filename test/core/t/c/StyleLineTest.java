package t.c;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;

/** the Gemtext Style line (Evdog, 2026-12-31): a "~" last line carries the page's Gemstyle */
@Timeout(40)
class StyleLineTest {
    final TestNet net = new TestNet();

    @BeforeEach void on() { Net.SC.clear(); net.gsEnabled = true; }

    @Test void onlyTheLastLineOutsidePreformattedText() {
        assertArrayEquals(new String[]{"Hello world!\n", "~light-back-color:#234"}, Util.sline("Hello world!\n~light-back-color:#234"));
        assertArrayEquals(new String[]{"a\r\n", "~x:y"}, Util.sline("a\r\n~x:y\r\n"));
        assertNull(Util.sline("~x:y\nlast\n"), "not the last line");
        assertNull(Util.sline("a\n~x: y\n"), "no whitespace");
        assertNull(Util.sline("a\n~x:y\n\n"), "a blank line comes last");
        assertNull(Util.sline("```\n~x:y\n"), "inside preformatted text");
        assertNotNull(Util.sline("```\n```\n~x:y"));
        assertNull(Util.sline("```~x:y"));
        assertNull(Util.sline(""));
    }

    @Test void styleLineStylesAndLeavesThePage() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\n# Hi\n~family:serif;dark-back-color:#123;=>slant:italic;line-spacing:1.5\n")) {
            assertEquals("BODY[text/gemini]:# Hi\n", net.get(EdgeCaseTest.at("gemini", f, "/p.gmi")));
            assertEquals("#123", net.lastStyle.get("dark-back-color"));
            assertEquals("italic", net.lastStyle.get("=>slant"));
            assertEquals("#123", net.fin[2]);
            assertEquals("1.5", net.fin[3]);
        }
    }

    @Test void hiddenButNotAppliedWhenGemstyleIsOff() throws Exception {
        net.gsEnabled = false;
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\nx\n~dark-back-color:#123")) {
            assertEquals("BODY[text/gemini]:x\n", net.get(EdgeCaseTest.at("gemini", f, "/")));
            assertNull(net.lastStyle);
        }
    }

    @Test void otherGemtextProtocolsToo() throws Exception {
        try (Fake f = Fake.reply("2 text/gemini\r\nx\n~dark-back-color:#456\n")) {
            assertEquals("BODY[text/gemini]:x\n", net.get(EdgeCaseTest.at("spartan", f, "/")));
            assertEquals("#456", net.lastStyle.get("dark-back-color"));
        }
    }

    @Test void plainTextKeepsItsLastLine() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/plain\r\nx\n~y")) {
            assertEquals("BODY[text/plain]:x\n~y", net.get(EdgeCaseTest.at("gemini", f, "/")));
        }
    }
}
