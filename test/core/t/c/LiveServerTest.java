package t.c;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** integration tests against real molly-brown (Gemini) and pygopherd (Gopher) daemons in CI */
@Timeout(30)
@EnabledIfSystemProperty(named = "tsubu.live", matches = "1")
class LiveServerTest {
    final TestNet net = new TestNet();

    @Test void mollyBrownGemini() throws Exception {
        int port = Integer.getInteger("tsubu.molly.port", 1965);
        String base = "gemini://127.0.0.1:" + port;
        String index = net.get(base + "/");
        assertTrue(index.startsWith("BODY[text/gemini]:") && index.contains("Hello from molly-brown"), index);
        assertTrue(net.pins.containsKey("127.0.0.1:" + port), "server certificate must be pinned");

        String sub = net.get(base + "/sub/note.gmi");
        assertTrue(sub.startsWith("BODY[text/gemini]:") && sub.contains("Subpage"), sub);

        String missing = net.get(base + "/missing.gmi");
        assertTrue(missing.startsWith("TEXT:Gemini 51"), missing);
    }

    @Test void pygopherdGopher() throws Exception {
        int port = Integer.getInteger("tsubu.gopher.port", 7070);
        String base = "gopher://127.0.0.1:" + port;
        String menu = net.get(base + "/");
        assertTrue(menu.startsWith("MENU:") && menu.contains("hello.txt"), menu);

        String file = net.get(base + "/0/hello.txt");
        assertTrue(file.startsWith("BODY[text/plain]:") && file.contains("Hello from pygopherd"), file);
        assertFalse(file.endsWith(".\r\n"), "closing dot should be stripped: " + file);
    }
}
