package t.s;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.QuoteSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.HorizontalScrollView;
import android.widget.ProgressBar;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

abstract class B extends Activity implements X509TrustManager {
    abstract void ask(final String prompt, final String base, final boolean secret, final boolean spartan);
    abstract CharSequence body(byte[] b, String mime, String u, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) throws Exception;
    abstract String feeds();
    abstract CharSequence gem(String s, String base, boolean spartan, String[] fin, java.util.HashMap<String, String> gs);
    abstract void gform(final String blk, final String u);
    abstract void go(String u);
    abstract CharSequence gophermenu(String s);
    abstract boolean has(String k, String u);
    abstract void img(final L l);
    abstract CharSequence mono(String s);
    abstract void newId(final String host, final String u, final String meta);
    abstract void newTab(String u);
    abstract CharSequence nexdir(String s, String base);
    abstract GradientDrawable rnd(int c, int r);
    abstract void show(T t);
    abstract void titan(final String u);


    static boolean isImg(String u) {
        int q = u.indexOf('?');
        String x = (q < 0 ? u : u.substring(0, q)).toLowerCase();
        return x.endsWith(".png") || x.endsWith(".jpg") || x.endsWith(".jpeg") || x.endsWith(".gif") || x.endsWith(".webp");
    }

    static boolean gimg(String u) {
        if (!u.startsWith("gopher://")) return false;
        int s = u.indexOf('/', 9);
        return s > 0 && s + 1 < u.length() && "gIp".indexOf(u.charAt(s + 1)) >= 0;
    }

    // read a bundled file from assets/ (home.gmi, home.gmi.style)
    String as(String n) {
        try { return new String(readAll(getAssets().open(n)), "UTF-8"); } catch (Exception e) { return ""; }
    }

    static java.security.KeyStore KS;
    static synchronized java.security.KeyStore ks() throws Exception { if (KS == null) { KS = java.security.KeyStore.getInstance("AndroidKeyStore"); KS.load(null); } return KS; }
    static final java.util.HashMap<String, SSLContext> CTX = new java.util.HashMap<>();

    byte[] tdata, pend;
    String mmsg, gask;
    static final ThreadLocal<Object[]> TL = new ThreadLocal<>();
    String fq = "";
    int fi = -1;
    final BackgroundColorSpan hl = new BackgroundColorSpan(0x66ffaa00);

    EditText bar;
    TextView bk, fw, st;
    TextView tv;
    ScrollView sv;
    LinearLayout strip;
    HorizontalScrollView hs;
    ProgressBar pb;
    SharedPreferences sp;
    static final java.util.HashMap<String, String> INP = new java.util.HashMap<>();
    final ArrayList<T> tabs = new ArrayList<>();
    T cur;
    int ac, fg, bg, chip, dp;
    float tx, ty, mcw;
    int tw;
    boolean nt;
    static final java.util.HashMap<String, String> SC = new java.util.HashMap<>();
    static final int[] AN = {0xfff2c46b, 0xff7cb7ff, 0xff7ad69a, 0xffff8fb3, 0xffc3a6ff}, AD = {0xffa14f00, 0xff1f5fbf, 0xff1d7a3e, 0xffb0306a, 0xff6a3fc0};

