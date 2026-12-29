package t.c;

import java.io.*;
import java.net.*;

/** Pure-Java helpers shared by the Android app and the desktop app. */
public final class Util {
    private Util() { }

    /** host (no brackets) of a URL; works for non-ASCII and "_" names, where URI.getHost() is null */
    public static String host(String u) {
        String a = u.substring(u.indexOf("://") + 3).split("[/?#]", 2)[0];
        int c = a.lastIndexOf(':');
        if (c > a.lastIndexOf(']')) a = a.substring(0, c);
        return a.startsWith("[") ? a.substring(1, a.length() - 1) : a;
    }

    public static int port(String u, int d) {
        String a = u.substring(u.indexOf("://") + 3).split("[/?#]", 2)[0];
        int c = a.lastIndexOf(':');
        return c > a.lastIndexOf(']') && c + 1 < a.length() ? Integer.parseInt(a.substring(c + 1)) : d;
    }

    /** lower case that keeps every index in place (String.toLowerCase can change the length) */
    public static String low(String s) {
        char[] c = s.toCharArray();
        for (int i = 0; i < c.length; i++) c[i] = Character.toLowerCase(c[i]);
        return new String(c);
    }

    public static boolean isImg(String u) {
        int q = u.indexOf('?');
        String x = (q < 0 ? u : u.substring(0, q)).toLowerCase();
        return x.endsWith(".png") || x.endsWith(".jpg") || x.endsWith(".jpeg") || x.endsWith(".gif") || x.endsWith(".webp");
    }

    public static boolean gimg(String u) {
        if (!u.startsWith("gopher://")) return false;
        int s = u.indexOf('/', 9);
        return s > 0 && s + 1 < u.length() && "gIp".indexOf(u.charAt(s + 1)) >= 0;
    }

