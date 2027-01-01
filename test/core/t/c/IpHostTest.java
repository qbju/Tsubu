package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.net.*;
import javax.net.ssl.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** IP literal hosts (127.0.0.1, [::1]) and localhost, on every protocol */
@Timeout(40)
class IpHostTest {
    final TestNet net = new TestNet();

    /** one TCP or TLS server on addr that answers every request with reply; returns its port */
    static int serve(String addr, boolean tls, String reply, String[] got) throws Exception {
        ServerSocket ss;
        if (tls) {
            KeyManagerFactory kf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kf.init(Fake.store("a"), "changeit".toCharArray());
            SSLContext c = SSLContext.getInstance("TLS");
            c.init(kf.getKeyManagers(), null, null);
            ss = c.getServerSocketFactory().createServerSocket(0, 5, InetAddress.getByName(addr));
        } else ss = new ServerSocket(0, 5, InetAddress.getByName(addr));
        Fake.daemon(() -> {
            try (ServerSocket x = ss) {
                for (;;) try (Socket s = x.accept()) {
                    s.setSoTimeout(5000);
                    byte[] b = Util.lb(s.getInputStream(), 8192);
                    got[0] = b == null ? null : new String(b, "UTF-8");
                    send(s.getOutputStream(), reply);
                }
            } catch (Exception e) { }
        });
        return ss.getLocalPort();
    }

    static boolean v6() { try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getByName("::1"))) { return true; } catch (Exception e) { return false; } }

    @ParameterizedTest @ValueSource(strings = {"127.0.0.1", "[::1]", "localhost"})
    void gemini(String h) throws Exception {
        if (h.startsWith("[")) Assumptions.assumeTrue(v6());
        String[] got = {null};
        int p = serve(h.equals("localhost") ? "127.0.0.1" : h.replaceAll("[\\[\\]]", ""), true, "20 text/gemini\r\nok\n", got);
        if (h.equals("localhost") && !InetAddress.getByName("localhost").getHostAddress().equals("127.0.0.1")) return;
        String u = "gemini://" + h + ":" + p + "/a";
        assertEquals("BODY[text/gemini]:ok\n", net.get(u));
        assertEquals(u, got[0]);
        assertNotNull(net.pins.get(h.replaceAll("[\\[\\]]", "") + ":" + p), "pinned by host:port");
        assertEquals("BODY[text/gemini]:ok\n", net.get(u), "the pin matches next time");
    }

    @ParameterizedTest @ValueSource(strings = {"spartan", "nex", "gopher", "finger"})
    void plain(String sch) throws Exception {
        for (String h : new String[]{"127.0.0.1", "[::1]"}) {
            if (h.startsWith("[") && !v6()) continue;
            String[] got = {null};
            int p = serve(h.replaceAll("[\\[\\]]", ""), false, sch.equals("spartan") ? "2 text/plain\r\nok" : "ok", got);
            String r = net.get(sch + "://" + h + ":" + p + (sch.equals("gopher") ? "/0/x" : "/x"));
            assertTrue(r.endsWith("ok"), sch + " " + h + ": " + r);
            if (sch.equals("spartan")) assertEquals(h + " /x 0", got[0]);
        }
    }

    @Test void relativeRedirectStaysOnTheIp() throws Exception {
        String[] got = {null};
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> send(o, f[0].req(in).endsWith("/old") ? "31 /new\r\n" : "20 text/plain\r\nmoved"))) {
            assertEquals("BODY[text/plain]:moved", net.get("gemini://127.0.0.1:" + s.port + "/old"));
            assertEquals("gemini://127.0.0.1:" + s.port + "/new", net.fin[0]);
        }
    }

    @Test void hostAndPortOfLiterals() {
        assertEquals("127.0.0.1", Util.host("gemini://127.0.0.1/"));
        assertEquals(1965, Util.port("gemini://127.0.0.1/", 1965));
        assertEquals("::1", Util.host("gemini://[::1]:1966/"));
        assertEquals(1966, Util.port("gemini://[::1]:1966/", 1965));
        assertEquals("::1", Util.host("gemini://[::1]/"));
        assertEquals(1965, Util.port("gemini://[::1]", 1965));
        assertEquals("gemini://127.0.0.1/b", Util.res("gemini://127.0.0.1", "b"));
    }
}
