package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;

@Timeout(40)
class IrcTest {
    static class Client extends Irc {
        final BlockingQueue<String> out = new LinkedBlockingQueue<>();
        Client(Net<?> n, String u) { super(n, u, "me"); }
        protected void line(String who, String msg, int kind) { out.add(kind + "|" + who + "|" + msg); }
        String find(String start) throws Exception {
            for (String s; (s = out.poll(10, TimeUnit.SECONDS)) != null; ) if (s.startsWith(start)) return s;
            throw new AssertionError("no line starting " + start);
        }
    }

    @Test void addresses() {
        TestNet n = new TestNet();
        Client a = new Client(n, "irc://bob@irc.example.org/%23room");
        assertEquals("irc.example.org", a.host);
        assertEquals("#room", a.chan);
        assertEquals("bob", a.nick);
        assertEquals(6667, a.port);
        Client b = new Client(n, "ircs://[::1]/x");
        assertEquals("::1", b.host);
        assertEquals(6697, b.port);
        assertNull(new Client(n, "irc://h").chan);
        assertEquals("ab", new Client(n, "irc://a!b@h/x").nick);
        assertEquals("tsubu", new Client(n, "irc://!@h/x").nick);
    }

    @Test void stripsColourCodes() { assertEquals("red bold", Irc.strip("\u000304,01red\u000f \u0002bold")); }

    @Test void actionDropsTheClosingCtcpByte() throws Exception {
        Client c = new Client(new TestNet(), "irc://h/room");
        c.got(":ann!a@h PRIVMSG #room :\u0001ACTION waves\u0001");
        assertEquals("3|ann|waves", c.find("3|"));
    }

    void chat(boolean tls) throws Exception {
        final Fake[] f = new Fake[1];
        Fake.Handler h = (s, in, o) -> {
            f[0].req(in); // NICK
            f[0].req(in); // USER
            send(o, ":srv 433 * me :taken\r\n");
            f[0].req(in); // NICK me_
            send(o, ":srv 001 me_ :welcome\r\nPING :abc\r\n");
            f[0].req(in); // JOIN
            f[0].req(in); // PONG
            send(o, ":ann!a@h PRIVMSG #room :hi me_\r\n:ann!a@h PRIVMSG #room :\u0001ACTION waves\u0001\r\n:ann!a@h PART #room :bye\r\n");
            while (!f[0].req(in).equals("<eof>")) { }
        };
        try (Fake s = f[0] = tls ? Fake.tls("a", h) : Fake.tcp(h)) {
            TestNet net = new TestNet();
            Client c = new Client(net, (tls ? "ircs" : "irc") + "://127.0.0.1:" + s.port + "/room");
            c.start();
            assertEquals("NICK me", s.next());
            assertEquals("USER me 0 * :tsubu", s.next());
            assertEquals("NICK me_", s.next());
            assertEquals("JOIN #room", s.next());
            assertEquals("PONG :abc", s.next());
            assertEquals("4|ann|hi me_", c.find("4|"));
            assertTrue(c.find("3|").startsWith("3|ann|waves"));
            assertEquals("1|null|ann left (bye)", c.find("1|null|ann"));
            c.say("hello");
            assertEquals("PRIVMSG #room :hello", s.next());
            c.say("/msg ann psst");
            assertEquals("PRIVMSG ann :psst", s.next());
            c.say("/whois ann");
            assertEquals("WHOIS ann", s.next());
            c.quit("done");
            assertEquals("QUIT :done", s.next());
            assertFalse(c.live());
            assertEquals(tls, net.pins.containsKey("127.0.0.1:" + s.port));
        }
    }

    @Test void plain() throws Exception { chat(false); }
    @Test void tls() throws Exception { chat(true); }

    @Test void changedCertificateStopsTheClient() throws Exception {
        try (Fake f = Fake.tls("b", (s, in, o) -> in.read())) {
            TestNet net = new TestNet();
            net.pins.put("127.0.0.1:" + f.port, "00");
            Client c = new Client(net, "ircs://127.0.0.1:" + f.port + "/room");
            c.start();
            assertTrue(c.find("1|null|Certificate changed").contains("Not connected"));
            c.join(10000);
            assertFalse(c.live());
        }
    }
}