    // ---- helpers ----
    public static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Exception e) { return s; }
    }

    public static String dec(String s) {
        try { return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8"); } catch (Exception e) { return s; }
    }

    /** The page shown when a host has not answered within 5 seconds. */
    public static String timedOut(String u) {
        String h = u.replaceFirst("^[a-z]+://", "").replaceFirst("[/?#].*", "");
        return "# Timed out\n\n" + h + " didn't answer within 5 seconds.\n\n=> " + u + " Try again\n";
    }

    public static String res(String base, String l) {
        int s = base.indexOf("://");
        if (s > 0 && base.indexOf('/', s + 3) < 0) { int q = base.indexOf('?'); base = q < 0 ? base + "/" : base.substring(0, q) + "/" + base.substring(q); }
        if (l.startsWith("?")) return base.replaceFirst("[?#].*", "") + l.replace(" ", "%20");
        try { return new URI(base.replace(" ", "%20")).resolve(l.replace(" ", "%20")).toString(); } catch (Exception e) { return l; }
    }

    public static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) {
            if (o.size() + n > 8 << 20) throw new IOException("Larger than 8 MB");
            o.write(b, 0, n);
        }
        return o.toByteArray();
    }

    public static String line(InputStream in) throws Exception {
        byte[] b = lb(in, 2048);
        return b == null ? "" : new String(b, "UTF-8");
    }

    // ---- the one line layer every line protocol uses (gemini/spartan headers, IRC, DICT, NNTP) ----
    /** one line as bytes without CR LF (at most max bytes); null at end of stream */
    public static byte[] lb(InputStream in, int max) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n') if (c != '\r' && o.size() < max) o.write(c);
        return c < 0 && o.size() == 0 ? null : o.toByteArray();
    }

    /** send one line; a line break inside it would be a second command, so it is refused */
    public static void put(OutputStream o, String s) throws Exception {
        if (s.indexOf('\r') >= 0 || s.indexOf('\n') >= 0) throw new Exception("line break in request");
        o.write((s + "\r\n").getBytes("UTF-8"));
        o.flush();
    }

    /** base64 (also PEM bodies and MIME): anything outside the alphabet is skipped */
    public static byte[] b64(String s) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int acc = 0, n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v = c >= 'A' && c <= 'Z' ? c - 'A' : c >= 'a' && c <= 'z' ? c - 'a' + 26 : c >= '0' && c <= '9' ? c - '0' + 52 : c == '+' ? 62 : c == '/' ? 63 : -1;
            if (v < 0) continue;
            acc = acc << 6 | v;
            if ((n += 6) >= 8) { n -= 8; o.write(acc >> n & 255); }
        }
        return o.toByteArray();
    }

    /** the DER pieces client certificates are built from (Android and desktop) */
    public static byte[] der(int tag, byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int n = 0;
        for (byte[] p : parts) n += p.length;
        o.write(tag);
        if (n < 128) o.write(n);
        else if (n < 256) { o.write(0x81); o.write(n); }
        else if (n < 65536) { o.write(0x82); o.write(n >> 8); o.write(n); }
        else { o.write(0x83); o.write(n >> 16); o.write(n >> 8); o.write(n); }
        for (byte[] p : parts) o.write(p, 0, p.length);
        return o.toByteArray();
    }

    public static byte[] hx(String h) { byte[] b = new byte[h.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16); return b; }

    /** the body of one PEM block, or null */
    public static byte[] pem(String pem, String type) {
        int a = pem.indexOf("-----BEGIN " + type + "-----");
        if (a < 0) return null;
        a = pem.indexOf('\n', a);
        int b = pem.indexOf("-----END", a);
        return a < 0 || b < 0 ? null : b64(pem.substring(a, b));
    }

    /** one gopher menu line for every window: null to skip, else {text, url, glyph, info url}; url null for an info line */
    public static String[] gopher(String l) {
        if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
        if (l.equals(".") || l.length() == 0) return null;
        char t = l.charAt(0);
        String[] f = l.substring(1).split("\t", -1);
        if (t == 'i' || t == '3' || f.length < 4) return new String[]{(t == '3' ? "\u26a0\uFE0E " : "  ") + f[0], null, null, null};
        String sel = f[1], hst = f[2], prt = f[3].trim(), gp = f.length > 4 ? f[4].trim() : "";
        String base = "gopher://" + hst + (prt.equals("70") ? "" : ":" + prt) + "/" + t + enc(sel).replace("%2F", "/");
        String url = sel.startsWith("URL:") ? sel.substring(4) : t == '8' || t == 'T' ? "telnet://" + hst + ":" + prt
            : base + (gp.equals("+") ? "%09%09+" : gp.equals("?") ? "%09%09%3F" : "");
        String g = sel.startsWith("URL:") || t == 'h' ? "\u2197\uFE0E" : t == '1' ? "\u25b8" : t == '0' ? "\u2261" : t == '7' ? "\u2315" : "gIp".indexOf(t) >= 0 ? "\u25a3" : t == '8' || t == 'T' ? "\u2328\uFE0E" : t == '+' ? "+" : "\u2b07\uFE0E";
        return new String[]{f[0] + (gp.equals("?") ? " \u270e\uFE0E" : ""), url, g, gp.length() > 0 ? base + "%09%09!" : null};
    }

    // declared stylesheet: a link line "=> something.gmi.style ..." in the page
    public static String decl(byte[] b) {
        if (b == null) return null;
        String t;
        try { t = new String(b, "UTF-8"); } catch (Exception e) { return null; }
        int k = t.indexOf(".gmi.style");
        while (k >= 0) {
            int ls = t.lastIndexOf('\n', k) + 1;
            String l = t.substring(ls, t.indexOf('\n', k) < 0 ? t.length() : t.indexOf('\n', k)).trim();
            if (l.startsWith("=>")) { String r = l.substring(2).trim().split("\\s+")[0]; if (r.endsWith(".gmi.style")) return r; }
            k = t.indexOf(".gmi.style", k + 1);
        }
        return null;
    }

    public static java.util.HashMap<String, String> pst(String s) {
        java.util.HashMap<String, String> g = new java.util.HashMap<>();
        for (String l : s.split("\n")) {
            if (!l.startsWith("~")) continue;
            l = l.substring(1).replaceAll("\\s", "");
            String t = "";
            for (String x : new String[]{"###", "##", "#", "=>", ">", "*"}) if (l.startsWith(x)) { t = x; break; }
            l = l.substring(t.length());
            int c = l.indexOf(':');
            if (c > 0) g.put(t + l.substring(0, c).toLowerCase(), l.substring(c + 1).toLowerCase());
        }
        return g;
    }

    public static int col(String v) {
        if (v == null || !v.startsWith("#")) return 0;
        String h = v.substring(1);
        if (h.length() == 3 || h.length() == 4) { StringBuilder b = new StringBuilder(); for (char c : h.toCharArray()) b.append(c).append(c); h = b.toString(); }
        try {
            long n = Long.parseLong(h, 16);
            if (h.length() == 8) return (int) ((n & 0xff) << 24 | n >> 8);
            if (h.length() == 6) return (int) (0xff000000L | n);
        } catch (Exception e) { }
        return 0;
    }

    public static String g(java.util.HashMap<String, String> m, String t, String k) {
        String v = m.get(t + k);
        return v != null ? v : m.get(k);
    }

    // shrink monospace so the widest line (up to 90 cols) fits without wrapping
    public static final int[] B16 = {0x000000, 0xcd3131, 0x0dbc79, 0xe5e510, 0x2472c8, 0xbc3fbc, 0x11a8cd, 0xe5e5e5,
        0x666666, 0xf14c4c, 0x23d18b, 0xf5f543, 0x3b8eea, 0xd670d6, 0x29b8db, 0xffffff};

    public static int x256(int n) {
        if (n < 16) return B16[n];
        if (n >= 232) { int g = 8 + (n - 232) * 10; return g * 0x10101; }
        n -= 16;
        int r = n / 36, g = n / 6 % 6, b = n % 6;
        return ((r > 0 ? 55 + r * 40 : 0) << 16) | ((g > 0 ? 55 + g * 40 : 0) << 8) | (b > 0 ? 55 + b * 40 : 0);
    }

    public static final java.util.HashMap<String, String> INP = new java.util.HashMap<>();
}
