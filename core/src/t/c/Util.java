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
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n' && o.size() < 2048) if (c != '\r') o.write(c);
        return new String(o.toByteArray(), "UTF-8");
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
