package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.util.concurrent.*;
import org.junit.jupiter.api.*;

/** reconnecting, silence, poke() and the less common messages */
@Timeout(60)
class IrcMoreTest {
    static IrcTest.Client client(Fake f) { return new IrcTest.Client(new TestNet(), "irc://127.0.0.1:" + f.port + "/room"); }

    @Test void notices() throws Exception {
        IrcTest.Client c = new IrcTest.Client(new TestNet(), "irc://h/room");
        String[][] cases = {
            {":a!b@c KICK #room bob :spam", "1|null|bob was kicked by a (spam)"},
            {":a!b@c NICK :z", "1|null|a is now z"},
            {":a!b@c QUIT :gone", "1|null|a quit (gone)"},
            {":a!b@c JOIN #room", "1|null|a joined #room"},
            {":a!b@c TOPIC #room :new", "1|null|Topic: new"},
            {":srv 332 me #room :old", "1|null|Topic: old"},
            {":srv 353 me = #room :a b", "1|null|Here: a b"},
            {":srv 404 me #room :cannot send", "1|null|cannot send"},
            {":srv NOTICE * :server says", "1|null|server says"},
            {":a!b@c NOTICE #room :psst", "0|-a-|psst"},
            {"@time=x :a!b@c PRIVMSG me :direct", "4|a → you|direct"},
            {"ERROR :closing", "1|null|closing"}};
        for (String[] x : cases) {
            c.got(x[0]);
            assertEquals(x[1], c.out.poll(), x[0]);
        }
        c.got(":srv 366 me #room :End of names");
        assertNull(c.out.poll());
    }

    @Test void sendsMeAndAnswersVersion() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            f[0].req(in);
            f[0].req(in);
            send(o, ":a!b@c PRIVMSG me :\u0001VERSION\u0001\r\n");
            while (!f[0].req(in).equals("<eof>")) { }
        })) {
            IrcTest.Client c = client(s);
            c.start();
            s.next();
            s.next();
            assertEquals("NOTICE a :\u0001VERSION tsubu\u0001", s.next());
            c.say("/me waves");
            assertEquals("PRIVMSG #room :\u0001ACTION waves\u0001", s.next());
            c.say("//slash");
            assertEquals("PRIVMSG #room :/slash", s.next());
            c.quit(null);
            assertEquals("QUIT :tsubu", s.next());
        }
    }

    @Test void reconnectsWhenTheServerHangsUp() throws Exception {
        final Fake[] f = new Fake[1];
        final Semaphore connections = new Semaphore(0);
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            f[0].req(in);
            f[0].req(in);
            connections.release();
            if (connections.availablePermits() > 1) while (!f[0].req(in).equals("<eof>")) { }
        })) {
            IrcTest.Client c = client(s);
            c.start();
            c.find("1|null|Disconnected.");
            c.find("1|null|Reconnecting");
            assertTrue(connections.tryAcquire(2, 15, TimeUnit.SECONDS));
            c.quit(null);
        }
    }

    @Test void aSilentServerIsPingedThenDropped() throws Exception {
        final Fake[] f = new Fake[1];
        final CountDownLatch shortened = new CountDownLatch(1);
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            f[0].req(in);
            f[0].req(in);
            shortened.await(10, TimeUnit.SECONDS);
            send(o, ":srv 372 me :motd\r\n"); // the next read starts with the short timeout
            while (!f[0].req(in).equals("<eof>")) { }
        })) {
            IrcTest.Client c = client(s);
            c.start();
            s.next();
            s.next();
            c.so.setSoTimeout(500); // 90 s in real life
            shortened.countDown();
            assertEquals("PING :tsubu", s.next());
            c.find("1|null|Error: no answer from server");
            c.find("1|null|Reconnecting");
            c.quit(null);
        }
    }

    @Test void pokeDropsADeadConnection() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            while (!f[0].req(in).equals("<eof>")) { }
        })) {
            IrcTest.Client c = client(s);
            c.start();
            s.next();
            s.next();
            c.rx = 0; // as if nothing had come for a long time
            c.poke();
            assertEquals("PING :tsubu", s.next());
            c.find("1|null|Reconnecting");
            c.quit(null);
        }
    }
}
