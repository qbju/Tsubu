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

    /** Gemtext Style line (Evdog 2026-12-31): {page without it, the line}, or null. The last line, "~" and no whitespace, outside preformatted text. */
    public static String[] sline(String t) {
        int e = t.length();
        if (t.endsWith("\n")) e--;
        if (e > 0 && t.charAt(e - 1) == '\r') e--;
        int s = t.lastIndexOf('\n', e - 1) + 1;
        String l = t.substring(s, e), b = t.substring(0, s);
        if (e <= s || l.charAt(0) != '~' || l.matches(".*\\s.*")) return null;
        boolean pre = false;
        for (String x : b.split("\n")) if (x.startsWith("```")) pre = !pre;
        return pre ? null : new String[]{b, l};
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

    // ---- Scroll formats (scrollprotocol.us.to spec, 2026-12) become gemtext for the renderers ----
    // \uE001 strong, \uE002 emphasis, \uE003 code: toggles the renderers turn into styles; \uE004<key> alt = picture from PKG.
    // A line starting with Z (zero-width space) is plain text to the gemtext renderers.
    /** pictures of the last Scrolldoc, by url#name */
    public static final java.util.HashMap<String, byte[]> PKG = new java.util.HashMap<>();
    static final String Z = "\u200B";

    /** languages for Scroll and Kepler requests: the device's language, then English */
    public static String langs() {
        String l = java.util.Locale.getDefault().toLanguageTag().split("-")[0];
        return l.equals("en") || l.equals("und") ? "en" : l + ",en";
    }

    /** a link line from position n: {url, label} (label "" when none) */
    public static String[] lk(String l, int n) {
        String r = l.substring(n).trim(), u = r.split("\\s", 2)[0];
        return new String[]{u, r.substring(u.length()).trim()};
    }

    static boolean ws(int c) { return c < 0 || c == 0x200B || Character.isWhitespace(c); }
    static boolean pun(int c) { return !ws(c) && !Character.isLetterOrDigit(c); }

    /** inline * _ ` toggles of one line; they close at the line end */
    public static String inl(String s) {
        StringBuilder o = new StringBuilder();
        boolean[] on = new boolean[3];
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            int k = "*_`".indexOf(c), p = i > 0 ? s.charAt(i - 1) : -1, q = i + 1 < n ? s.charAt(i + 1) : -1;
            if (c == '\\' && "*_`".indexOf(q) >= 0) { c = (char) q; i++; }
            else if (k >= 0 && (k == 2 || !on[2]) && !(pun(p) && pun(q)) && (on[k] ? !ws(p) && p != c : !ws(q) && q != c)) { on[k] = !on[k]; c = (char) (0xE001 + k); }
            o.append(c);
        }
        for (int k = 0; k < 3; k++) if (on[k]) o.append((char) (0xE001 + k));
        return o.toString();
    }

    /**
     * Scrolltext (index.scroll, or an old text/scroll page) to gemtext. pk: the archive's files, or null.
     * menu: text/scrollmenu instead: "::" columns, link fields after "|" as a quiet line, other lines plain.
     */
    public static String stext(String s, String u, java.util.Map<String, byte[]> pk, boolean menu) {
        StringBuilder o = new StringBuilder();
        boolean code = false;
        String[] cols = {};
        for (String l : s.split("\n")) {
            l = l.replace("\r", "");
            String t = l.replaceFirst("^[>\\s]+", ""), m = "", dt = "";
            int d = l.length() - t.length();
            if (menu) {
                if (l.startsWith("::")) { cols = l.substring(2).split("\\|"); continue; }
                if (l.startsWith("##")) cols = new String[0];
                if (l.startsWith("=")) {
                    // fields: title | column values | created | modified | languages
                    String[] f = lk(l, 2)[1].split("(?<!\\\\)\\|", -1);
                    for (int i = 1; i < f.length && i <= cols.length + 2; i++) {
                        String v = f[i].trim();
                        if (v.length() == 0) continue;
                        if (i > cols.length) dt = " \u00b7 " + v.replaceFirst(".*?(\\d{4}-\\d\\d-\\d\\d).*", "$1");
                        else m += " \u00b7 " + cols[i - 1].trim().replaceAll("\\s+\\S+$|\"", "") + ": " + v;
                    }
                    m += dt;
                    l = l.substring(0, 2) + " " + lk(l, 2)[0] + " " + f[0].replace("\\|", "|").trim();
                } else if (!l.startsWith("#")) {
                    if (o.length() == 0) continue;
                    if (l.trim().length() > 0) l = Z + l;
                }
            }
            if (code) { if (l.equals("```")) code = false; else if (l.startsWith("```")) l = Z + l; }
            else if (l.startsWith("```")) code = true;
            else if (l.matches("\\\\(\\*|#|>|=[>:]|```|---).*")) {
                // an escaped marker is literal; inline markup still works in the rest of the line
                String e = l.substring(1).replaceFirst("(?s)^(\\*+|#+:?|>+|=[>:][<>]?|```|---).*", "$1");
                l = Z + e + inl(l.substring(1 + e.length()));
            }
            else if (l.startsWith("#:")) l = Z + "\uE002" + l.substring(2).trim() + "\uE002";
            else if (l.startsWith("#")) l = l.replaceFirst("^(#{1,3})#*\\s*", "$1 ");
            else if (l.trim().equals("---")) l = Z + "\u2014\u2014\u2014";
            else if (l.startsWith(">")) { String q = l.substring(0, d).replaceAll("\\s", "").substring(1).replace('>', '\u203a'); l = "> " + q + (q.length() > 0 ? " " : "") + inl(t); }
            else if (l.matches("\\*{1,4} .*")) {
                d = l.indexOf(' ');
                t = l.substring(d + 1);
                boolean num = t.matches("(\\d+|[a-zA-Z])\\. .*");
                l = d == 1 && !num ? "* " + inl(t) : Z + "\u2003\u2003\u2003".substring(0, d - 1) + (num ? "" : "\u25e6 ") + inl(t);
            } else if (l.startsWith("=>") || l.startsWith("=:")) {
                boolean pic = l.matches("=>[<>].*");
                String[] k = lk(l, pic ? 3 : 2);
                String url = k[0], lab = k[1];
                if (lab.length() == 0) lab = url;
                byte[] b;
                if (pk == null || url.startsWith("#") || url.matches("[a-z][a-z0-9+.-]*:.*|\\.\\.?/.*")) l = l.substring(0, 2) + " " + res(u, url) + " " + lab;
                else if (url.matches("[^/\\\\]+") && (b = pk.get(url)) != null && isImg(url)) { PKG.put(u + "#" + url, b); l = "\uE004" + u + "#" + url + " " + lab; }
                else l = Z + "\u25a1 " + lab + " (" + url + ")";
            } else if (!menu) l = inl(l);
            o.append(l).append(m.length() > 0 ? "\n" + Z + "\uE002" + m.substring(3) + "\uE002\n" : "\n");
        }
        return o.toString();
    }

    /** a Scrolldoc: flat STORE-only ZIP with one root index.scroll. Its gemtext, or (bad[0]) the entry that breaks the rules */
    public static String sdoc(byte[] z, String u, boolean[] bad) throws Exception {
        java.util.HashMap<String, byte[]> pk = new java.util.HashMap<>();
        String n = "index.scroll";
        for (int i = 0; i + 30 <= z.length && le(z, i, 4) == 0x04034b50; ) {
            int sz = le(z, i + 18, 4), nl = le(z, i + 26, 2), e = i + 30 + nl + le(z, i + 28, 2);
            n = new String(z, i + 30, nl, "UTF-8");
            if (le(z, i + 8, 2) != 0 || (le(z, i + 6, 2) & 8) != 0 || n.matches(".*[/\\\\].*|(?!index\\.scroll$).*\\.scroll") || pk.containsKey(n) || e + sz > z.length) { bad[0] = true; return n; }
            pk.put(n, java.util.Arrays.copyOfRange(z, e, e + sz));
            i = e + sz;
        }
        byte[] x = pk.get("index.scroll");
        if (bad[0] = x == null) return "index.scroll";
        PKG.clear();
        return stext(new String(x, "UTF-8"), u, pk, false);
    }

    static int le(byte[] b, int i, int n) {
        int v = 0;
        while (n-- > 0) v = v << 8 | b[i + n] & 255;
        return v;
    }
}
