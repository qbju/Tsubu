package t.c;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import javax.net.ssl.*;
import static t.c.Util.*;

/**
 * The smolnet wire: Gemini (+Titan, TOFU, client certs, Gemstyle), Gopher(+), Spartan,
 * Nex, Finger, Guppy, Misfin, Text. Pure Java, no UI.
 * D is whatever a page becomes on screen; the host turns text into D and handles prompts.
 * fin[]: 0 final url, 1 title, 2 page background (Gemstyle), 3 line spacing, 4 meta when Gemstyle is still to fetch.
 */
public abstract class Net<D> implements X509TrustManager {
    /** Titan upload body; Gopher+ ASK answers. Set by the host before go(). */
    public byte[] tdata;
    public String gask;
    static final HashMap<String, SSLContext> CTX = new HashMap<>();
    public static final HashMap<String, String> SC = new HashMap<>();
    /** proves that an about: action link was made by tsubu itself, not by a remote page */
    public static final String TOKEN = Long.toHexString(new java.security.SecureRandom().nextLong());
    /** URLs carrying a sensitive (status 11) answer: never write their query to disk */
    public static final java.util.Set<String> SECRET = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    public static String clean(String u) {
        return u != null && SECRET.contains(u) && u.indexOf('?') >= 0 ? u.substring(0, u.indexOf('?')) : u;
    }

    // ---- what the host provides ----
    protected abstract D text(String s);
    protected abstract D gem(String s, String base, boolean spartan, String[] fin, HashMap<String, String> gs);
    protected abstract D body(byte[] b, String mime, String u, boolean spartan, String[] fin, HashMap<String, String> gs) throws Exception;
    protected abstract D mono(String s);
    protected abstract D gophermenu(String s);
    protected abstract D nexdir(String s, String base);
    /** about: pages, or null if unknown */
    protected abstract D about(String u, String[] fin) throws Exception;
    protected abstract void ask(String prompt, String u, boolean secret, boolean spartan);
    protected abstract void newId(String host, String u, String meta);
    protected abstract void gform(String blk, String u);
    /** Titan url without data: let the user write it */
    protected abstract void titan(String u);
    /** message to send, or null after opening a composer */
    protected abstract String misfinMsg(String u);
    protected abstract void external(String u);
    protected abstract String pin(String key);
    protected abstract void pin(String key, String fp);
    /** client key for alias "id:host" or "id:misfin", or null */
    protected abstract KeyManager key(String alias);
    protected abstract boolean gsOn();
    protected abstract int gsMode();
    protected abstract boolean night();
    /** true: fetch a page's Gemstyle before returning it (desktop); false: the host restyles later (fin[4]) */
    protected boolean styleNow() { return false; }

    /** a text body that is still coming: b = the whole lines so far (null = only asking); false = stop reading */
    protected boolean part(byte[] b, String mime, String u, boolean sp) { return true; }

    /** read to EOF; text/* goes live after 0.4 s of silence or every few hundred ms, so endless streams (chat) show as they come */
    byte[] rd(Socket so, InputStream in, String mime, String u, boolean sp) throws Exception {
        if (mime == null || !low(mime).startsWith("text/")) return readAll(in);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int rt = so.getSoTimeout(), n, shown = 0;
        long lp = System.currentTimeMillis(), idle = 0;
        boolean live = false;
        so.setSoTimeout(400);
        for (;;) {
            try { n = in.read(b); idle = 0; } catch (java.net.SocketTimeoutException e) { n = 0; idle += 400; if (!live && o.size() == 0 && idle >= rt) throw e; }
            if (n < 0) break;
            o.write(b, 0, n);
            if (o.size() > 8 << 20) {
                if (!live) throw new IOException("Larger than 8 MB");
                byte[] a = o.toByteArray();
                int k = a.length - (4 << 20);
                while (k < a.length && a[k - 1] != '\n') k++;
                o.reset();
                o.write(a, k, a.length - k);
                shown = 0;
            }
            long now = System.currentTimeMillis();
            if (o.size() > shown && (n == 0 || now - lp > 300 + o.size() / 1000)) {
                byte[] a = o.toByteArray();
                int e = a.length;
                while (e > 0 && a[e - 1] != '\n') e--;
                if (e > shown) { if (!part(java.util.Arrays.copyOf(a, e), mime, u, sp)) break; shown = e; live = true; }
                lp = now;
            } else if (live && n == 0 && !part(null, mime, u, sp)) break;
        }
        return o.toByteArray();
    }

