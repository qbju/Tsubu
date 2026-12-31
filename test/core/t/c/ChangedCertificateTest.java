package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** a wrong pin on every protocol that uses TLS */
@Timeout(40)
class ChangedCertificateTest {
    final TestNet net = new TestNet();

    static Fake server(int port) throws Exception {
        final Fake[] f = new Fake[1];
        return f[0] = Fake.tls("b", port, false, (s, in, o) -> { send(o, "200 hi\r\n"); f[0].req(in); });
    }

    void nothingWasSent(Fake f) throws Exception {
        Thread.sleep(300);
        for (String s : f.got) assertEquals("<eof>", s);
    }

    @ParameterizedTest @ValueSource(strings = {"gemini", "scroll", "keplers", "titan"})
    void warningPage(String scheme) throws Exception {
        try (Fake f = server(0)) {
            String k = "127.0.0.1:" + f.port;
            net.pins.put(k, "00");
            net.tdata = "secret upload".getBytes();
            assertTrue(net.get(scheme + "://" + k + "/").startsWith("GEM:# Certificate changed"));
            assertEquals("00", net.pins.get(k));
            nothingWasSent(f);
        }
    }

    @Test void textProtocolOverTls() throws Exception {
        try (Fake f = server(1965)) {
            net.pins.put("127.0.0.1:1965", "00");
            assertTrue(net.get("text://127.0.0.1:1965/").startsWith("GEM:# Certificate changed"));
            nothingWasSent(f);
        }
    }

    /** these throw instead: the desktop turns it into a dialog, Android shows the error text */
    @ParameterizedTest @ValueSource(strings = {"nntps://127.0.0.1:%d/", "misfin://bob@127.0.0.1:%d"})
    void refusedWithAnError(String url) throws Exception {
        try (Fake f = server(0)) {
            net.pins.put("127.0.0.1:" + f.port, "00");
            net.misfin = "secret mail";
            Exception e = assertThrows(Exception.class, () -> net.get(String.format(url, f.port)));
            assertTrue(e.getMessage().startsWith("PIN\n127.0.0.1:" + f.port + "\n00\n"), e.getMessage());
            nothingWasSent(f);
        }
    }

    @Test void styleSheetsAreNotFetched() throws Exception {
        Net.SC.clear();
        try (Fake f = server(0)) {
            net.pins.put("127.0.0.1:" + f.port, "00");
            String u = "gemini://127.0.0.1:" + f.port + "/x.style";
            assertEquals("", net.stl(u, new boolean[]{true, false}, u));
            nothingWasSent(f);
        }
    }
}
