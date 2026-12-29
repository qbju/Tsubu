package t.s;

import static t.c.Util.*;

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

abstract class B extends Activity {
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






    // read a bundled file from assets/ (home.gmi, home.gmi.style)
    String as(String n) {
        try { return new String(readAll(getAssets().open(n)), "UTF-8"); } catch (Exception e) { return ""; }
    }

    static java.security.KeyStore KS;
    static synchronized java.security.KeyStore ks() throws Exception { if (KS == null) { KS = java.security.KeyStore.getInstance("AndroidKeyStore"); KS.load(null); } return KS; }

    byte[] pend;
    String mmsg;
    static final ThreadLocal<Object[]> TL = new ThreadLocal<>();
    String fq = "";
    int fi = -1;
    final BackgroundColorSpan hl = new BackgroundColorSpan(0x66ffaa00);

    EditText bar, in;
    TextView bk, fw, st;
    TextView tv;
    ScrollView sv;
    LinearLayout strip;
    HorizontalScrollView hs;
    ProgressBar pb;
    SharedPreferences sp;

    final ArrayList<T> tabs = new ArrayList<>();
    T cur;
    int ac, fg, bg, chip, dp;
    float tx, ty, mcw;
    int tw;
    boolean nt;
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



















    // ---- rendering ----
    static void span(SpannableStringBuilder sb, Object o, int st) {
        sb.setSpan(o, st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }




}
