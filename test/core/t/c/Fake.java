package t.c;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** Local TCP / TLS servers and throw-away certificates: no test touches the internet. */
public final class Fake implements AutoCloseable {
    public interface Handler { void run(Socket s, InputStream in, OutputStream out) throws Exception; }

    private static final char[] PW = "changeit".toCharArray();
    private static final Map<String, KeyStore> STORES = new HashMap<>();

    final ServerSocket ss;
    public final int port;
    /** request lines, in the order the server read them */
    public final BlockingQueue<String> got = new LinkedBlockingQueue<>();
    /** client certificate subjects seen by a TLS server ("" = none sent) */
    public final BlockingQueue<String> peers = new LinkedBlockingQueue<>();
    volatile Throwable error;
    private final List<Socket> open = Collections.synchronizedList(new ArrayList<Socket>());

    private Fake(ServerSocket ss, final Handler h) {
        this.ss = ss;
        port = ss.getLocalPort();
        daemon(() -> {
            while (!ss.isClosed()) {
                final Socket s;
                try { s = ss.accept(); } catch (IOException e) { return; }
                open.add(s);
                daemon(() -> {
                    try (Socket x = s) {
                        x.setSoTimeout(10000);
                        if (x instanceof SSLSocket) {
                            ((SSLSocket) x).startHandshake();
                            if (((SSLSocket) x).getWantClientAuth()) {
                                try { peers.add(((X509Certificate) ((SSLSocket) x).getSession().getPeerCertificates()[0]).getSubjectX500Principal().getName()); }
                                catch (SSLPeerUnverifiedException e) { peers.add(""); }
                            }
                        }
                        h.run(x, x.getInputStream(), x.getOutputStream());
                    } catch (IOException e) {
                        // the client hanging up is part of several tests
                    } catch (Throwable e) { error = e; }
                });
            }
        });
    }

    static void daemon(Runnable r) { Thread t = new Thread(r); t.setDaemon(true); t.start(); }

    public static Fake tcp(Handler h) throws Exception { return new Fake(new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")), h); }

    public static Fake tls(String cert, Handler h) throws Exception { return tls(cert, 0, false, h); }

    public static Fake tls(String cert, int port, boolean wantClient, Handler h) throws Exception {
        KeyManagerFactory kf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kf.init(store(cert), PW);
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(kf.getKeyManagers(), new TrustManager[]{new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] x, String a) { }
            public void checkServerTrusted(X509Certificate[] x, String a) { }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }}, null);
        SSLServerSocket s = (SSLServerSocket) c.getServerSocketFactory().createServerSocket();
        s.setReuseAddress(true);
        s.bind(new InetSocketAddress("127.0.0.1", port), 50);
        if (wantClient) s.setWantClientAuth(true);
        return new Fake(s, h);
    }

    /** an EC key and self-signed certificate made by keytool, one per name */
    public static synchronized KeyStore store(String name) throws Exception {
        KeyStore k = STORES.get(name);
        if (k != null) return k;
        Path d = Files.createTempDirectory("tsubu-cert");
        Path f = d.resolve(name + ".p12");
        Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/keytool", "-genkeypair", "-keystore", f.toString(),
            "-storetype", "PKCS12", "-storepass", new String(PW), "-alias", "k", "-keyalg", "EC", "-groupname", "secp256r1",
            "-dname", "CN=" + name, "-validity", "2").redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
        if (p.waitFor() != 0) throw new IOException("keytool: " + out);
        k = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(f)) { k.load(in, PW); }
        Files.delete(f);
        Files.delete(d);
        STORES.put(name, k);
        return k;
    }

    public static KeyManager keyManager(String name) throws Exception {
        KeyManagerFactory kf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kf.init(store(name), PW);
        return kf.getKeyManagers()[0];
    }

    // ---- handler helpers ----
    public String req(InputStream in) throws Exception {
        byte[] b = Util.lb(in, 8192);
        String s = b == null ? "<eof>" : new String(b, "UTF-8");
        got.add(s);
        return s;
    }

    public static void send(OutputStream o, String s) throws IOException { o.write(s.getBytes("UTF-8")); o.flush(); }

    /** read one request line, answer with a fixed reply */
    public static Fake reply(String reply) throws Exception {
        final Fake[] f = new Fake[1];
        return f[0] = tcp((s, in, o) -> { f[0].req(in); send(o, reply); });
    }

    public static Fake tlsReply(String cert, String reply) throws Exception {
        final Fake[] f = new Fake[1];
        return f[0] = tls(cert, (s, in, o) -> { f[0].req(in); send(o, reply); });
    }

    public String next() throws Exception {
        String s = got.poll(10, TimeUnit.SECONDS);
        if (s == null) throw new AssertionError("the server received nothing");
        return s;
    }

    public void close() throws Exception {
        ss.close();
        synchronized (open) { for (Socket s : open) try { s.close(); } catch (IOException e) { } }
        if (error != null) throw new AssertionError("server handler failed", error);
    }
}
