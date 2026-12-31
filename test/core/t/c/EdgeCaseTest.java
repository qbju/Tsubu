package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.util.*;
import org.junit.jupiter.api.*;

/** edge cases for Irc and Net */
@Timeout(40)
class EdgeCaseTest {
    final TestNet net = new TestNet();
    static String at(String scheme, Fake f, String path) { return scheme + "://127.0.0.1:" + f.port + path; }

    // ---- Irc ----
    @Test void ircAddressParsingEdgeCases() {
        IrcTest.Client a = new IrcTest.Client(net, "irc://h:6668/##room,key?ignored");
        assertEquals(6668, a.port);
        assertEquals("#room", a.chan);
        IrcTest.Client b = new IrcTest.Client(net, "ircs://[::1]:7000/test");
        assertEquals("::1", b.host);
        assertEquals(7000, b.port);
        IrcTest.Client c = new IrcTest.Client(net, "irc://h:notaport/r");
        assertEquals(6667, c.port);
    }

    @Test void ircGotEdgeCases() throws Exception {
        IrcTest.Client c = new IrcTest.Client(net, "irc://h/");
        assertNull(c.chan);
        c.got(":srv 001 newnick :Welcome home");
        assertEquals("newnick", c.nick);
        assertEquals("1|null|Welcome home", c.out.poll());

        c.got(":newnick!u@h NICK :renamed");
        assertEquals("renamed", c.nick);
        assertEquals("1|null|newnick is now renamed", c.out.poll());

        c.got(":bob!u@h PART #x");
        assertEquals("1|null|bob left", c.out.poll());
        c.got(":bob!u@h QUIT");
        assertEquals("1|null|bob quit", c.out.poll());
        c.got(":op!u@h KICK #x bob");
        assertEquals("1|null|bob was kicked by op", c.out.poll());
        c.got(":srv 002 renamed :Your host");
        assertEquals("1|null|Your host", c.out.poll());
        c.got(":srv 333 renamed #x op 123");
        assertNull(c.out.poll());
        c.got(":bob!u@h PRIVMSG #x");
        assertNull(c.out.poll());
        c.got(":bob!u@h PRIVMSG #x :\u0001VERSION\u0001");
        assertNull(c.out.poll(), "VERSION in a channel is ignored");
        c.got(":bob!u@h PRIVMSG renamed :\u0001PING 1\u0001");
        assertNull(c.out.poll(), "non-VERSION CTCP is ignored");
    }

    @Test void ircSayWithoutChannelAndCommands() throws Exception {
        IrcTest.Client noChan = new IrcTest.Client(net, "irc://h/");
        noChan.say("");
        assertNull(noChan.out.poll());
        noChan.say("hello");
        assertEquals("1|null|No channel. Use /join #name", noChan.find("1|"));
        assertThrows(Exception.class, () -> noChan.send("PING"));
        noChan.quit("bye");
        noChan.quit("again"); // idempotent
        assertEquals("1|null|Left.", noChan.out.poll());
        assertNull(noChan.out.poll());
        noChan.poke(); // returns immediately when bye
    }

