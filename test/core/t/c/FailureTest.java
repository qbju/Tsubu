package t.c;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** broken and missing servers */
@Timeout(60)
class FailureTest {
    final TestNet net = new TestNet();

    @ParameterizedTest @ValueSource(strings = {"gemini", "gopher", "spartan", "nex", "finger", "text", "kepler", "dict", "nntp"})
    void nothingListening(String scheme) throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0)) { port = s.getLocalPort(); }
        assertThrows(ConnectException.class, () -> net.get(scheme + "://127.0.0.1:" + port + "/x"));
    }

    @Test void notATlsServer() throws Exception {
        try (Fake f = Fake.reply("20 text/plain\r\nplain")) {
            assertThrows(IOException.class, () -> net.get("gemini://127.0.0.1:" + f.port + "/"));
            assertTrue(net.pins.isEmpty());
        }
    }

    @Test void hangsUpBeforeAHeader() throws Exception {
        try (Fake f = Fake.tlsReply("a", "")) {
            assertEquals("TEXT:Gemini ", net.get("gemini://127.0.0.1:" + f.port + "/"));
        }
        try (Fake f = Fake.reply("")) {
            assertEquals("TEXT:Spartan ", net.get("spartan://127.0.0.1:" + f.port + "/"));
        }
    }

    @Test void hangsUpInsideAHeader() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/pl")) {
            assertEquals("BODY[text/pl]:", net.get("gemini://127.0.0.1:" + f.port + "/"));
        }
    }

    // both of these wait out Guppy's 30 s limit
    @Test void guppyLostPacket() throws Exception {
        try (DatagramSocket ds = ProtocolTest.guppy("10 text/gemini\r\na", "12\r\n")) {
            assertTrue(net.get("guppy://127.0.0.1:" + ds.getLocalPort() + "/").startsWith("TEXT:Guppy: incomplete page"));
        }
    }

    @Test void guppyNoAnswer() throws Exception {
        try (DatagramSocket ds = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"))) {
            assertEquals("TEXT:Guppy: timed out", net.get("guppy://127.0.0.1:" + ds.getLocalPort() + "/"));
        }
    }
}
