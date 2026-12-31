package t.c;

import static org.junit.jupiter.api.Assertions.*;
import static t.c.Fake.send;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Timeout(40)
class StreamingTest {
    /** records live updates; releases the server after each one so no test depends on timing */
    static class Live extends TestNet {
        final List<String> parts = Collections.synchronizedList(new ArrayList<String>());
        final Semaphore seen = new Semaphore(0);
        volatile int stopAfter = Integer.MAX_VALUE, asks;
        protected boolean part(byte[] b, String mime, String u, boolean sp) {
            if (b == null) return ++asks < 1000 && parts.size() < stopAfter;
            try { parts.add(new String(b, "UTF-8")); } catch (IOException e) { throw new UncheckedIOException(e); }
            seen.release();
            return parts.size() < stopAfter;
        }
    }

    static void await(Semaphore s) throws Exception { if (!s.tryAcquire(10, TimeUnit.SECONDS)) throw new AssertionError("no live update"); }

    /** every protocol whose text body goes live */
    @ParameterizedTest
    @CsvSource({
        "gemini,true,'20 text/gemini',''",
        "scroll,true,'20 text/plain','a\r\nb\r\nc\r\n'",
        "keplers,true,'20 1 2 3 text/plain',''",
        "kepler,false,'20 1 2 3 text/plain',''",
        "spartan,false,'2 text/plain',''",
        "text,false,'20 text/gemini',''",
        "nex,false,'',''",
        "finger,false,'',''",
        "gopher,false,'',''"
    })
    void linesShowBeforeTheConnectionCloses(String scheme, boolean tls, String header, String extra) throws Exception {
        final Live net = new Live();
        Fake.Handler h = (s, in, o) -> {
            Util.line(in);
            if (header.length() > 0) send(o, header + "\r\n" + extra);
            send(o, "first\nhalf");
            await(net.seen); // only goes on once the client has shown the first line
            send(o, " done\n");
            await(net.seen);
        };
        try (Fake f = tls ? Fake.tls("a", h) : Fake.tcp(h)) {
            String path = scheme.equals("gopher") ? "/0/s" : scheme.equals("nex") ? "/s.txt" : "/s";
            String page = net.get(scheme + "://127.0.0.1:" + f.port + path);
            assertEquals(Arrays.asList("first\n", "first\nhalf done\n"), net.parts, "only whole lines are shown");
            assertTrue(page.endsWith("first\nhalf done\n"), page);
        }
    }

    @Test void leavingThePageClosesTheSocket() throws Exception {
        final Live net = new Live();
        net.stopAfter = 1;
        final CountDownLatch closed = new CountDownLatch(1);
        try (Fake f = Fake.tcp((s, in, o) -> {
            Util.line(in);
            send(o, "one\n");
            try { while (in.read() >= 0) { } } finally { closed.countDown(); }
        })) {
            assertEquals("MONO:one\n", net.get("finger://127.0.0.1:" + f.port + "/u"));
            assertTrue(closed.await(10, TimeUnit.SECONDS), "the server never saw the client hang up");
        }
    }

    static byte[] read(Live net, Fake f, int timeout, String mime) throws Exception {
        try (Socket so = new Socket("127.0.0.1", f.port)) {
            so.setSoTimeout(timeout);
            return net.rd(so, so.getInputStream(), mime, "u", false);
        }
    }

    @Test void aSilentServerStillTimesOut() throws Exception {
        try (Fake f = Fake.tcp((s, in, o) -> in.read())) {
            assertThrows(SocketTimeoutException.class, () -> read(new Live(), f, 1200, "text/plain"));
        }
    }

    @Test void aLiveStreamHasNoReadTimeout() throws Exception {
        final Live net = new Live();
        try (Fake f = Fake.tcp((s, in, o) -> {
            send(o, "a\n");
            await(net.seen);
            Thread.sleep(2500); // longer than the socket timeout
            send(o, "b\n");
        })) {
            assertEquals("a\nb\n", new String(read(net, f, 1200, "text/plain")));
        }
    }

    @Test void binaryBodiesAreNotStreamed() throws Exception {
        final Live net = new Live();
        try (Fake f = Fake.tcp((s, in, o) -> { send(o, "x\n"); Thread.sleep(800); send(o, "y\n"); })) {
            assertEquals("x\ny\n", new String(read(net, f, 5000, "image/png")));
            assertTrue(net.parts.isEmpty());
        }
    }

    static byte[] lines(int bytes) {
        byte[] b = new byte[bytes];
        Arrays.fill(b, (byte) 'z');
        for (int i = 99; i < bytes; i += 100) b[i] = '\n';
        return b;
    }

    @Test void a9MBPageThatNeverWentLiveIsRefused() throws Exception {
        byte[] big = new byte[9 << 20]; // no line break, so nothing can go live
        Arrays.fill(big, (byte) 'z');
        try (Fake f = Fake.tcp((s, in, o) -> o.write(big))) {
            IOException e = assertThrows(IOException.class, () -> read(new Live(), f, 5000, "text/plain"));
            assertEquals("Larger than 8 MB", e.getMessage());
        }
    }

    @Test void aLiveStreamKeepsOnlyTheTail() throws Exception {
        final Live net = new Live();
        try (Fake f = Fake.tcp((s, in, o) -> {
            send(o, "start\n");
            await(net.seen);
            o.write(lines(9 << 20));
            send(o, "the end\n");
        })) {
            String s = new String(read(net, f, 5000, "text/plain"));
            assertTrue(s.length() <= 8 << 20, "kept " + s.length());
            assertTrue(s.length() >= 4 << 20, "kept " + s.length());
            assertTrue(s.endsWith("the end\n"));
            assertFalse(s.startsWith("start"));
        }
    }
}
