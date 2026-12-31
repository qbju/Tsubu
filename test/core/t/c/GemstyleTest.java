package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.util.*;
import org.junit.jupiter.api.*;

/** where the stylesheet of a page comes from */
@Timeout(40)
class GemstyleTest {
    final TestNet net = new TestNet();
    final Map<String, String> files = new HashMap<>();
    Fake s;
    String base;

    @BeforeEach void start() throws Exception {
        Net.SC.clear();
        net.gsEnabled = true;
        s = Fake.tls("a", (so, in, o) -> {
            String u = s.req(in), path = u.substring(u.indexOf('/', 9));
            send(o, files.containsKey(path) ? "20 text/plain\r\n" + files.get(path) : "51 no\r\n");
        });
        base = "gemini://127.0.0.1:" + s.port;
    }

    @AfterEach void stop() throws Exception { s.close(); }

    static String sheet(String colour) { return "~ dark-back-color: " + colour + "\n"; }

    String colour(String path, String meta, String body) {
        Map<String, String> m = net.gemstyle(base + path, meta, new boolean[]{true, false}, body.getBytes());
        return m == null ? null : m.get("dark-back-color");
    }

    @Test void namedInTheHeader() {
        files.put("/h.style", sheet("#111111"));
        assertEquals("#111111", colour("/d/p.gmi", "text/gemini; style=/h.style", ""));
        assertNull(colour("/d/p.gmi", "text/gemini; style=none", "=> /h.style x.gmi.style\n"));
    }

    @Test void declaredInThePage() {
        files.put("/d/x.gmi.style", sheet("#222222"));
        assertEquals("#222222", colour("/d/p.gmi", "text/gemini", "=> x.gmi.style style\n"));
    }

    @Test void undeclaredFilesOnlyWhenAsked() {
        files.put("/d/p.gmi.style", sheet("#333333"));
        assertNull(colour("/d/p.gmi", "text/gemini", ""));
        net.mode = 1;
        assertEquals("#333333", colour("/d/p.gmi", "text/gemini", ""), "next to the page");
    }

    @Test void directoryAndRootFiles() {
        net.mode = 1;
        files.put("/d/d.gmi.style", sheet("#444444"));
        files.put("/root.gmi.style", sheet("#555555"));
        assertEquals("#444444", colour("/d/other.gmi", "text/gemini", ""));
        assertEquals("#555555", colour("/top", "text/gemini", ""));
    }

    @Test void largerThan8KBIsIgnored() {
        files.put("/big.style", sheet("#666666") + "x".repeat(8200));
        assertNull(colour("/p", "text/gemini;style=/big.style", ""));
    }

    @Test void theNetworkIsOnlyUsedWhenAllowedAndAnswersAreCached() {
        files.put("/c.style", sheet("#777777"));
        boolean[] net1 = {false, false};
        assertNull(net.gemstyle(base + "/p", "style=/c.style", net1, new byte[0]));
        assertTrue(net1[1], "it must say that it wanted the network");
        assertTrue(s.got.isEmpty());
        assertEquals("#777777", colour("/p", "style=/c.style", ""));
        files.clear();
        assertEquals("#777777", colour("/p", "style=/c.style", ""), "cached");
        assertEquals(1, s.got.size());
    }

    @Test void theHostRestylesLater() throws Exception {
        files.put("/p.gmi", "");
        Fake.Handler h = (so, in, o) -> { Util.line(in); send(o, "20 text/gemini;style=/l.style\r\n# x\n"); };
        try (Fake p = Fake.tls("a", h)) {
            net.get("gemini://127.0.0.1:" + p.port + "/");
            assertEquals("text/gemini;style=/l.style", net.fin[4]);
        }
    }
}