    /** default ports; gemini, titan and scroll come first and the line protocols last (fetch uses the positions) */
    static final String P = " gemini:1965 titan:1965 scroll:5699 gopher:70 spartan:300 nex:1900 finger:79 text:1961 kepler:2009 keplers:10009 mercury:1958 dict:2628 nntp:119 news:119 nntps:563 snews:563 ";

    // ---- TOFU: accept here, pin checked after the handshake ----
    public void checkClientTrusted(X509Certificate[] c, String a) { }
    public void checkServerTrusted(X509Certificate[] c, String a) { }
    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }

    static Socket open(String host, int port, int ct, int rt) throws IOException {
        Socket r = new Socket();
        r.connect(new InetSocketAddress(IDN.toASCII(host), port), ct);
        r.setSoTimeout(rt);
        return r;
    }

    public SSLSocket ssl(Socket raw, String host, int port) throws Exception { return ssl(raw, host, port, "id:" + host); }

    public SSLSocket ssl(Socket raw, String host, int port, String al) throws Exception {
        KeyManager km = key(al);
        String ck = km != null ? al : "";
        final String k = host + ":" + port, old = pin(k);
        final String[] seen = {null};
        SSLContext ctx;
        if (km != null && old != null) {
            // the client certificate goes out during the handshake, so the pin must be checked inside it
            ctx = SSLContext.getInstance("TLS");
            ctx.init(new KeyManager[]{km}, new TrustManager[]{new X509TrustManager() {
                public void checkClientTrusted(X509Certificate[] c, String a) { }
                public void checkServerTrusted(X509Certificate[] c, String a) throws java.security.cert.CertificateException {
                    String f = print(c[0]);
                    if (!old.equals(f)) { seen[0] = f; throw new java.security.cert.CertificateException("pin mismatch"); }
                }
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }}, null);
        } else synchronized (CTX) {
            ctx = CTX.get(ck);
            if (ctx == null) {
                ctx = SSLContext.getInstance("TLS");
                ctx.init(km != null ? new KeyManager[]{km} : null, new TrustManager[]{this}, null);
                CTX.put(ck, ctx);
            }
        }
        SSLSocket so = (SSLSocket) ctx.getSocketFactory().createSocket(raw, IDN.toASCII(host), port, true);
        try { so.startHandshake(); } catch (IOException e) {
            so.close();
            if (seen[0] != null) throw new Exception("PIN\n" + k + "\n" + old + "\n" + seen[0]);
            throw e;
        }
        String fp = print((X509Certificate) so.getSession().getPeerCertificates()[0]);
        if (old == null) pin(k, fp);
        else if (!old.equals(fp)) { so.close(); throw new Exception("PIN\n" + k + "\n" + old + "\n" + fp); }
        return so;
    }

    static String print(X509Certificate cert) throws java.security.cert.CertificateException {
        try {
            byte[] dg = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            StringBuilder fp = new StringBuilder();
            for (byte x : dg) fp.append(Integer.toHexString((x & 0xff) | 0x100).substring(1));
            return fp.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new java.security.cert.CertificateException(e); }
    }

    /** a resource's bytes with no UI (inline images), null if not 2x */
    public byte[] raw(String u) throws Exception {
        URI x = new URI(u);
        boolean g = u.startsWith("gemini:"), go = u.startsWith("gopher:");
        String host = host(u);
        int port = port(u, g ? 1965 : go ? 70 : u.startsWith("nex:") ? 1900 : 300);
        if (!g && !go && !u.startsWith("nex:") && !u.startsWith("spartan:")) return null;
        Socket r = open(host, port, 15000, 30000);
        Socket so = r;
        try {
            if (go) { String p = dec(x.getRawPath()); if (p.indexOf('\r') >= 0 || p.indexOf('\n') >= 0) return null; put(so.getOutputStream(), (p.length() > 2 ? p.substring(2) : "")); return readAll(so.getInputStream()); }
            if (u.startsWith("nex:")) { String p = x.getRawPath(); put(so.getOutputStream(), (p.startsWith("/") ? p.substring(1) : p)); return readAll(so.getInputStream()); }
            if (g) { so = ssl(r, host, port); put(so.getOutputStream(), u); }
            else { String p = x.getRawPath(); so.getOutputStream().write((IDN.toASCII(host) + " " + (p == null || p.length() == 0 ? "/" : p) + " 0\r\n").getBytes("UTF-8")); }
            InputStream in = so.getInputStream();
            if (!line(in).startsWith("2")) return null;
            return readAll(in);
        } finally { so.close(); r.close(); }
    }

    // ---- Misfin (prototype B) ----
    D misfin(String u) throws Exception {
        String m = misfinMsg(u);
        if (m == null) return null;
        if (u.indexOf('@') < 0) return text("Misfin: address must be user@host");
        String to = u.substring(9), host = to.substring(to.indexOf('@') + 1);
        int port = 1958, c = host.lastIndexOf(':');
        if (c > host.lastIndexOf(']')) { port = Integer.parseInt(host.substring(c + 1)); host = host.substring(0, c); }
        SSLSocket so = ssl(open(host, port, 15000, 30000), host, port, "id:misfin");
        so.getOutputStream().write(("misfin://" + to + " " + m + "\r\n").getBytes("UTF-8"));
        String r = line(so.getInputStream());
        so.close();
        return gem("# Misfin\n\nTo: " + to + "\n\n> " + r + "\n\n" + (r.startsWith("2") ? "Delivered." : "Not delivered.") + "\n", "about:misfin", false, null, null);
    }

    // ---- Guppy (UDP, v0.4.x) ----
    D guppy(String u, int redirs, String[] fin) throws Exception {
        DatagramSocket ds = new DatagramSocket();
        try {
            ds.connect(new InetSocketAddress(IDN.toASCII(host(u)), port(u, 6775)));
            ds.setSoTimeout(2000);
            byte[] rq = (u + "\r\n").getBytes("UTF-8");
            java.util.TreeMap<Long, byte[]> ch = new java.util.TreeMap<>();
            long first = -1, eof = -1;
            String mime = null;
            byte[] buf = new byte[65536];
            long end = System.currentTimeMillis() + 30000;
            int tries = 0;
            while (System.currentTimeMillis() < end) {
                if (ch.isEmpty() && first < 0 && tries < 6) { ds.send(new DatagramPacket(rq, rq.length)); tries++; }
                DatagramPacket pk = new DatagramPacket(buf, buf.length);
                try { ds.receive(pk); } catch (SocketTimeoutException e) { continue; }
                byte[] d = java.util.Arrays.copyOf(pk.getData(), pk.getLength());
                int i = 0;
                while (i + 1 < d.length && !(d[i] == '\r' && d[i + 1] == '\n')) i++;
                if (i + 1 >= d.length) continue;
                String h = new String(d, 0, i, "UTF-8");
                byte[] body = java.util.Arrays.copyOfRange(d, i + 2, d.length);
                int sp = h.indexOf(' ');
                String n = sp < 0 ? h : h.substring(0, sp);
                if (sp > 0 && n.equals("1")) { ask(h.substring(2), u, false, true); return null; }
                if (sp > 0 && n.equals("3")) return redirect(u, h.substring(2), redirs, fin);
                if (n.equals("4")) return text("Guppy error: " + h.substring(Math.min(2, h.length())));
                long q = Long.parseLong(n);
                byte[] ack = (n + "\r\n").getBytes("UTF-8");
                ds.send(new DatagramPacket(ack, ack.length));
                if (sp > 0) { first = q; mime = h.substring(sp + 1); }
                if (body.length == 0) eof = q; else ch.put(q, body);
                if (first >= 0 && eof >= 0 && ch.size() >= eof - first) break;
            }
            if (first < 0 || eof < 0) return text("Guppy: timed out");
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            for (long q = first; q < eof; q++) { byte[] b = ch.get(q); if (b == null) return text("Guppy: incomplete page (packets lost), reload to retry"); o.write(b, 0, b.length); }
            return bd(o.toByteArray(), mime, u, false, fin, null);
        } finally { ds.close(); }
    }

    /** a redirect shown as a link instead of followed */
    D nf(String why, String nu, String from) { return gem("# Redirect not followed\n\n" + why + "\n\n=> " + nu + "\n", from, false, null, null); }

    /** follow a server's redirect, but only to another smolnet address */
    D redirect(String from, String meta, int redirs, String[] fin) throws Exception {
        if (redirs >= 3) return text("Too many redirects");
        String base = from.startsWith("titan:") ? "gemini:" + from.substring(6).replaceFirst(";.*", "") : from;
        String nu = res(base, meta);
        if (!nu.matches("(?i)(gemini|gopher|spartan|nex|finger|guppy|scroll|text|keplers?|mercury)://.*")) {
            boolean web = nu.matches("(?i)(https?://|mailto:).*");
            return gem("# Redirect not followed\n\n" + (web ? "=> " + nu + "\n" : nu + "\n"), from, false, null, null);
        }
        // keplers -> plain kepler would leave TLS (Kepler spec 4.7)
        if (from.startsWith("keplers:") && nu.startsWith("kepler:")) return nf("It leaves TLS.", nu, from);
        if (SECRET.contains(from)) SECRET.add(nu);
        fin[0] = nu;
        return fetch(nu, redirs + 1, fin);
    }

    /** load u; returns null when the host took over (a prompt, a dialog, another app) */
    public D fetch(String u, int redirs, String[] fin) throws Exception {
        if (u.indexOf('\r') >= 0 || u.indexOf('\n') >= 0) return text("Blocked: line break in address");
        if (u.startsWith("about:")) return about(u, fin);
        int s = u.indexOf("://");
        if (s < 0) {
            if (u.matches("(?i)(mailto|tel|xmpp|magnet):.*")) { external(u); return null; }
            throw new Exception("bad url");
        }
        String sch = u.substring(0, s);
        String rest = u.substring(s + 3);
        int pe = rest.length();
        for (int i = 0; i < rest.length(); i++) { char c = rest.charAt(i); if (c == '/' || c == '?' || c == '#') { pe = i; break; } }
        String hp = rest.substring(0, pe), path = rest.substring(pe);
        hp = hp.substring(hp.lastIndexOf('@') + 1);
        int h = path.indexOf('#');
        if (h >= 0) path = path.substring(0, h);
        String host = hp;
        // a Titan upload or a Spartan file: taken now, even if connecting fails, so another link can never send it
        byte[] up = tdata;
        tdata = null;
        if (sch.equals("titan") && up == null) { titan(u); return null; }
        if (sch.equals("misfin")) return misfin(u);
        if (sch.equals("guppy")) return guppy(u, redirs, fin);
        int pk = P.indexOf(" " + sch + ":"), port = pk < 0 ? -1 : Integer.parseInt(P.substring(pk + sch.length() + 2, P.indexOf(' ', pk + 1)));
        if (port < 0) { external(u); return null; }
        int c = hp.lastIndexOf(':');
        if (c > hp.lastIndexOf(']')) { port = Integer.parseInt(hp.substring(c + 1)); host = hp.substring(0, c); }
        if (host.startsWith("[")) host = host.substring(1, host.length() - 1);
        Socket so = open(host, port, 15000, 30000);
        try {
            if (pk < 30 || pk > 80 && pk < 120) return gemini(so, host, port, u, redirs, fin, up);
            if (pk > 100) { // dict, nntp, news, nntps, snews: their place in P
                if (pk > 148) so = ssl(so, host, port);
                int qi = path.indexOf('?');
                String pp = qi < 0 ? path : path.substring(0, qi), q = qi < 0 ? null : path.substring(qi + 1);
                String base = sch + "://" + hp + "/";
                InputStream bi = new java.io.BufferedInputStream(so.getInputStream());
                String g = sch.equals("dict") ? Old.dict(bi, so.getOutputStream(), base, pp, q, fin) : V.NEWS ? Old.news(bi, so.getOutputStream(), base, pp, q, fin) : "Usenet is in tsubu+ (and the desktop app).";
                if (g == null) { so.close(); ask(sch.equals("dict") ? "Word to look up" : "Find a group", u.replaceFirst("\\?.*", ""), false, false); return null; }
                return gem(g, u, false, fin, null);
            }
            if (sch.equals("text")) return textProtocol(so, host, port, u, "text://" + hp + (path.startsWith("/") ? path : "/" + path), redirs, fin);
            OutputStream o = so.getOutputStream();
            InputStream in = so.getInputStream();
            if (sch.equals("gopher")) {
                String p = dec(path);
                if (p.indexOf('\r') >= 0 || p.indexOf('\n') >= 0) return text("Blocked: line break in address");
                char t = p.length() > 1 ? p.charAt(1) : '1';
                String[] q = (p.length() > 2 ? p.substring(2) : "").split("\t", -1);
                String sel = q[0], srch = q.length > 1 ? q[1] : "", plus = q.length > 2 ? q[2] : "";
                if (t == '7' && srch.length() == 0) { so.close(); ask("Search", u, false, false); return null; }
                if (plus.equals("?")) {
                    if (gask == null) {
                        o.write((sel + "\t!\r\n").getBytes("UTF-8"));
                        String a = new String(readAll(in), "UTF-8");
                        int k = a.indexOf("+ASK:");
                        if (k >= 0) { gform(a.substring(k + 5), u); return null; }
                        so.close();
                        so = open(host, port, 15000, 30000);
                        o = so.getOutputStream();
                        in = so.getInputStream();
                        plus = "+";
                    } else { o.write((sel + "\t+\t1\r\n+-1\r\n" + gask + ".\r\n").getBytes("UTF-8")); gask = null; plus = "+"; sel = null; }
                }
                if (sel != null) put(o, sel + (srch.length() > 0 ? "\t" + srch : "") + (plus.length() > 0 ? "\t" + plus : ""));
                byte[] b = rd(so, in, t == '0' && plus.length() == 0 ? "text/plain" : null, u, false);
                if (plus.length() > 0) {
                    int e = 0;
                    while (e + 1 < b.length && !(b[e] == '\r' && b[e + 1] == '\n')) e++;
                    String gh = new String(b, 0, Math.min(e, b.length), "UTF-8");
                    if (gh.startsWith("--")) return text("Gopher+ error:\n" + new String(b, Math.min(e + 2, b.length), Math.max(0, b.length - e - 2), "UTF-8"));
                    if (gh.startsWith("+")) b = java.util.Arrays.copyOfRange(b, Math.min(e + 2, b.length), b.length);
                    if (plus.equals("!") || plus.startsWith("$")) return mono(new String(b, "UTF-8"));
                }
                if (t == '1' || t == '7') return gophermenu(new String(b, "UTF-8"));
                if (t == '0' && b.length >= 3 && b[b.length - 3] == '.' && b[b.length - 2] == '\r' && (b.length == 3 || b[b.length - 4] == '\n')) b = java.util.Arrays.copyOf(b, b.length - 3);
                return body(b, t == '0' ? "text/plain" : t == 'g' ? "image/gif" : t == 'I' || t == 'p' ? "image/png" : t == 'h' ? "text/html" : "application/octet-stream", u, false, fin, null);
            }
            if (sch.equals("spartan")) {
                int q = path.indexOf('?');
                byte[] data = up != null ? up : q < 0 ? new byte[0] : dec(path.substring(q + 1)).getBytes("UTF-8");
                String p = q < 0 ? path : path.substring(0, q);
                if (p.length() == 0) p = "/";
                p = enc(dec(p)).replace("%2F", "/");
                if (q < 0 && up == null && INP.containsKey(u)) { so.close(); ask(INP.get(u), u, false, true); return null; }
                put(o, (host.indexOf(':') >= 0 ? "[" + host + "]" : IDN.toASCII(host)) + " " + p + " " + data.length);
                o.write(data);
                String hd = line(in);
                char st = hd.length() > 0 ? hd.charAt(0) : '?';
                String meta = hd.length() > 2 ? hd.substring(2) : "";
                // redirects stay on the same host: only an absolute path is allowed
                if (st == '3') { so.close(); return meta.startsWith("/") && !meta.startsWith("//") ? redirect(u, meta, redirs, fin) : nf("Other host", res(u, meta), u); }
                if (st != '2') return text("Spartan " + hd);
                byte[] sb = rd(so, in, meta, u, true);
                if (sb.length == 0 && q < 0 && up == null) { ask("Empty page. Send input?", u, false, true); return null; }
                return bd(sb, meta, u, true, fin, null);
            }
            if (sch.equals("nex")) {
                String p = path.startsWith("/") ? path.substring(1) : path;
                put(o, dec(p));
                // a directory is plain text whose "=> " lines are links; any other document is typed by its extension
                boolean dir = p.length() == 0 || p.endsWith("/");
                String x = p.substring(p.lastIndexOf('/') + 1), m = x.indexOf('.') < 0 ? "text/plain" : x.matches(".*\\.(gmi|gemini)") ? "text/gemini" : URLConnection.guessContentTypeFromName(x);
                if (m == null) m = "application/octet-stream";
                byte[] nb = rd(so, in, dir ? null : m, u, false);
                return dir ? nexdir(new String(nb, "UTF-8"), u) : bd(nb, m, u, false, fin, null);
            }
            // finger
            String user = dec(path.startsWith("/") ? path.substring(1) : path);
            if (user.indexOf('\r') >= 0 || user.indexOf('\n') >= 0) return text("Blocked: line break in address");
            put(o, user);
            return mono(new String(rd(so, in, "text/plain", u, false), "UTF-8"));
        } finally {
            try { so.close(); } catch (Exception e) { }
        }
    }

    /** fetch a .gmi.style file (cached; "" = none). net[0]: may go to the network; net[1] set when it wanted to. */
    public String stl(String u, boolean[] net, String page) {
        if (!u.startsWith("gemini://") || u.indexOf('?') >= 0) return "";
        String c = SC.get(u);
        if (c != null) return c;
        if (!net[0]) { net[1] = true; return ""; }
        c = "";
        try {
            String host = host(u);
            int port = port(u, 1965);
            SSLSocket so = ssl(open(host, port, 10000, 15000), host, port, host.equalsIgnoreCase(host(page)) ? "id:" + host : "");
            put(so.getOutputStream(), u);
            InputStream in = so.getInputStream();
            if (line(in).startsWith("2")) {
                byte[] b = readAll(in);
                if (b.length <= 8192) c = new String(b, "UTF-8");
            }
            so.close();
        } catch (Exception e) { }
        SC.put(u, c);
        return c;
    }

    static boolean gmi(String m) { return m != null && (m.length() == 0 || low(m).startsWith("text/gemini")); }

    /** body() with a gemtext Style line taken off the page; it styles the page unless Gemstyle is off */
    D bd(byte[] b, String mime, String u, boolean sp, String[] fin, HashMap<String, String> gs) throws Exception {
        String[] s;
        if (gmi(mime) && (s = sline(new String(b, "UTF-8"))) != null) {
            b = s[0].getBytes("UTF-8");
            gs = gsOn() ? pst(s[1].replace(";", "\n~")) : null;
        }
        if (gs != null && fin != null) { fin[2] = gs.get(night() ? "dark-back-color" : "light-back-color"); fin[3] = gs.get("line-spacing"); }
        return body(b, mime, u, sp, fin, gs);
    }

    /** the Gemstyle that applies to page u, or null */
    public HashMap<String, String> gemstyle(String u, String meta, boolean[] net, byte[] body) {
        if (!gsOn()) return null;
        String m = meta.toLowerCase(), s = null, dc;
        int i = m.indexOf("style=");
        if (i >= 0) {
            String v = meta.substring(i + 6).split(";")[0].trim();
            if (v.equalsIgnoreCase("none")) return null;
            s = stl(res(u, v), net, u);
        } else if ((dc = decl(body)) != null) {
            s = stl(res(u, dc), net, u);
        } else if (gsMode() == 0) {
            return null;
        } else {
            int q = u.indexOf('?');
            String b = q < 0 ? u : u.substring(0, q);
            if (b.endsWith(".gmi")) s = stl(b + ".style", net, u);
            if (s == null || s.length() == 0) {
                String d = b.substring(0, b.lastIndexOf('/'));
                int h = d.indexOf("://");
                int k = d.lastIndexOf('/');
                String name = k <= h + 2 ? "root" : d.substring(k + 1);
                s = stl(res(b, name + ".gmi.style"), net, u);
            }
        }
        if (s == null || s.length() == 0) return null;
        return pst(s);
    }

    /** the warning page for a changed certificate; any other handshake error is rethrown */
    D changed(Exception e, String u) throws Exception {
        String[] p = String.valueOf(e.getMessage()).split("\n");
        if (p.length < 4 || !p[0].equals("PIN")) throw e;
        return gem("# Certificate changed\n\n" + p[1] + " now presents a different certificate than the one first seen.\n\nOld: " + p[2] + "\nNew: " + p[3] + "\n\n=> about:forget?" + TOKEN + "&" + p[1] + " Forget the old one (then reload)\n", u, false, null, null);
    }

    // ---- Text Protocol (textprotocol.org): plain TCP on 1961; port 1965 means TLS ----
    D textProtocol(Socket so, String host, int port, String u, String req, int redirs, String[] fin) throws Exception {
        boolean tls = port == 1965;
        if (tls) try { so = ssl(so, host, port); } catch (Exception e) { return changed(e, u); }
        try {
            put(so.getOutputStream(), java.text.Normalizer.normalize(req, java.text.Normalizer.Form.NFC).replace(" ", "%20"));
            InputStream in = so.getInputStream();
            String hd = line(in);
            String meta = hd.length() > 3 ? hd.substring(3).trim() : "";
            if (hd.startsWith("30")) {
                String nu = res(u, meta);
                // never drop from TLS to plain TCP on our own: show the link instead
                if (tls && nu.startsWith("text:") && port(nu, 1961) != 1965) return nf("It leaves TLS.", nu, u);
                return redirect(u, meta, redirs, fin);
            }
            if (!hd.startsWith("20")) return text("Text " + hd);
            byte[] b = rd(so, in, low(meta).startsWith("text/gemini") ? meta : null, u, false);
            // only "=>" lines mean anything, the same as a nex directory
            if (meta.length() == 0 || low(meta).startsWith("text/plain")) return nexdir(new String(b, "UTF-8"), u);
            return bd(b, meta, u, false, fin, null);
        } finally { so.close(); }
    }

    /** Scroll language and view lists of the current request */
    String lv;


    D gemini(Socket raw, String host, int port, String u, int redirs, String[] fin, byte[] up) throws Exception {
        // Kepler: Gemini plus "last_cached language" in the request and "length updated expires mime" on 2x; kepler:// is plain TCP
        boolean sc = u.startsWith("scroll:"), kp = u.startsWith("kepler");
        Socket so;
        // Mercury (solderpunk's sketch): Gemini without TLS; status may be one digit ("2 text/gemini")
        boolean mc = u.startsWith("mercury:");
        if (mc || u.startsWith("kepler:")) so = raw;
        else try { so = ssl(raw, host, port); } catch (Exception e) { return changed(e, u); }
        OutputStream o = so.getOutputStream();
        // never send a #fragment or user@; Gemini requests are at most 1024 bytes
        String r = u.replaceFirst("#.*", "").replaceFirst("^([a-z]+://)[^/?#@]*@", "$1");
        if (!sc && r.getBytes("UTF-8").length > 1024) return text("Address longer than 1024 bytes");
        if (sc) {
            // ;lang= ;view= are hints for the client: strip them, put them first in the lists (kept across a redirect)
            int q = r.indexOf('?');
            String a = q < 0 ? r : r.substring(0, q), lg = a.replaceFirst(".*?;lang=([^;/]*).*|.*", "$1"), vw = a.replaceFirst(".*?;view=([^;/]*).*|.*", "$1");
            if (redirs == 0 || lv == null) lv = langs() + "\t";
            if (vw.length() > 0) lv = lv.replaceFirst("\t", "\t" + dec(vw) + (lv.endsWith("\t") ? "" : ","));
            if (lg.length() > 0) lv = dec(lg) + "," + lv;
            put(o, a.replaceAll(";[^/]*", "") + (q < 0 ? "" : r.substring(q)) + " " + lv);
        } else put(o, kp ? r + " 0 " + langs() : r);
        if (up != null) o.write(up);
        o.flush();
        InputStream in = so.getInputStream();
        String hd = line(in);
        char st = hd.length() > 0 ? hd.charAt(0) : '?';
        String meta = mc ? hd.replaceFirst("^\\S*\\s*", "").trim() : hd.length() > 3 ? hd.substring(3).trim() : "";
        if (mc && meta.length() == 0) meta = "text/gemini";
        if (st == '6' && key("id:" + host) == null) { so.close(); newId(host, u, meta); return null; }
        if (st == '1') { so.close(); ask(meta, u, hd.startsWith("11"), true); return null; }
        if (st == '3') {
            so.close();
            if (sc) {
                // Scroll: one hop, same host, never the same address, query dropped; another scheme only if the user taps it
                String to = res(u, meta), nu = to.replaceFirst("\\?.*", ""), cur = u.replaceAll(";[^/?#]*|#.*", ""), why = redirs > 0 ? "2nd hop" : !host(nu).equalsIgnoreCase(host) ? "Other host" : to.replaceAll(";[^/?#]*|#.*", "").equals(cur) || nu.replaceAll(";[^/?#]*|#.*", "").equals(cur) ? "Loop" : null;
                if (why == null && !nu.startsWith("scroll:")) why = "Other protocol";
                if (why != null) return nf(why, nu, u);
                meta = nu;
            }
            return redirect(u, meta, redirs, fin);
        }
        if (st != '2') return text("Gemini " + hd);
        if (sc) {
            line(in); line(in); line(in);
            // servers also send the LanguageViews line ("en(text/scrollmenu)") on plain requests: skip it
            in = new BufferedInputStream(in);
            in.mark(1 << 23);
            String f = line(in).trim();
            String m = low(meta);
            boolean blank = f.length() == 0 && (m.startsWith("text/scroll") || m.indexOf("scrolldoc") >= 0);
            if (!(blank || f.matches("[a-z]{2,3}(-[A-Za-z0-9]+)*\\((\\.|[a-z]+/)[^()]*\\)(\\s*,.*)?"))) in.reset();
            if (m.startsWith("text/scroll") || m.indexOf("scrolldoc") >= 0) {
                byte[] b = readAll(in);
                String t = new String(b, "UTF-8");
                boolean[] bad = {false};
                t = m.startsWith("text/scroll") ? stext(t, u, null, m.startsWith("text/scrollm")) : sdoc(b, u, bad);
                return bad[0] ? text("Broken Scrolldoc: " + t) : gem(t, u, true, fin, null);
            }
        }
        if (kp) { String m = ""; for (String w : meta.split(" ")) if (w.indexOf('/') > 0) m = w; meta = m; }
        byte[] b = rd(so, in, meta.length() == 0 ? "text/gemini" : meta, u, sc);
        so.close();
        boolean[] net = {styleNow(), false};
        HashMap<String, String> gs = gmi(meta) && sline(new String(b, "UTF-8")) == null ? gemstyle(u, meta, net, b) : null;
        if (net[1]) fin[4] = meta;
        return bd(b, meta, u, sc, fin, gs);
    }
}