    @Test void ircRawQuoteAndMsgWithoutSpace() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> { while (!f[0].req(in).equals("<eof>")) { } })) {
            IrcTest.Client c = new IrcTest.Client(net, "irc://127.0.0.1:" + s.port + "/room");
            c.start();
            s.next(); // NICK
            s.next(); // USER
            c.say("/raw PING :1");
            assertEquals("PING :1", s.next());
            c.say("/quote PONG :1");
            assertEquals("PONG :1", s.next());
            c.say("/msg onlynick");
            assertEquals("MSG onlynick", s.next());
            c.say("/quit bye");
            assertEquals("QUIT :bye", s.next());
            assertFalse(c.live());
        }
    }

    // ---- Net ----
    @Test void netCleanAndExternalSchemes() throws Exception {
        assertNull(Net.clean(null));
        String noQ = "gemini://s.example/plain";
        Net.SECRET.add(noQ);
        try { assertEquals(noQ, Net.clean(noQ)); } finally { Net.SECRET.remove(noQ); }

        for (String u : new String[]{"tel:+123", "xmpp:a@b", "magnet:?xt=1"}) {
            assertNull(net.get(u));
        }
        assertEquals(Arrays.asList("external|tel:+123", "external|xmpp:a@b", "external|magnet:?xt=1"), net.events);
    }

    @Test void redirectFromTitanSecretPropagationAndNonWebScheme() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> {
            String r = f[0].req(in);
            send(o, r.startsWith("titan:") ? "30 /after\r\n" : "20 text/plain\r\nok");
        })) {
            net.tdata = "body".getBytes();
            String tu = at("titan", s, "/up;mime=text/plain;size=4");
            Net.SECRET.add(tu);
            try {
                assertEquals("BODY[text/plain]:ok", net.get(tu));
                String dest = at("gemini", s, "/after");
                assertEquals(dest, net.fin[0]);
                assertTrue(Net.SECRET.contains(dest), "SECRET must propagate across redirect");
                Net.SECRET.remove(dest);
            } finally { Net.SECRET.remove(tu); }
        }
        try (Fake s = Fake.tlsReply("a", "30 ftp://files.example/\r\n")) {
            String p = net.get(at("gemini", s, "/"));
            assertTrue(p.startsWith("GEM:# Redirect not followed\n\nftp://files.example/"), p);
            assertFalse(p.contains("=> ftp://"), p);
        }
    }

    @Test void spartanInpPromptAndNexUnknownExtension() throws Exception {
        String u = "spartan://127.0.0.1:1/search";
        Util.INP.put(u, "Search term");
        try (Fake f = Fake.reply("2 text/plain\r\nnever")) {
            String su = at("spartan", f, "/search");
            Util.INP.put(su, "Search term");
            try {
                assertNull(net.get(su));
                assertEquals("ask|Search term|" + su + "|false|true", net.events.get(0));
            } finally { Util.INP.remove(su); }
        } finally { Util.INP.remove(u); }

        try (Fake f = Fake.reply("bin")) {
            assertEquals("BODY[application/octet-stream]:bin", net.get(at("nex", f, "/file.unknownext123")));
        }
    }

    @Test void textProtocolTlsRedirectAndEmptyMeta() throws Exception {
        try (Fake f = Fake.tls("a", 1965, false, (s, in, o) -> {
            String r = Util.line(in);
            send(o, r.endsWith("/plain") ? "30 text://127.0.0.1:1961/\r\n" : "20 \r\n=> item");
        })) {
            assertTrue(net.get("text://127.0.0.1:1965/plain").contains("It leaves TLS."));
            assertEquals("DIR:=> item", net.get("text://127.0.0.1:1965/empty"));
        }
    }

    @Test void rawGopherCrlfAndStlGuardsAndChangedRethrow() throws Exception {
        try (Fake f = Fake.reply("x")) { assertNull(net.raw(at("gopher", f, "/0/a%0d%0ab"))); }
        boolean[] flags = {true, false};
        assertEquals("", net.stl("gopher://127.0.0.1/1/", flags, "gemini://x/"));
        assertEquals("", net.stl("gemini://127.0.0.1/a.style?q=1", flags, "gemini://x/"));
        IllegalStateException boom = new IllegalStateException("tls error");
        assertSame(boom, assertThrows(IllegalStateException.class, () -> net.changed(boom, "gemini://x/")));
    }

    @Test void guppyIgnoresMalformedPacketAndHandlesLowEofSeq() throws Exception {
        try (var ds = ProtocolTest.guppy("no-crlf-here", "10 text/plain\r\nok", "11\r\n")) {
            assertEquals("BODY[text/plain]:ok", net.get("guppy://127.0.0.1:" + ds.getLocalPort() + "/"));
        }
        try (var ds = ProtocolTest.guppy("0 text/plain\r\nok", "1\r\n")) {
            assertEquals("BODY[text/plain]:ok", net.get("guppy://127.0.0.1:" + ds.getLocalPort() + "/"));
        }
    }
}