    TextView nb(String s, LinearLayout row) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(s.equals("☆") ? 20 : 24);
        b.setTextColor(ac);
        b.setGravity(android.view.Gravity.CENTER);
        b.setOnClickListener((View.OnClickListener) this);
        row.addView(b, new LinearLayout.LayoutParams(40 * dp, 40 * dp));
        return b;
    }

    static int cut(CharSequence b, int n) {
        if (n >= b.length()) return b.length();
        for (int i = n; i < b.length() && i < n + 4000; i++) if (b.charAt(i) == '\n') return i + 1;
        return n;
    }

    void put(String k, String u, String t, int max) {
        StringBuilder b = new StringBuilder(u).append('\t').append(t == null ? u : t.replace('\n', ' '));
        int n = 1;
        for (String l : sp.getString(k, "").split("\n")) if (l.length() > 0 && !l.split("\t")[0].equals(u) && n++ < max) b.append('\n').append(l);
        sp.edit().putString(k, b.toString()).apply();
    }

    void del(String k, String u) {
        StringBuilder b = new StringBuilder();
        for (String l : sp.getString(k, "").split("\n")) if (l.length() > 0 && !l.split("\t")[0].equals(u)) b.append(l).append('\n');
        sp.edit().putString(k, b.toString()).apply();
    }

    String lst(String k, String pre, String post) {
        StringBuilder b = new StringBuilder();
        for (String l : sp.getString(k, "").split("\n")) if (l.length() > 0) { String[] f = l.split("\t"); b.append(pre).append(f[0]).append(' ').append(f.length > 1 ? f[1] : "").append(post); }
        return b.length() == 0 ? "(empty)\n" : b.toString();
    }

    static byte[] pemBlock(String pem, String type) {
        int a = pem.indexOf("-----BEGIN " + type + "-----");
        if (a < 0) return null;
        a = pem.indexOf('\n', a);
        int b = pem.indexOf("-----END", a);
        return android.util.Base64.decode(pem.substring(a, b), 0);
    }

    static byte[] der(int tag, byte[]... parts) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        int n = 0;
        for (byte[] p : parts) n += p.length;
        o.write(tag);
        if (n < 128) o.write(n); else if (n < 256) { o.write(0x81); o.write(n); } else { o.write(0x82); o.write(n >> 8); o.write(n); }
        for (byte[] p : parts) o.write(p, 0, p.length);
        return o.toByteArray();
    }

    static byte[] hx(String h) { byte[] b = new byte[h.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16); return b; }

    // ---- settings ----
    TextView opt(LinearLayout row, String label, boolean on) {
        TextView c = new TextView(this);
        c.setText(label);
        c.setTextSize(14);
        c.setTextColor(on ? bg : fg);
        c.setBackground(rnd(on ? ac : chip, 14));
        c.setPadding(12 * dp, 6 * dp, 12 * dp, 6 * dp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 4 * dp, 6 * dp, 4 * dp);
        row.addView(c, lp);
        return c;
    }

    TextView lab(LinearLayout l, String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(fg);
        v.setPadding(0, 12 * dp, 0, 2 * dp);
        l.addView(v);
        return v;
    }

    TextView sec(LinearLayout l, String t) {
        TextView v = lab(l, t);
        v.setTextColor(ac);
        v.setTextSize(13);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, 22 * dp, 0, 4 * dp);
        return v;
    }

    TextView act(LinearLayout l, String t, View.OnClickListener c) {
        TextView v = lab(l, t);
        v.setTextSize(16);
        v.setPadding(0, 12 * dp, 0, 12 * dp);
        v.setOnClickListener(c);
        return v;
    }

    // ---- helpers ----
    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Exception e) { return s; }
    }

    static String dec(String s) {
        try { return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8"); } catch (Exception e) { return s; }
    }

    static String res(String base, String l) {
        int s = base.indexOf("://");
        if (s > 0 && base.indexOf('/', s + 3) < 0) { int q = base.indexOf('?'); base = q < 0 ? base + "/" : base.substring(0, q) + "/" + base.substring(q); }
        try { return new URI(base.replace(" ", "%20")).resolve(l.replace(" ", "%20")).toString(); } catch (Exception e) { return l; }
    }

    static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0 && o.size() < 8 << 20) o.write(b, 0, n);
        return o.toByteArray();
    }

    static String line(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n' && o.size() < 2048) if (c != '\r') o.write(c);
        return new String(o.toByteArray(), "UTF-8");
    }

    // declared stylesheet: a link line "=> something.gmi.style ..." in the page
    static String decl(byte[] b) {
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

    static java.util.HashMap<String, String> pst(String s) {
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

    static int col(String v) {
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

    static String g(java.util.HashMap<String, String> m, String t, String k) {
        String v = m.get(t + k);
        return v != null ? v : m.get(k);
    }

    // ---- rendering ----
    static void span(SpannableStringBuilder sb, Object o, int st) {
        sb.setSpan(o, st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    // shrink monospace so the widest line (up to 90 cols) fits without wrapping
    static final int[] B16 = {0x000000, 0xcd3131, 0x0dbc79, 0xe5e510, 0x2472c8, 0xbc3fbc, 0x11a8cd, 0xe5e5e5,
        0x666666, 0xf14c4c, 0x23d18b, 0xf5f543, 0x3b8eea, 0xd670d6, 0x29b8db, 0xffffff};

    static int x256(int n) {
        if (n < 16) return B16[n];
        if (n >= 232) { int g = 8 + (n - 232) * 10; return g * 0x10101; }
        n -= 16;
        int r = n / 36, g = n / 6 % 6, b = n % 6;
        return ((r > 0 ? 55 + r * 40 : 0) << 16) | ((g > 0 ? 55 + g * 40 : 0) << 8) | (b > 0 ? 55 + b * 40 : 0);
    }

    // ---- TOFU trust manager: accept, pin checked after handshake ----
    public void checkClientTrusted(X509Certificate[] c, String a) { }
    public void checkServerTrusted(X509Certificate[] c, String a) { }
    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
}
