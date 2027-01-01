package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;

@Timeout(40)
class ProtocolTest {
    static String at(String scheme, Fake f, String path) { return scheme + "://127.0.0.1:" + f.port + path; }

    final TestNet net = new TestNet();

    // ---- Gemini ----
    @Test void geminiPage() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/gemini\r\n# Hi\n")) {
            assertEquals("BODY[text/gemini]:# Hi\n", net.get(at("gemini", f, "/p")));
            assertEquals(at("gemini", f, "/p"), f.next());
        }
    }

    @Test void geminiInputAndSecretInput() throws Exception {
        try (Fake f = Fake.tlsReply("a", "10 Name?\r\n")) {
            assertNull(net.get(at("gemini", f, "/i")));
            assertEquals("ask|Name?|" + at("gemini", f, "/i") + "|false|true", net.events.get(0));
        }
        try (Fake f = Fake.tlsReply("a", "11 Password\r\n")) {
            assertNull(net.get(at("gemini", f, "/s")));
            assertTrue(net.events.get(1).endsWith("|true|true"));
        }
    }

    @Test void secretQueriesAreCutBeforeSaving() {
        String u = "gemini://secret.example/x?hunter2";
        assertEquals(u, Net.clean(u));
        Net.SECRET.add(u);
        assertEquals("gemini://secret.example/x", Net.clean(u));
        Net.SECRET.remove(u);
    }

    @Test void geminiRedirectIsFollowed() throws Exception {
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> send(o, f[0].req(in).endsWith("/old") ? "31 new\r\n" : "20 text/plain\r\nmoved"))) {
            assertEquals("BODY[text/plain]:moved", net.get(at("gemini", s, "/old")));
            assertEquals(at("gemini", s, "/new"), net.fin[0]);
        }
    }

    @Test void redirectLoopStops() throws Exception {
        try (Fake f = Fake.tlsReply("a", "30 /again\r\n")) {
            assertEquals("TEXT:Too many redirects", net.get(at("gemini", f, "/")));
            assertEquals(4, f.got.size());
        }
    }

    @Test void redirectToTheWebIsOnlyALink() throws Exception {
        try (Fake f = Fake.tlsReply("a", "30 https://example.org/\r\n")) {
            String p = net.get(at("gemini", f, "/"));
            assertTrue(p.startsWith("GEM:# Redirect not followed"));
            assertTrue(p.contains("=> https://example.org/"));
            assertTrue(net.events.isEmpty());
        }
    }

    @Test void geminiErrors() throws Exception {
        for (String status : new String[]{"40 busy", "51 not found", "59 bad"}) {
            try (Fake f = Fake.tlsReply("a", status + "\r\n")) {
                assertEquals("TEXT:Gemini " + status, net.get(at("gemini", f, "/")));
            }
        }
    }

    // ---- Titan / Scroll / Kepler ----
    @Test void titanUploadsOnce() throws Exception {
        final BlockingQueue<String> body = new LinkedBlockingQueue<>();
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tls("a", (so, in, o) -> {
            f[0].req(in);
            body.add(new String(in.readNBytes(5), "UTF-8"));
            send(o, "20 text/plain\r\nsaved");
        })) {
            String u = at("titan", s, "/f;mime=text/plain;size=5");
            net.tdata = "hello".getBytes();
            assertEquals("BODY[text/plain]:saved", net.get(u));
            assertEquals(u, s.next());
            assertEquals("hello", body.poll(5, TimeUnit.SECONDS));
            assertNull(net.tdata);
            assertNull(net.get(u), "without data the host is asked to write it");
            assertEquals("titan|" + u, net.events.get(0));
        }
    }

    @Test void scroll() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 text/scroll\r\nAuthor\r\n2026-01-01\r\n2026-01-02\r\n# S\n")) {
            assertEquals("GEM:# S\n", net.get(at("scroll", f, "/")));
            assertEquals(at("scroll", f, "/") + " " + Util.langs() + "\t", f.next());
            assertTrue(net.lastSpartan);
        }
    }

    @Test void keplerPlain() throws Exception {
        try (Fake f = Fake.reply("20 6 2026 2027 text/plain\r\nkepler")) {
            assertEquals("BODY[text/plain]:kepler", net.get(at("kepler", f, "/")));
            assertEquals(at("kepler", f, "/") + " 0 " + Util.langs(), f.next());
        }
    }

    @Test void keplersOverTlsNeverDropsToPlain() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 6 2026 2027 text/plain\r\nsecure")) {
            assertEquals("BODY[text/plain]:secure", net.get(at("keplers", f, "/")));
        }
        try (Fake f = Fake.tlsReply("a", "30 kepler://127.0.0.1:1/\r\n")) {
            assertTrue(net.get(at("keplers", f, "/")).contains("It leaves TLS."));
        }
    }

    @Test void mercuryPlainTcpOneOrTwoDigitStatus() throws Exception {
        try (Fake f = Fake.reply("2 text/gemini\r\n=> /a A\nhi\n")) {
            assertEquals("BODY[text/gemini]:=> /a A\nhi\n", net.get(at("mercury", f, "/")));
            assertEquals(at("mercury", f, "/"), f.next());
        }
        try (Fake f = Fake.reply("20 text/plain\r\nok")) {
            assertEquals("BODY[text/plain]:ok", net.get(at("mercury", f, "/x")));
        }
        try (Fake f = Fake.reply("2\r\nbare")) {
            assertEquals("BODY[text/gemini]:bare", net.get(at("mercury", f, "/")));
        }
        final Fake[] r = new Fake[1];
        try (Fake f = r[0] = Fake.tcp((so, in, o) -> send(o, r[0].req(in).endsWith("/old") ? "3 /new\r\n" : "2 text/gemini\r\nnew"))) {
            net.get(at("mercury", f, "/old"));
            assertEquals(at("mercury", f, "/new"), net.fin[0]);
        }
        try (Fake f = Fake.reply("5 gone\r\n")) {
            assertTrue(net.get(at("mercury", f, "/")).contains("5 gone"));
        }
    }

    // ---- Spartan ----
    @Test void spartanPageDataAndRedirect() throws Exception {
        final Fake[] f = new Fake[1];
        final BlockingQueue<String> data = new LinkedBlockingQueue<>();
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            String[] r = f[0].req(in).split(" ");
            int n = Integer.parseInt(r[2]);
            if (n > 0) data.add(new String(in.readNBytes(n), "UTF-8"));
            send(o, r[1].equals("/old") ? "3 /new\r\n" : r[1].equals("/bad") ? "4 nope\r\n" : "2 text/gemini\r\nok\n");
        })) {
            assertEquals("BODY[text/gemini]:ok\n", net.get(at("spartan", s, "")));
            assertEquals("127.0.0.1 / 0", s.next());
            assertTrue(net.lastSpartan);
            net.get(at("spartan", s, "/post?a%20b"));
            assertEquals("127.0.0.1 /post 3", s.next());
            assertEquals("a b", data.poll(5, TimeUnit.SECONDS));
            net.get(at("spartan", s, "/old"));
            assertEquals(at("spartan", s, "/new"), net.fin[0]);
            assertEquals("TEXT:Spartan 4 nope", net.get(at("spartan", s, "/bad")));
        }
    }

    @Test void spartanEmptyPageAsksForInput() throws Exception {
        try (Fake f = Fake.reply("2 text/gemini\r\n")) {
            assertNull(net.get(at("spartan", f, "/e")));
            assertTrue(net.events.get(0).startsWith("ask|Empty page"));
        }
    }

    // ---- Gopher / Gopher+ ----
    @Test void gopherMenuTextSearchAndImages() throws Exception {
        try (Fake f = Fake.reply("iHello\t\tx\t70\r\n.\r\n")) {
            assertTrue(net.get(at("gopher", f, "/")).startsWith("MENU:iHello"));
            assertEquals("", f.next());
        }
        try (Fake f = Fake.reply("line\r\n.\r\n")) {
            assertEquals("BODY[text/plain]:line\r\n", net.get(at("gopher", f, "/0/file.txt")), "the closing dot is removed");
            assertEquals("/file.txt", f.next());
        }
        try (Fake f = Fake.reply("x")) {
            assertNull(net.get(at("gopher", f, "/7/search")));
            assertTrue(net.events.get(0).startsWith("ask|Search|"));
            net.get(at("gopher", f, "/7/search%09two%20words"));
            f.got.remove("<eof>");
            assertEquals("/search\ttwo words", f.next());
            assertEquals("BODY[image/gif]:x", net.get(at("gopher", f, "/g/a")));
            assertEquals("BODY[image/png]:x", net.get(at("gopher", f, "/I/a")));
            assertEquals("BODY[text/html]:x", net.get(at("gopher", f, "/h/a")));
            assertEquals("BODY[application/octet-stream]:x", net.get(at("gopher", f, "/9/a")));
        }
    }

    @Test void gopherRefusesInjectedLines() throws Exception {
        try (Fake f = Fake.reply("x")) {
            assertEquals("TEXT:Blocked: line break in address", net.get(at("gopher", f, "/0/a%0d%0aDELETE")));
        }
    }

    @Test void gopherPlus() throws Exception {
        try (Fake f = Fake.reply("+-1\r\nbody\r\n")) {
            net.get(at("gopher", f, "/0/d%09%09+"));
            assertEquals("/d\t+", f.next());
            assertEquals("MONO:body\r\n", net.get(at("gopher", f, "/0/d%09%09!")));
        }
        try (Fake f = Fake.reply("--1\r\nno such item\r\n")) {
            assertEquals("TEXT:Gopher+ error:\nno such item\r\n", net.get(at("gopher", f, "/0/d%09%09+")));
        }
    }

    @Test void gopherPlusAskForm() throws Exception {
        try (Fake f = Fake.reply("+-1\r\n+ASK:\r\n Ask: Name\r\n")) {
            assertNull(net.get(at("gopher", f, "/1/form%09%09%3F")));
            assertEquals("/form\t!", f.next());
            assertTrue(net.events.get(0).contains("Ask: Name"));
        }
        final Fake[] f = new Fake[1];
        try (Fake s = f[0] = Fake.tcp((so, in, o) -> {
            f[0].req(in);
            f[0].req(in);
            f[0].req(in);
            f[0].req(in);
            send(o, "+-1\r\nthanks\r\n");
        })) {
            net.gask = "bob\r\n";
            net.get(at("gopher", s, "/0/form%09%09%3F"));
            assertEquals("/form\t+\t1", s.next());
            assertEquals("+-1", s.next());
            assertEquals("bob", s.next());
            assertEquals(".", s.next());
            assertNull(net.gask);
        }
    }

    // ---- Nex / Finger / Text ----
    @Test void nex() throws Exception {
        try (Fake f = Fake.reply("=> a.txt\n")) {
            assertEquals("DIR:=> a.txt\n", net.get(at("nex", f, "/")));
            assertEquals("", f.next());
            assertEquals("BODY[text/plain]:=> a.txt\n", net.get(at("nex", f, "/a.txt")));
            assertEquals("a.txt", f.next());
            assertEquals("BODY[text/gemini]:=> a.txt\n", net.get(at("nex", f, "/a.gmi")));
        }
    }

    @Test void finger() throws Exception {
        try (Fake f = Fake.reply("Plan: none\n")) {
            assertEquals("MONO:Plan: none\n", net.get(at("finger", f, "/alice")));
            assertEquals("alice", f.next());
            assertEquals("TEXT:Blocked: line break in address", net.get(at("finger", f, "/a%0ab")));
        }
    }

    @Test void textProtocol() throws Exception {
        try (Fake f = Fake.reply("20 text/plain\r\nhello")) {
            assertEquals("DIR:hello", net.get(at("text", f, "/a b")));
            assertEquals(at("text", f, "/a%20b"), f.next());
        }
        try (Fake f = Fake.reply("20 text/gemini\r\n# T\n")) {
            assertEquals("BODY[text/gemini]:# T\n", net.get(at("text", f, "/")));
        }
        try (Fake f = Fake.reply("40 gone\r\n")) {
            assertEquals("TEXT:Text 40 gone", net.get(at("text", f, "/")));
        }
    }

    @Test void textProtocolOnPort1965IsTls() throws Exception {
        try (Fake f = Fake.tls("a", 1965, false, (s, in, o) -> { Util.line(in); send(o, "20 text/plain\r\nover tls"); })) {
            assertEquals("DIR:over tls", net.get("text://127.0.0.1:1965/"));
            assertTrue(net.pins.containsKey("127.0.0.1:1965"));
        }
    }

    // ---- Misfin ----
    @Test void misfinDelivers() throws Exception {
        try (Fake f = Fake.tls("a", 0, true, (s, in, o) -> { String l = Util.line(in); send(o, l.endsWith("hi there") ? "20 ok\r\n" : "59 no\r\n"); })) {
            net.keys.put("id:misfin", Fake.keyManager("sender"));
            net.misfin = "hi there";
            String p = net.get("misfin://bob@127.0.0.1:" + f.port);
            assertTrue(p.contains("Delivered."), p);
            assertEquals("CN=sender", f.peers.poll(5, TimeUnit.SECONDS));
        }
    }

    @Test void misfinNeedsAnAddress() throws Exception {
        net.misfin = null;
        assertNull(net.get("misfin://"));
        net.misfin = "x";
        assertEquals("TEXT:Misfin: address must be user@host", net.get("misfin://nohost"));
    }

    // ---- DICT / NNTP ----
    static Fake session(String greeting, Map<String, String> answers) throws Exception {
        final Fake[] f = new Fake[1];
        return f[0] = Fake.tcp((s, in, o) -> {
            send(o, greeting);
            for (String c; !(c = f[0].req(in)).equals("<eof>"); ) {
                if (c.equals("QUIT")) break;
                send(o, answers.getOrDefault(c, "500 unknown\r\n"));
            }
        });
    }

    @Test void dictDefineAndMatch() throws Exception {
        Map<String, String> a = new HashMap<>();
        a.put("CLIENT tsubu", "250 ok\r\n");
        a.put("DEFINE ! \"grain\"", "150 1 found\r\n151 \"grain\" wn \"WordNet\"\r\n a small seed\r\n.\r\n250 ok\r\n");
        a.put("DEFINE ! \"grian\"", "552 no match\r\n");
        a.put("MATCH ! . \"grian\"", "152 1 found\r\nwn \"grain\"\r\n.\r\n250 ok\r\n");
        try (Fake f = session("220 hi\r\n", a)) {
            String p = net.get(at("dict", f, "/d:grain"));
            assertTrue(p.contains("## WordNet") && p.contains("a small seed"), p);
            assertEquals("grain", net.fin[1]);
            String m = net.get(at("dict", f, "/d:grian"));
            assertTrue(m.contains("Close words") && m.contains("d:grain:wn"), m);
            assertNull(net.get(at("dict", f, "/")));
            assertTrue(net.events.get(0).startsWith("ask|Word to look up"));
        }
    }

    static Map<String, String> usenet() {
        Map<String, String> a = new HashMap<>();
        a.put("MODE READER", "200 ok\r\n");
        a.put("LIST ACTIVE", "215 list\r\nfj.test 2 1 y\r\ncomp.lang.java 9 1 y\r\n.\r\n");
        a.put("GROUP fj.test", "211 2 1 2 fj.test\r\n");
        a.put("OVER 1-2", "224 ok\r\n1\tfirst\tann <a@x>\tThu, 31 Dec 2026 10:00:00 +0900\t<1@x>\r\n2\t=?UTF-8?B?5pel5pys?=\tbob\t31 Dec 2026\t<2@x>\r\n.\r\n");
        a.put("ARTICLE 1", "220 1 <1@x>\r\nSubject: =?UTF-8?Q?hello_world?=\r\nFrom: ann\r\nNewsgroups: fj.test\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: quoted-printable\r\n\r\n=E6=97=A5\r\n..dot\r\n=> not a link\r\n.\r\n");
        return a;
    }

    @Test void nntpGroupsGroupAndArticle() throws Exception {
        try (Fake f = session("200 news\r\n", usenet())) {
            String l = net.get(at("nntp", f, ""));
            assertTrue(l.indexOf("comp.lang.java") < l.indexOf("fj.test"), l);
            String g = net.get(at("nntp", f, "/fj.test"));
            assertTrue(g.indexOf("日本") > 0 && g.indexOf("日本") < g.indexOf("first"), "newest first: " + g);
            String art = net.get(at("news", f, "/fj.test/1"));
            assertTrue(art.contains("# hello world") && art.contains("\n日\n.dot\n => not a link"), art);
        }
    }

    @Test void nntpsIsTls() throws Exception {
        Map<String, String> a = usenet();
        try (Fake f = Fake.tls("a", (s, in, o) -> {
            send(o, "200 news\r\n");
            for (String c; (c = Util.line(in)).length() > 0 && !c.equals("QUIT"); ) send(o, a.getOrDefault(c, "500 no\r\n"));
        })) {
            assertTrue(net.get(at("nntps", f, "")).contains("fj.test"));
        }
    }

    // ---- Guppy (UDP) ----
    /** answer the first request with these packets, in this order */
    static DatagramSocket guppy(String... packets) throws Exception {
        DatagramSocket ds = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        Fake.daemon(() -> {
            try {
                DatagramPacket p = new DatagramPacket(new byte[2048], 2048);
                ds.receive(p);
                for (String s : packets) {
                    byte[] b = s.getBytes("UTF-8");
                    ds.send(new DatagramPacket(b, b.length, p.getSocketAddress()));
                }
                while (true) ds.receive(new DatagramPacket(new byte[2048], 2048)); // acks
            } catch (IOException e) { }
        });
        return ds;
    }

    String guppyGet(String... packets) throws Exception {
        try (DatagramSocket ds = guppy(packets)) { return net.get("guppy://127.0.0.1:" + ds.getLocalPort() + "/"); }
    }

    @Test void guppyReassemblesOutOfOrderPackets() throws Exception {
        assertEquals("BODY[text/gemini]:one two", guppyGet("10 text/gemini\r\none ", "12\r\n", "11\r\ntwo"));
    }

    @Test void guppyPromptErrorAndRedirect() throws Exception {
        assertNull(guppyGet("1 Your name\r\n"));
        assertTrue(net.events.get(0).startsWith("ask|Your name|"));
        assertEquals("TEXT:Guppy error: broken", guppyGet("4 broken\r\n"));
        assertTrue(guppyGet("3 https://example.org/\r\n").contains("Redirect not followed"));
    }

    // ---- everything else ----
    @Test void otherSchemes() throws Exception {
        assertNull(net.get("mailto:a@example.org"));
        assertNull(net.get("https://example.org/"));
        assertEquals(Arrays.asList("external|mailto:a@example.org", "external|https://example.org/"), net.events);
        assertEquals("ABOUT:about:home", net.get("about:home"));
        assertEquals("TEXT:Blocked: line break in address", net.get("gemini://a/\r\nx"));
        assertThrows(Exception.class, () -> net.get("nonsense"));
    }

    @Test void inlineResources() throws Exception {
        try (Fake f = Fake.tlsReply("a", "20 image/png\r\nPNG")) { assertEquals("PNG", new String(net.raw(at("gemini", f, "/i.png")))); }
        try (Fake f = Fake.tlsReply("a", "51 no\r\n")) { assertNull(net.raw(at("gemini", f, "/i.png"))); }
        try (Fake f = Fake.reply("GIF")) {
            assertEquals("GIF", new String(net.raw(at("gopher", f, "/g/i.gif"))));
            assertEquals("GIF", new String(net.raw(at("nex", f, "/i.gif"))));
        }
        try (Fake f = Fake.reply("2 image/png\r\nSP")) { assertEquals("SP", new String(net.raw(at("spartan", f, "/i.png")))); }
        assertNull(net.raw("finger://127.0.0.1/x"));
    }
}
