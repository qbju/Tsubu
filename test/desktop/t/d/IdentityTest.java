package t.d;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import t.c.Fake;

/** client certificates: made here, imported from PEM, kept in ids.p12 and used in a handshake */
@Timeout(40)
class IdentityTest {
    static final String AL = "id:127.0.0.1";
    @TempDir Path dir;

    @BeforeEach @AfterEach void clean() throws Exception {
        assertTrue(Ids.DIR.getPath().contains("home-desktop"), "refusing to touch a real ~/.tsubu");
        Files.deleteIfExists(Ids.F.toPath());
        Ids.ks = null;
    }

    /** connect with the identity and return the subject the server saw */
    static String handshake() throws Exception {
        try (Fake f = Fake.tls("a", 0, true, (s, in, o) -> { in.read(); Fake.send(o, "20 text/plain\r\nok"); })) {
            Main app = new Main();
            try {
                app.fetch("gemini://127.0.0.1:" + f.port + "/", 0, new String[5]);
                return f.peers.poll(5, TimeUnit.SECONDS);
            } finally { app.f.dispose(); }
        }
    }

    @Test void createUseReloadAndDelete() throws Exception {
        assertNull(Ids.km(AL));
        Ids.create(AL, "me");
        Ids.create("id:misfin", "");
        assertEquals(java.util.List.of(AL, "id:misfin"), Ids.list());
        assertEquals("CN=me", Ids.who(AL));
        assertEquals("CN=tsubu", Ids.who("id:misfin"));
        java.security.cert.X509Certificate c = Ids.km(AL).getCertificateChain(AL)[0];
        c.checkValidity();
        c.verify(c.getPublicKey());
        Ids.ks = null; // as after a restart
        assertEquals("CN=me", handshake());
        Ids.delete(AL);
        Ids.ks = null;
        assertNull(Ids.km(AL));
        assertEquals(java.util.List.of("id:misfin"), Ids.list());
    }

    String openssl(String... args) throws Exception {
        java.util.List<String> c = new java.util.ArrayList<>();
        c.add("openssl");
        java.util.Collections.addAll(c, args);
        Process p = new ProcessBuilder(c).directory(dir.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
        assertEquals(0, p.waitFor(), String.join(" ", c));
        return out;
    }

    @ParameterizedTest @ValueSource(strings = {"rsa-pkcs8", "rsa-pkcs1", "ec-pkcs8", "ec-sec1"})
    void importPem(String kind) throws Exception {
        boolean rsa = kind.startsWith("rsa");
        openssl("req", "-x509", "-newkey", rsa ? "rsa:2048" : "ec", "-pkeyopt", rsa ? "rsa_keygen_bits:2048" : "ec_paramgen_curve:prime256v1",
            "-nodes", "-keyout", "key.pem", "-out", "cert.pem", "-days", "2", "-subj", "/CN=" + kind);
        String key = kind.equals("rsa-pkcs1") ? openssl("rsa", "-in", "key.pem", "-traditional")
            : kind.equals("ec-sec1") ? openssl("ec", "-in", "key.pem")
            : new String(Files.readAllBytes(dir.resolve("key.pem")), "UTF-8");
        String label = kind.equals("rsa-pkcs1") ? "RSA PRIVATE KEY" : kind.equals("ec-sec1") ? "EC PRIVATE KEY" : "PRIVATE KEY";
        assertTrue(key.contains("BEGIN " + label), key);
        assertEquals("CN=" + kind, Ids.importPem(new String(Files.readAllBytes(dir.resolve("cert.pem")), "UTF-8") + key, AL));
        Ids.ks = null;
        assertEquals("CN=" + kind, handshake());
    }

    @Test void brokenPemImportsNothing() {
        assertThrows(Exception.class, () -> Ids.importPem("not a pem", AL));
        assertNull(Ids.km(AL));
    }
}
