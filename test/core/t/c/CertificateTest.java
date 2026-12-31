package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.junit.jupiter.api.*;

/** trust on first use, changed certificates and client certificates */
@Timeout(40)
class CertificateTest {
    final TestNet net = new TestNet();

    static String sha256(String cert) throws Exception {
        StringBuilder s = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(Fake.store(cert).getCertificate("k").getEncoded())) s.append(String.format("%02x", b));
        return s.toString();
    }

    static Fake page(String cert, int port, boolean wantClient) throws Exception {
        return Fake.tls(cert, port, wantClient, (s, in, o) -> { Util.line(in); send(o, "20 text/plain\r\nok"); });
    }

    @Test void firstCertificateIsPinnedAsSha256() throws Exception {
        try (Fake f = page("a", 0, false)) {
            net.get("gemini://127.0.0.1:" + f.port + "/");
            assertEquals(sha256("a"), net.pins.get("127.0.0.1:" + f.port));
            assertEquals("BODY[text/plain]:ok", net.get("gemini://127.0.0.1:" + f.port + "/"), "same certificate again");
        }
    }

    /** serve "a", then "b" on the same port */
    int pinThenSwap(String scheme, boolean wantClient) throws Exception {
        int port;
        try (Fake f = page("a", 0, wantClient)) {
            port = f.port;
            net.get(scheme + "://127.0.0.1:" + port + "/");
        }
        return port;
    }

    @Test void changedCertificateShowsAWarningAndCanBeForgotten() throws Exception {
        int port = pinThenSwap("gemini", false);
        try (Fake f = page("b", port, false)) {
            String p = net.get("gemini://127.0.0.1:" + port + "/");
            assertTrue(p.startsWith("GEM:# Certificate changed"), p);
            assertTrue(p.contains("Old: " + sha256("a")) && p.contains("New: " + sha256("b")), p);
            assertTrue(p.contains("about:forget?" + Net.TOKEN + "&127.0.0.1:" + port), p);
            assertEquals(sha256("a"), net.pins.get("127.0.0.1:" + port), "a warning must not replace the pin");
            net.pins.remove("127.0.0.1:" + port);
            assertEquals("BODY[text/plain]:ok", net.get("gemini://127.0.0.1:" + port + "/"));
        }
    }

    @Test void clientCertificateIsSent() throws Exception {
        net.keys.put("id:127.0.0.1", Fake.keyManager("me"));
        try (Fake f = page("a", 0, true)) {
            net.get("gemini://127.0.0.1:" + f.port + "/");
            assertEquals("CN=me", f.peers.poll(5, TimeUnit.SECONDS));
            net.get("gemini://127.0.0.1:" + f.port + "/");
            assertEquals("CN=me", f.peers.poll(5, TimeUnit.SECONDS), "also once the server is pinned");
        }
    }

    @Test void clientCertificateNeverReachesAChangedServer() throws Exception {
        net.keys.put("id:127.0.0.1", Fake.keyManager("me"));
        int port = pinThenSwap("gemini", true);
        try (Fake f = page("b", port, true)) {
            assertTrue(net.get("gemini://127.0.0.1:" + port + "/").startsWith("GEM:# Certificate changed"));
            assertNull(f.peers.poll(1, TimeUnit.SECONDS), "the handshake must fail before the client certificate goes out");
        }
    }

    @Test void status6AsksForAnIdentity() throws Exception {
        try (Fake f = Fake.tlsReply("a", "60 need a certificate\r\n")) {
            String u = "gemini://127.0.0.1:" + f.port + "/";
            assertNull(net.get(u));
            assertEquals("newId|127.0.0.1|" + u + "|need a certificate", net.events.get(0));
            net.keys.put("id:127.0.0.1", Fake.keyManager("me"));
            assertEquals("TEXT:Gemini 60 need a certificate", net.get(u), "with an identity the server's answer is shown");
        }
    }

    @Test void fingerprintIsLowerCaseHex() throws Exception {
        String s = Net.print((X509Certificate) Fake.store("a").getCertificate("k"));
        assertTrue(s.matches("[0-9a-f]{64}"));
        assertEquals(sha256("a"), s);
    }

    // ---- Gemstyle is fetched over TLS too ----
    @Test void gemstyleColoursFollowTheTheme() throws Exception {
        net.gsEnabled = net.styleNow = true;
        net.mode = 1;
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> send(o, f[0].req(in).endsWith(".style")
                ? "20 text/plain\r\n~ dark-back-color: #000001\n~ light-back-color: #fffffe\n~ line-spacing: 1.5\n"
                : "20 text/gemini\r\n# hi\n"))) {
            net.get("gemini://127.0.0.1:" + s.port + "/dark.gmi");
            assertEquals("#000001", net.fin[2]);
            assertEquals("1.5", net.fin[3]);
            net.dark = false;
            net.get("gemini://127.0.0.1:" + s.port + "/dark.gmi");
            assertEquals("#fffffe", net.fin[2]);
            net.gsEnabled = false;
            net.get("gemini://127.0.0.1:" + s.port + "/dark.gmi");
            assertNull(net.fin[2]);
        }
    }
}
