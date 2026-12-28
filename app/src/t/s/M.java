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

public class M extends Activity implements X509TrustManager, TextView.OnEditorActionListener, View.OnApplyWindowInsetsListener, View.OnTouchListener, View.OnLongClickListener, View.OnClickListener {
    static final String HOME = "```tsubu\n      .-~~-.\n     /  .   \\       _           _\n    |    '   |     | |_ ____  _| |__ _  _\n    |  .     |     |  _(_-< || | '_ \\ || |\n     \\      /       \\__/__/\\_,_|_.__/\\_,_|\n      '-..-'\n                    smolnet in a grain\n```\n\n> a tiny window onto the small internet\n\n## start here\n=> gemini://geminiprotocol.net/ gemini . geminiprotocol.net\n=> gopher://gopher.floodgap.com/ gopher . floodgap\n=> spartan://mozz.us/ spartan . mozz.us\n=> nex://nightfall.city/ nex . nightfall.city\n=> finger://tilde.team/ finger . tilde.team\n\n## your places\n=> about:bookmarks bookmarks\n=> about:feeds feeds\n=> about:history history\n";
    static final String HSTY = "~ dark-back-color: #10151c\n~ light-back-color: #fbf7ec\n~ line-spacing: 1.25\n~ dark-font-color: #d9d2c0\n~ light-font-color: #3b3428\n~ ## dark-font-color: #8aa4bf\n~ ## light-font-color: #4a6378\n~ ## size: 0.85\n~ ## family: monospace\n~ > dark-font-color: #c9b98f\n~ > light-font-color: #7a6a45\n~ > slant: italic\n~ => dark-font-color: #f2d16b\n~ => light-font-color: #8a5a00\n";

    static class T { final ArrayList<String> hist = new ArrayList<>(), fwd = new ArrayList<>(); boolean nav; String url, ttl, mime; byte[] raw; CharSequence body; int y, gen, pbg, lim; float ls; boolean busy; }
    static class L extends ClickableSpan {
        final M m; final String url, prompt; int c;
        L(M m, String u, String p) { this.m = m; url = u; prompt = p; }
        boolean shown;
        public void onClick(View v) {
            if (prompt != null) m.ask(prompt, url, false, true);
            else if (isImg(url) && (url.startsWith("gemini:") || url.startsWith("spartan:")) || gimg(url)) { if (!shown) { shown = true; m.img(this); } }
            else m.go(url);
        }
        public void updateDrawState(android.text.TextPaint p) { p.setColor(c != 0 ? c : m.ac); }
    }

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

    static java.security.KeyStore KS;
    static synchronized java.security.KeyStore ks() throws Exception { if (KS == null) { KS = java.security.KeyStore.getInstance("AndroidKeyStore"); KS.load(null); } return KS; }
    static final java.util.HashMap<String, SSLContext> CTX = new java.util.HashMap<>();

    static class K implements javax.net.ssl.X509KeyManager {
        final String al;
        K(String a) { al = a; }
        public String chooseClientAlias(String[] t, java.security.Principal[] i, Socket s) { return al; }
        public X509Certificate[] getCertificateChain(String a) {
            try { java.security.cert.Certificate[] c = ks().getCertificateChain(a); X509Certificate[] r = new X509Certificate[c.length]; for (int i = 0; i < c.length; i++) r[i] = (X509Certificate) c[i]; return r; } catch (Exception e) { return null; }
        }
        public java.security.PrivateKey getPrivateKey(String a) { try { return (java.security.PrivateKey) ks().getKey(a, null); } catch (Exception e) { return null; } }
        public String[] getClientAliases(String t, java.security.Principal[] i) { return new String[]{al}; }
        public String[] getServerAliases(String t, java.security.Principal[] i) { return null; }
        public String chooseServerAlias(String t, java.security.Principal[] i, Socket s) { return null; }
    }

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

    GradientDrawable rnd(int c, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(r * dp); return g; }

    @Override
    protected void onCreate(Bundle b) {
        sp = getPreferences(0);
        int th = sp.getInt("th", 0);
        boolean night = nt = th == 2 || th == 0 && (Build.VERSION.SDK_INT < 29 || (getResources().getConfiguration().uiMode & 0x30) == 0x20);
        setTheme(night ? android.R.style.Theme_DeviceDefault : android.R.style.Theme_DeviceDefault_Light);
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        dp = (int) getResources().getDisplayMetrics().density;
        bg = night ? 0xff15191f : 0xfffffdf8;
        fg = night ? 0xffd8dde4 : 0xff1b1e22;
        int ai = sp.getInt("ac", 0) % 5;
        ac = night ? AN[ai] : AD[ai];
        chip = night ? 0xff252b33 : 0xffefe8d8;
        getWindow().setBackgroundDrawable(new ColorDrawable(bg));
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (!night) getWindow().getDecorView().setSystemUiVisibility(Build.VERSION.SDK_INT >= 26 ? 0x2010 : 0x2000);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setOnApplyWindowInsetsListener(this);
        hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        strip = new LinearLayout(this);
        strip.setPadding(6 * dp, 6 * dp, 6 * dp, 0);
        hs.addView(strip);
        l.addView(hs);
        bar = new EditText(this);
        bar.setSingleLine();
        bar.setTextSize(14);
        bar.setTextColor(fg);
        bar.setBackground(rnd(chip, 20));
        bar.setPadding(14 * dp, 8 * dp, 14 * dp, 8 * dp);
        bar.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        bar.setImeOptions(EditorInfo.IME_ACTION_GO);
        bar.setSelectAllOnFocus(true);
        bar.setOnEditorActionListener(this);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bk = nb("‹", row);
        fw = nb("›", row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(4 * dp, 0, 4 * dp, 0);
        row.addView(bar, lp);
        st = nb("☆", row);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.setMargins(4 * dp, 6 * dp, 4 * dp, 4 * dp);
        l.addView(row, rp);
        pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        pb.setVisibility(View.INVISIBLE);
        l.addView(pb, new LinearLayout.LayoutParams(-1, 4 * dp));
        sv = new ScrollView(this);
        tv = new TextView(this);
        tv.setPadding(16 * dp, 8 * dp, 16 * dp, 48 * dp);
        tv.setTextSize(sp.getInt("fs", 16));
        tv.setTextColor(fg);
        tv.setLineSpacing(0, 1.15f);
        if (Build.VERSION.SDK_INT >= 23) { tv.setBreakStrategy(0); tv.setHyphenationFrequency(0); }
        tv.setHighlightColor(ac & 0x55ffffff);
        tv.setTextIsSelectable(true);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
        tv.setOnTouchListener(this);
        tv.setOnLongClickListener(this);
        sv.addView(tv);
        sv.getViewTreeObserver().addOnScrollChangedListener(new android.view.ViewTreeObserver.OnScrollChangedListener() {
            public void onScrollChanged() { if (sv.getScrollY() + 3 * sv.getHeight() > tv.getHeight()) more(); }
        });
        l.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(l);
        android.graphics.Paint mp = new android.graphics.Paint();
        mp.setTypeface(Typeface.MONOSPACE);
        mp.setTextSize(tv.getTextSize());
        mcw = mp.measureText("m");
        tw = getResources().getDisplayMetrics().widthPixels - 34 * dp;
        String[] saved = sp.getString("tabs", "").split("\n");
        for (String s : saved) if (s.indexOf(':') > 0) { T t = new T(); t.url = s; tabs.add(t); }
        Uri d = b == null ? getIntent().getData() : null;
        if (d != null) newTab(d.toString());
        else if (tabs.isEmpty()) newTab("about:home");
        else show(tabs.get(Math.min(sp.getInt("cur", 0), tabs.size() - 1)));
    }

    @Override
    protected void onPause() {
        super.onPause();
        StringBuilder s = new StringBuilder();
        for (T t : tabs) if (t.url != null) s.append(t.url).append('\n');
        sp.edit().putString("tabs", s.toString()).putInt("cur", tabs.indexOf(cur)).apply();
    }

    @Override
    public boolean onTouch(View v, MotionEvent e) { tx = e.getX(); ty = e.getY(); return false; }

    @Override
    public boolean onLongClick(View v) {
        if (!(tv.getText() instanceof Spanned)) return false;
        int o = tv.getOffsetForPosition(tx, ty);
        L[] s = ((Spanned) tv.getText()).getSpans(o, o, L.class);
        if (s.length == 0 || s[0].prompt != null) return false;
        newTab(s[0].url);
        return true;
    }

    TextView nb(String s, LinearLayout row) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(s.equals("☆") ? 20 : 24);
        b.setTextColor(ac);
        b.setGravity(android.view.Gravity.CENTER);
        b.setOnClickListener(this);
        row.addView(b, new LinearLayout.LayoutParams(40 * dp, 40 * dp));
        return b;
    }

    public void onClick(View v) {
        if (cur == null || cur.url == null) return;
        if (v == bk) { if (cur.hist.size() > 1) onBackPressed(); }
        else if (v == fw) { if (!cur.fwd.isEmpty()) { cur.nav = true; go(cur.fwd.remove(cur.fwd.size() - 1)); } }
        else { if (has("bm", cur.url)) del("bm", cur.url); else put("bm", cur.url, cur.ttl, 9999); upd(); }
    }

    static int cut(CharSequence b, int n) {
        if (n >= b.length()) return b.length();
        for (int i = n; i < b.length() && i < n + 4000; i++) if (b.charAt(i) == '\n') return i + 1;
        return n;
    }

    void more() {
        T t = cur;
        if (t == null || t.body == null || t.lim >= t.body.length()) return;
        int e = cut(t.body, t.lim + 24000);
        tv.append(t.body.subSequence(t.lim, e));
        t.lim = e;
    }

    void restyle(final T t, final int g, final String u, final String meta) {
        final byte[] raw = t.raw;
        if (raw == null) return;
        new Thread() { public void run() {
            try {
                final java.util.HashMap<String, String> gs = gemstyle(u, meta, new boolean[]{true, false}, raw);
                if (gs == null || g != t.gen) return;
                final String[] fin = {u, null, gs.get(nt ? "dark-back-color" : "light-back-color"), gs.get("line-spacing"), null};
                final CharSequence b = body(raw, meta, u, false, fin, gs);
                runOnUiThread(new Runnable() { public void run() {
                    if (g != t.gen) return;
                    t.body = b;
                    t.pbg = col(fin[2]);
                    t.ls = 0;
                    try { float lf = Float.parseFloat(fin[3]); if (lf >= 0.5f && lf <= 2) t.ls = lf; } catch (Exception x) { }
                    if (t == cur) { t.y = sv.getScrollY(); show(t); }
                } });
            } catch (Exception e) { }
        } }.start();
    }

    void upd() {
        if (cur == null) return;
        bk.setAlpha(cur.hist.size() > 1 ? 1 : 0.3f);
        fw.setAlpha(cur.fwd.isEmpty() ? 0.3f : 1);
        st.setText(cur.url != null && has("bm", cur.url) ? "★\uFE0E" : "☆\uFE0E");
    }

    void newTab(String u) {
        T t = new T();
        tabs.add(t);
        cur = t;
        tv.setText("");
        go(u);
    }

    void show(T t) {
        cur = t;
        if (t.body == null) { tv.setText(""); if (!t.busy) load(t, t.url, 0); else { bar.setText(t.url); pb.setVisibility(View.VISIBLE); strip(); } return; }
        bar.setText(t.url);
        sv.setBackgroundColor(t.pbg);
        tv.setLineSpacing(0, t.ls > 0 ? 1.15f * t.ls : 1.15f);
        if (t.lim < 12000) t.lim = 12000;
        t.lim = cut(t.body, t.lim);
        tv.setText(t.body.length() > t.lim ? t.body.subSequence(0, t.lim) : t.body);
        pb.setVisibility(t.busy ? View.VISIBLE : View.INVISIBLE);
        final int y = t.y;
        sv.post(new Runnable() { public void run() { sv.scrollTo(0, y); if (sv.getScrollY() + 3 * sv.getHeight() > tv.getHeight()) more(); } });
        strip();
    }

    void sw(T t) { if (cur != null) cur.y = sv.getScrollY(); show(t); }

    void strip() {
        upd();
        strip.removeAllViews();
        for (final T t : tabs) {
            TextView c = new TextView(this);
            String n = t.ttl != null ? t.ttl : t.url;
            c.setText(n);
            c.setSingleLine();
            c.setEllipsize(android.text.TextUtils.TruncateAt.END);
            c.setMaxWidth(140 * dp);
            c.setTextSize(13);
            c.setTextColor(t == cur ? bg : fg);
            c.setBackground(rnd(t == cur ? ac : chip, 14));
            c.setPadding(12 * dp, 6 * dp, 12 * dp, 6 * dp);
            c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { sw(t); } });
            if (t == cur) { final View cv = c; hs.post(new Runnable() { public void run() { hs.smoothScrollTo(Math.max(0, cv.getLeft() - 40 * dp), 0); } }); }
            c.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { close(t); return true; } });
            add(c);
        }
        TextView p = new TextView(this);
        p.setText("＋");
        p.setTextSize(15);
        p.setTextColor(ac);
        p.setPadding(12 * dp, 4 * dp, 12 * dp, 4 * dp);
        p.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (cur != null) cur.y = sv.getScrollY(); newTab(sp.getString("home", "about:home")); } });
        add(p);
        TextView g = new TextView(this);
        g.setText("⋯");
        g.setTextSize(15);
        g.setTextColor(ac);
        g.setPadding(8 * dp, 4 * dp, 12 * dp, 4 * dp);
        g.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { menu(); } });
        add(g);
    }

    // ---- lists in prefs: lines "url<TAB>title" ----
    boolean has(String k, String u) { for (String l : sp.getString(k, "").split("\n")) if (l.split("\t")[0].equals(u)) return true; return false; }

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

    // ---- menu ----
    void menu() {
        final String u = cur.url, ti = cur.ttl;
        final boolean bm = has("bm", u), sb = has("sub", u), gm = u.startsWith("gemini:");
        final String[] it = {"Bookmarks", "History", sb ? "Unsubscribe" : "Subscribe to this page", "Feeds", "Find in page", "Upload here (Titan)", "Send Misfin mail", "Save page to file", "Share link", "Set as home page", "Settings"};
        new AlertDialog.Builder(this).setItems(it, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) {
                switch (w) {
                    case 0: newTab("about:bookmarks"); break;
                    case 1: newTab("about:history"); break;
                    case 2: if (sb) del("sub", u); else put("sub", u, ti, 9999); break;
                    case 3: newTab("about:feeds"); break;
                    case 4: find(); break;
                    case 5: if (gm) titan("titan" + u.substring(6)); break;
                    case 6: go("misfin://"); break;
                    case 7: save(); break;
                    case 8: startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u), null)); break;
                    case 9: sp.edit().putString("home", u).apply(); break;
                    default: settings();
                }
            }
        }).show();
    }

    // ---- find in page ----
    void find() {
        final EditText e = new EditText(this);
        e.setSingleLine();
        e.setText(fq);
        final AlertDialog d = new AlertDialog.Builder(this).setView(e).setPositiveButton("Next", null).setNegativeButton("Close", null).create();
        d.getWindow().setGravity(android.view.Gravity.BOTTOM);
        d.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String q = e.getText().toString().toLowerCase();
                if (q.length() == 0 || !(cur.body instanceof android.text.Spannable)) return;
                if (!q.equals(fq)) fi = -1;
                fq = q;
                String t = cur.body.toString().toLowerCase();
                int i = t.indexOf(q, fi + 1);
                if (i < 0) i = t.indexOf(q);
                if (i < 0) { d.setTitle("Not found"); return; }
                d.setTitle(null);
                fi = i;
                ((android.text.Spannable) cur.body).setSpan(hl, i, i + q.length(), 33);
                tv.setText(cur.body);
                final int o = i;
                tv.post(new Runnable() { public void run() { if (tv.getLayout() != null) sv.smoothScrollTo(0, Math.max(0, tv.getLayout().getLineTop(tv.getLayout().getLineForOffset(o)) - 80 * dp)); } });
            }
        });
    }

    // ---- titan upload (text) ----
    void titan(final String u) {
        runOnUiThread(new Runnable() { public void run() {
            LinearLayout l = new LinearLayout(M.this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setPadding(20 * dp, 0, 20 * dp, 0);
            final EditText tx = new EditText(M.this);
            tx.setHint("text/plain content");
            tx.setMinLines(5);
            tx.setGravity(android.view.Gravity.TOP);
            final EditText tk = new EditText(M.this);
            tk.setSingleLine();
            tk.setHint("token (optional)");
            l.addView(tx);
            l.addView(tk);
            int q = u.indexOf(';');
            final String base = q < 0 ? u : u.substring(0, q);
            new AlertDialog.Builder(M.this).setTitle(base).setView(l).setPositiveButton("Upload", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    try {
                        tdata = tx.getText().toString().getBytes("UTF-8");
                        String t = tk.getText().toString().trim();
                        go(base + ";mime=text/plain;size=" + tdata.length + (t.length() > 0 ? ";token=" + enc(t) : ""));
                    } catch (Exception e) { }
                }
            }).setNegativeButton("Cancel", null).show();
        } });
    }

    // ---- client certificates (identities) in AndroidKeyStore ----
    void newId(final String host, final String u, final String meta) {
        runOnUiThread(new Runnable() { public void run() {
            final EditText e = new EditText(M.this);
            e.setSingleLine();
            e.setHint("name (CN)");
            new AlertDialog.Builder(M.this).setTitle("Certificate requested").setMessage(meta + "\n\nCreate an identity for " + host + "?").setView(e)
                .setPositiveButton("Create", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            String n = e.getText().toString().trim();
                            java.util.Calendar c = java.util.Calendar.getInstance();
                            c.add(java.util.Calendar.YEAR, 20);
                            java.security.KeyPairGenerator g = java.security.KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
                            g.initialize(new android.security.keystore.KeyGenParameterSpec.Builder("id:" + host, android.security.keystore.KeyProperties.PURPOSE_SIGN)
                                .setDigests("NONE", "SHA-256", "SHA-384", "SHA-512")
                                .setCertificateSubject(new javax.security.auth.x500.X500Principal("CN=" + (n.length() > 0 ? n.replaceAll("[,=+<>#;\"\\\\]", "") : "tsubu")))
                                .setCertificateNotAfter(c.getTime()).build());
                            g.generateKeyPair();
                            go(u);
                        } catch (Exception x) { tv.setText("Error: " + x); }
                    }
                }).setNegativeButton("Cancel", null).show();
        } });
    }

    void ids() {
        final ArrayList<String> a = new ArrayList<>();
        try { for (java.util.Enumeration<String> e = ks().aliases(); e.hasMoreElements(); ) { String x = e.nextElement(); if (x.startsWith("id:")) a.add(x.substring(3)); } } catch (Exception e) { }
        final String[] it = a.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(it.length == 0 ? "No identities yet" : "Tap to delete an identity").setItems(it, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { try { ks().deleteEntry("id:" + it[w]); } catch (Exception e) { } }
        }).setNegativeButton("Close", null).show();
    }

    // ---- images ----
    CharSequence pic(byte[] b) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        int s = 1;
        while (o.outWidth / (s * 2) >= tw) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (bm == null) return null;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(getResources(), bm);
        int w = Math.min(tw, bm.getWidth() * dp), h = bm.getHeight() * w / Math.max(1, bm.getWidth());
        d.setBounds(0, 0, w, h);
        SpannableStringBuilder sb = new SpannableStringBuilder("\uFFFC");
        span(sb, new android.text.style.ImageSpan(d), 0);
        return sb;
    }

    byte[] raw(String u) throws Exception {
        URI x = new URI(u);
        boolean g = u.startsWith("gemini:"), go = u.startsWith("gopher:");
        int port = x.getPort() < 0 ? (g ? 1965 : go ? 70 : 300) : x.getPort();
        Socket r = new Socket();
        r.connect(new InetSocketAddress(x.getHost(), port), 15000);
        r.setSoTimeout(30000);
        Socket so = r;
        try {
            if (go) { String p = dec(x.getRawPath()); so.getOutputStream().write(((p.length() > 2 ? p.substring(2) : "") + "\r\n").getBytes("UTF-8")); return readAll(so.getInputStream()); }
            if (g) { so = ssl(r, x.getHost(), port); so.getOutputStream().write((u + "\r\n").getBytes("UTF-8")); }
            else { String p = x.getRawPath(); so.getOutputStream().write((x.getHost() + " " + (p == null || p.length() == 0 ? "/" : p) + " 0\r\n").getBytes("UTF-8")); }
            InputStream in = so.getInputStream();
            if (!line(in).startsWith("2")) return null;
            return readAll(in);
        } finally { so.close(); r.close(); }
    }

    void img(final L l) {
        final T t = cur;
        new Thread() { public void run() {
            CharSequence p = null;
            try { byte[] b = raw(l.url); if (b != null) p = pic(b); } catch (Exception e) { }
            final CharSequence pp = p;
            runOnUiThread(new Runnable() { public void run() {
                if (!(t.body instanceof SpannableStringBuilder)) return;
                SpannableStringBuilder sb = (SpannableStringBuilder) t.body;
                int e = sb.getSpanEnd(l);
                if (e < 0) return;
                sb.insert(e, pp != null ? new SpannableStringBuilder("\n").append(pp) : "  (image failed)");
                if (t == cur) { int y = sv.getScrollY(); tv.setText(sb); t.y = y; show(t); }
            } });
        } }.start();
    }

    // ---- gemlog subscriptions ----
    String feeds() {
        ArrayList<String> e = new ArrayList<>();
        for (String l : sp.getString("sub", "").split("\n")) {
            if (l.length() == 0) continue;
            String[] f = l.split("\t");
            String u = f[0], name = f.length > 1 ? f[1] : u;
            try {
                byte[] b = raw(u);
                if (b == null) continue;
                for (String x : new String(b, "UTF-8").split("\n")) {
                    if (!x.startsWith("=>")) continue;
                    String r = x.substring(2).trim();
                    int sp = 0;
                    while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                    String lab = r.substring(sp).trim();
                    if (lab.length() >= 10 && lab.substring(0, 10).matches("\\d{4}-\\d{2}-\\d{2}"))
                        e.add(lab.substring(0, 10) + "\t" + res(u, r.substring(0, sp)) + "\t" + lab.substring(10).replaceFirst("^[\\s:\\-–—]+", "") + " · " + name);
                }
            } catch (Exception x) { }
        }
        java.util.Collections.sort(e, java.util.Collections.reverseOrder());
        StringBuilder b = new StringBuilder("# Feeds\n");
        String last = "";
        for (int i = 0; i < e.size() && i < 150; i++) {
            String[] f = e.get(i).split("\t");
            if (!f[0].equals(last)) { b.append("\n### ").append(f[0]).append('\n'); last = f[0]; }
            b.append("=> ").append(f[1]).append(' ').append(f[2]).append('\n');
        }
        if (e.isEmpty()) b.append("\nNo entries. Open a gemlog and choose Subscribe from the ⋯ menu.\n");
        return b.toString();
    }

    // ---- save page / import identity ----
    void save() {
        if (cur.raw == null) { tv.setText("Nothing to save on this page."); return; }
        pend = cur.raw;
        String n = cur.url.replaceAll("[?#;].*", "");
        n = n.substring(n.lastIndexOf('/') + 1);
        if (n.length() == 0) n = "index.gmi";
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(cur.mime == null || cur.mime.length() == 0 ? "text/gemini" : cur.mime.split(";")[0].trim()).putExtra(Intent.EXTRA_TITLE, n), 1);
    }

    @Override
    protected void onActivityResult(int rq, int rc, Intent d) {
        if (rc != RESULT_OK || d == null || d.getData() == null) return;
        try {
            if (rq == 1) { OutputStream o = getContentResolver().openOutputStream(d.getData()); o.write(pend); o.close(); }
            if (rq == 2) { InputStream i = getContentResolver().openInputStream(d.getData()); final String pem = new String(readAll(i), "US-ASCII"); i.close(); importPem(pem); }
        } catch (Exception e) { tv.setText("Error: " + e); }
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

    void importPem(final String pem) {
        final EditText e = new EditText(this);
        e.setSingleLine();
        e.setText("misfin");
        new AlertDialog.Builder(this).setTitle("Import identity").setMessage("Use it for which host? (\"misfin\" = sender for Misfin mail)").setView(e)
            .setPositiveButton("Import", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    try {
                        X509Certificate c = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(pemBlock(pem, "CERTIFICATE")));
                        String alg = c.getPublicKey().getAlgorithm();
                        byte[] k = pemBlock(pem, "PRIVATE KEY"), r = pemBlock(pem, "RSA PRIVATE KEY"), ec = pemBlock(pem, "EC PRIVATE KEY");
                        if (k == null && r != null) k = der(0x30, hx("020100300d06092a864886f70d0101010500"), der(4, r));
                        if (k == null && ec != null) k = der(0x30, hx("020100301306072a8648ce3d020106082a8648ce3d030107"), der(4, ec));
                        java.security.PrivateKey pk = java.security.KeyFactory.getInstance(alg).generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(k));
                        ks().setEntry("id:" + e.getText().toString().trim(), new java.security.KeyStore.PrivateKeyEntry(pk, new java.security.cert.Certificate[]{c}),
                            new android.security.keystore.KeyProtection.Builder(android.security.keystore.KeyProperties.PURPOSE_SIGN)
                                .setDigests("NONE", "SHA-256", "SHA-384", "SHA-512").setSignaturePaddings("PKCS1").build());
                        tv.setText("Imported identity: " + c.getSubjectX500Principal().getName());
                    } catch (Exception x) { tv.setText("Import failed: " + x); }
                }
            }).setNegativeButton("Cancel", null).show();
    }

    // ---- Misfin (prototype B) ----
    CharSequence misfin(final String u) throws Exception {
        if (mmsg == null) {
            runOnUiThread(new Runnable() { public void run() {
                LinearLayout l = new LinearLayout(M.this);
                l.setOrientation(LinearLayout.VERTICAL);
                l.setPadding(20 * dp, 0, 20 * dp, 0);
                final EditText to = new EditText(M.this);
                to.setSingleLine();
                to.setHint("user@host");
                to.setText(u.substring(9));
                final EditText tx = new EditText(M.this);
                tx.setHint("message (gemtext)");
                tx.setMinLines(5);
                tx.setGravity(android.view.Gravity.TOP);
                l.addView(to);
                l.addView(tx);
                if (u.length() > 9) tx.requestFocus();
                new AlertDialog.Builder(M.this).setTitle("Misfin mail").setView(l).setPositiveButton("Send", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { mmsg = tx.getText().toString().replace("\r", ""); go("misfin://" + to.getText().toString().trim()); }
                }).setNegativeButton("Cancel", null).show();
            } });
            return null;
        }
        String m = mmsg;
        mmsg = null;
        if (u.indexOf('@') < 0) return "Misfin: address must be user@host";
        String to = u.substring(9), host = to.substring(to.indexOf('@') + 1);
        int port = 1958, c = host.lastIndexOf(':');
        if (c > host.lastIndexOf(']')) { port = Integer.parseInt(host.substring(c + 1)); host = host.substring(0, c); }
        Socket raw = new Socket();
        raw.connect(new InetSocketAddress(host, port), 15000);
        raw.setSoTimeout(30000);
        SSLSocket so = ssl(raw, host, port, "id:misfin");
        so.getOutputStream().write(("misfin://" + to + " " + m + "\r\n").getBytes("UTF-8"));
        String r = line(so.getInputStream());
        so.close();
        return gem("# Misfin\n\nTo: " + to + "\n\n> " + r + "\n\n" + (r.startsWith("2") ? "Delivered." : "Not delivered.") + "\n", "about:misfin", false, null, null);
    }

    // ---- Guppy (UDP, v0.4.x) ----
    CharSequence guppy(String u, int redirs, String[] fin) throws Exception {
        URI x = new URI(u.replace(" ", "%20"));
        java.net.DatagramSocket ds = new java.net.DatagramSocket();
        try {
            ds.connect(new InetSocketAddress(x.getHost(), x.getPort() < 0 ? 6775 : x.getPort()));
            ds.setSoTimeout(2000);
            byte[] rq = (u + "\r\n").getBytes("UTF-8");
            java.util.TreeMap<Long, byte[]> ch = new java.util.TreeMap<>();
            long first = -1, eof = -1;
            String mime = null;
            byte[] buf = new byte[65536];
            long end = System.currentTimeMillis() + 30000;
            int tries = 0;
            while (System.currentTimeMillis() < end) {
                if (ch.isEmpty() && first < 0 && tries < 6) { ds.send(new java.net.DatagramPacket(rq, rq.length)); tries++; }
                java.net.DatagramPacket pk = new java.net.DatagramPacket(buf, buf.length);
                try { ds.receive(pk); } catch (java.net.SocketTimeoutException e) { continue; }
                byte[] d = java.util.Arrays.copyOf(pk.getData(), pk.getLength());
                int i = 0;
                while (i + 1 < d.length && !(d[i] == '\r' && d[i + 1] == '\n')) i++;
                if (i + 1 >= d.length) continue;
                String h = new String(d, 0, i, "UTF-8");
                byte[] body = java.util.Arrays.copyOfRange(d, i + 2, d.length);
                int sp = h.indexOf(' ');
                String n = sp < 0 ? h : h.substring(0, sp);
                if (n.equals("1")) { ask(h.substring(2), u, false, true); return null; }
                if (n.equals("3")) { if (redirs >= 3) return "Too many redirects"; String nu = res(u, h.substring(2)); fin[0] = nu; return fetch(nu, redirs + 1, fin); }
                if (n.equals("4")) return "Guppy error: " + h.substring(Math.min(2, h.length()));
                long q = Long.parseLong(n);
                byte[] ack = (n + "\r\n").getBytes("UTF-8");
                ds.send(new java.net.DatagramPacket(ack, ack.length));
                if (sp > 0) { first = q; mime = h.substring(sp + 1); }
                if (body.length == 0) eof = q; else ch.put(q, body);
                if (first >= 0 && eof >= 0 && ch.size() >= eof - first) break;
            }
            if (first < 0 || eof < 0) return "Guppy: timed out";
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            for (long q = first; q < eof; q++) { byte[] b = ch.get(q); if (b != null) o.write(b, 0, b.length); }
            return body(o.toByteArray(), mime, u, false, fin, null);
        } finally { ds.close(); }
    }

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

    void settings() {
        final android.content.SharedPreferences.Editor ed = sp.edit();
        final android.app.Dialog dl = new android.app.Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        int sbh = getResources().getIdentifier("status_bar_height", "dimen", "android");
        root.setPadding(0, sbh > 0 ? getResources().getDimensionPixelSize(sbh) : 24 * dp, 0, 0);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i.consumeSystemWindowInsets(); }
        });
        LinearLayout hd = new LinearLayout(this);
        hd.setGravity(android.view.Gravity.CENTER_VERTICAL);
        hd.setPadding(4 * dp, 8 * dp, 0, 8 * dp);
        TextView x = new TextView(this);
        x.setText("‹");
        x.setTextSize(26);
        x.setTextColor(ac);
        x.setGravity(android.view.Gravity.CENTER);
        x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dl.dismiss(); } });
        hd.addView(x, new LinearLayout.LayoutParams(48 * dp, 48 * dp));
        TextView ht = new TextView(this);
        ht.setText("Settings");
        ht.setTextSize(20);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        ht.setTextColor(fg);
        hd.addView(ht);
        root.addView(hd);
        ScrollView sc = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(20 * dp, 0, 20 * dp, 40 * dp);
        sc.addView(l);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        sec(l, "DISPLAY");
        final TextView fl = lab(l, "Font size: " + sp.getInt("fs", 16));
        final TextView pv = new TextView(this);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(16);
        sb.setProgress(sp.getInt("fs", 16) - 10);
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int v, boolean u) { fl.setText("Font size: " + (v + 10)); pv.setTextSize(v + 10); ed.putInt("fs", v + 10); }
            public void onStartTrackingTouch(android.widget.SeekBar s) { }
            public void onStopTrackingTouch(android.widget.SeekBar s) { }
        });
        l.addView(sb);
        pv.setText("The quick brown fox — スモールネット");
        pv.setTextSize(sp.getInt("fs", 16));
        pv.setTextColor(fg);
        l.addView(pv);
        lab(l, "Theme");
        final LinearLayout r1 = new LinearLayout(this);
        l.addView(r1);
        String[] tn = {"Auto", "Light", "Dark"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            opt(r1, tn[i], sp.getInt("th", 0) == i).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                ed.putInt("th", k);
                for (int j = 0; j < 3; j++) { TextView c = (TextView) r1.getChildAt(j); c.setTextColor(j == k ? bg : fg); c.setBackground(rnd(j == k ? ac : chip, 14)); }
            } });
        }
        lab(l, "Accent colour");
        final LinearLayout r2 = new LinearLayout(this);
        l.addView(r2);
        for (int i = 0; i < 5; i++) {
            final int k = i;
            TextView c = opt(r2, "●", sp.getInt("ac", 0) == i);
            c.setTextColor(nt ? AN[i] : AD[i]);
            c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                ed.putInt("ac", k);
                for (int j = 0; j < 5; j++) r2.getChildAt(j).setBackground(rnd(j == k ? fg : chip, 14));
            } });
        }
        final android.widget.CheckBox gs = new android.widget.CheckBox(this);
        gs.setText("Use Gemstyle (capsule colours & fonts)");
        gs.setTextColor(fg);
        gs.setChecked(sp.getBoolean("gs", true));
        l.addView(gs);
        lab(l, "Fetch Gemstyle");
        final LinearLayout r3 = new LinearLayout(this);
        l.addView(r3);
        String[] gn = {"Only when declared", "Also look for it"};
        for (int i = 0; i < 2; i++) {
            final int k = i;
            opt(r3, gn[i], sp.getInt("gsm", 0) == i).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                ed.putInt("gsm", k);
                for (int j = 0; j < 2; j++) { TextView c = (TextView) r3.getChildAt(j); c.setTextColor(j == k ? bg : fg); c.setBackground(rnd(j == k ? ac : chip, 14)); }
            } });
        }
        sec(l, "HOME PAGE");
        final EditText hp = new EditText(this);
        hp.setSingleLine();
        hp.setTextColor(fg);
        hp.setText(sp.getString("home", "about:home"));
        hp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        l.addView(hp);
        sec(l, "CERTIFICATES & IDENTITIES");
        act(l, "Known server certificates (TOFU)…", new View.OnClickListener() { public void onClick(View v) { pins(); } });
        act(l, "Client identities…", new View.OnClickListener() { public void onClick(View v) { ids(); } });
        act(l, "Import identity (PEM)…", new View.OnClickListener() { public void onClick(View v) { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2); } });
        sec(l, "DATA");
        act(l, "Bookmarks", new View.OnClickListener() { public void onClick(View v) { dl.dismiss(); go("about:bookmarks"); } });
        act(l, "Clear history", new View.OnClickListener() { public void onClick(View v) { sp.edit().remove("hi").apply(); ((TextView) v).setText("History cleared ✓"); } });
        sec(l, "ABOUT");
        String vn = "";
        try { vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { }
        lab(l, "tsubu " + vn + " — smolnet in a grain.\ngemini · gopher(+) · spartan · nex · finger · guppy · misfin · titan");
        l.setFocusableInTouchMode(true);
        l.requestFocus();
        dl.setContentView(root);
        dl.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dl.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                String h = hp.getText().toString().trim();
                ed.putBoolean("gs", gs.isChecked()).putString("home", h.length() > 0 ? h : "about:home").commit();
                SC.clear();
                recreate();
            }
        });
        dl.show();
    }

    void pins() {
        final ArrayList<String> k = new ArrayList<>();
        for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet())
            if (e.getKey().indexOf(':') > 0 && e.getValue() instanceof String && ((String) e.getValue()).length() == 64) k.add(e.getKey());
        java.util.Collections.sort(k);
        final String[] a = k.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Tap to forget a certificate").setItems(a, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { sp.edit().remove(a[w]).apply(); }
        }).setNeutralButton("Forget all", new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { android.content.SharedPreferences.Editor e = sp.edit(); for (String x : a) e.remove(x); e.apply(); }
        }).setNegativeButton("Close", null).show();
    }

    void add(View c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, 6 * dp, 0);
        strip.addView(c, lp);
    }

    void close(T t) {
        int i = tabs.indexOf(t);
        tabs.remove(t);
        t.gen++;
        if (tabs.isEmpty()) { newTab("about:home"); return; }
        if (t == cur) show(tabs.get(Math.max(0, i - 1))); else strip();
    }

    @Override
    public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
        v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
        return i.consumeSystemWindowInsets();
    }

    @Override
    protected void onNewIntent(Intent it) {
        if (it.getData() != null) newTab(it.getData().toString());
    }

    @Override
    public boolean onEditorAction(TextView v, int a, KeyEvent e) {
        String u = bar.getText().toString().trim();
        if (u.length() == 0) return true;
        if (u.indexOf("://") < 0 && !u.startsWith("about:")) u = "gemini://" + u;
        go(u);
        tv.requestFocus();
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(bar.getWindowToken(), 0);
        return true;
    }

    @Override
    public void onBackPressed() {
        ArrayList<String> h = cur.hist;
        int n = h.size();
        if (n < 2) { super.onBackPressed(); return; }
        cur.fwd.add(h.remove(n - 1));
        cur.nav = true;
        go(h.remove(n - 2));
    }

    void go(String u) { load(cur, u, 0); }

    void load(final T t, final String u, final int redirs) {
        final int g = ++t.gen;
        final String prev = t.url;
        t.url = u;
        t.busy = true;
        if (t == cur) { bar.setText(u); pb.setVisibility(View.VISIBLE); strip(); }
        new Thread() {
            public void run() {
                CharSequence r;
                final String[] fin = {u, null, null, null, null};
                TL.set(null);
                try { r = fetch(u, redirs, fin); } catch (Throwable x) { r = "Error: " + x; }
                final Object[] rw = TL.get();
                final CharSequence rr = r;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (g != t.gen) return;
                        t.busy = false;
                        if (rr == null) { t.nav = false; if (t.body != null) t.url = prev; if (t == cur) { pb.setVisibility(View.INVISIBLE); bar.setText(t.url); } return; }
                        String f = fin[0];
                        if (t.hist.isEmpty() || !t.hist.get(t.hist.size() - 1).equals(f)) t.hist.add(f);
                        if (!t.nav) t.fwd.clear();
                        t.nav = false;
                        if (!f.startsWith("about:")) put("hi", f, fin[1], 300);
                        t.url = f;
                        t.raw = rw != null ? (byte[]) rw[0] : null;
                        t.mime = rw != null ? (String) rw[1] : null;
                        t.body = rr;
                        t.y = 0;
                        t.lim = 0;
                        int h = f.indexOf("://");
                        t.pbg = col(fin[2]);
                        t.ls = 0;
                        try { float lf = Float.parseFloat(fin[3]); if (lf >= 0.5f && lf <= 2) t.ls = lf; } catch (Exception x) { }
                        t.ttl = fin[1] != null ? fin[1] : h > 0 ? f.substring(h + 3) : f;
                        if (t == cur) show(t); else strip();
                        if (fin[4] != null) restyle(t, g, f, fin[4]);
                    }
                });
            }
        }.start();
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

    void ask(final String prompt, final String base, final boolean secret, final boolean spartan) {
        runOnUiThread(new Runnable() {
            public void run() {
                final EditText e = new EditText(M.this);
                e.setSingleLine();
                e.setImeOptions(EditorInfo.IME_ACTION_GO);
                if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                final AlertDialog[] dl = {null};
                final Runnable ok = new Runnable() {
                    public void run() {
                        dl[0].dismiss();
                        String q = enc(e.getText().toString());
                        int i = base.indexOf('?');
                        String b = i < 0 ? base : base.substring(0, i);
                        int k = b.indexOf("%09");
                        if (!spartan && b.startsWith("gopher") && k > 0) b = b.substring(0, k);
                        go(!spartan && b.startsWith("gopher") ? b + "%09" + q : b + "?" + q);
                    }
                };
                e.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                    public boolean onEditorAction(TextView v, int a, KeyEvent k) { ok.run(); return true; }
                });
                dl[0] = new AlertDialog.Builder(M.this).setMessage(prompt).setView(e)
                    .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) { ok.run(); }
                    }).setNegativeButton("Cancel", null).create();
                dl[0].getWindow().setSoftInputMode(5);
                dl[0].show();
                e.requestFocus();
            }
        });
    }

    // ---- networking ----
    CharSequence fetch(String u, int redirs, String[] fin) throws Exception {
        if (u.startsWith("about:")) {
            if (u.startsWith("about:forget?")) { sp.edit().remove(u.substring(13)).apply(); return "Forgot certificate for " + u.substring(13); }
            if (u.equals("about:bookmarks")) { fin[1] = "Bookmarks"; return gem("# Bookmarks\n\n" + lst("bm", "=> ", "\n"), u, false, null, null); }
            if (u.equals("about:history")) { fin[1] = "History"; return gem("# History\n\n=> about:clearhistory Clear history\n\n" + lst("hi", "=> ", "\n"), u, false, null, null); }
            if (u.equals("about:clearhistory")) { sp.edit().remove("hi").apply(); return "History cleared."; }
            if (u.equals("about:feeds")) { fin[1] = "Feeds"; return gem(feeds(), u, false, null, null); }
            fin[1] = "tsubu";
            java.util.HashMap<String, String> hs = sp.getBoolean("gs", true) ? pst(HSTY) : null;
            if (hs != null) { fin[2] = hs.get(nt ? "dark-back-color" : "light-back-color"); fin[3] = hs.get("line-spacing"); }
            return gem(HOME + "\n## bookmarks\n" + lst("bm", "=> ", "\n"), u, false, fin, hs);
        }
        int s = u.indexOf("://");
        if (s < 0) throw new Exception("bad url");
        String sch = u.substring(0, s);
        String rest = u.substring(s + 3);
        int pe = rest.length();
        for (int i = 0; i < rest.length(); i++) { char c = rest.charAt(i); if (c == '/' || c == '?' || c == '#') { pe = i; break; } }
        String hp = rest.substring(0, pe), path = rest.substring(pe);
        int h = path.indexOf('#');
        if (h >= 0) path = path.substring(0, h);
        String host = hp;
        if (sch.equals("titan") && tdata == null) { titan(u); return null; }
        if (sch.equals("misfin")) return misfin(u);
        if (sch.equals("guppy")) return guppy(u, redirs, fin);
        int port = sch.equals("gemini") || sch.equals("titan") ? 1965 : sch.equals("gopher") ? 70 : sch.equals("spartan") ? 300 : sch.equals("nex") ? 1900 : sch.equals("finger") ? 79 : -1;
        if (port < 0) {
            final String uu = u;
            runOnUiThread(new Runnable() { public void run() {
                new AlertDialog.Builder(M.this).setTitle("Open in another app?").setMessage(uu)
                    .setPositiveButton("Open", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uu))); } catch (Exception e) { } }
                    }).setNegativeButton("Cancel", null).show();
            } });
            return null;
        }
        int c = hp.lastIndexOf(':');
        if (c > hp.lastIndexOf(']')) { port = Integer.parseInt(hp.substring(c + 1)); host = hp.substring(0, c); }
        if (host.startsWith("[")) host = host.substring(1, host.length() - 1);
        Socket so = new Socket();
        so.connect(new InetSocketAddress(host, port), 15000);
        so.setSoTimeout(30000);
        try {
            if (sch.equals("gemini") || sch.equals("titan")) return gemini(so, host, port, u, redirs, fin);
            OutputStream o = so.getOutputStream();
            InputStream in = so.getInputStream();
            if (sch.equals("gopher")) {
                String p = dec(path);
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
                        so = new Socket();
                        so.connect(new InetSocketAddress(host, port), 15000);
                        so.setSoTimeout(30000);
                        o = so.getOutputStream();
                        in = so.getInputStream();
                        plus = "+";
                    } else { o.write((sel + "\t+\t1\r\n+-1\r\n" + gask + ".\r\n").getBytes("UTF-8")); gask = null; plus = "+"; sel = null; }
                }
                if (sel != null) o.write((sel + (srch.length() > 0 ? "\t" + srch : "") + (plus.length() > 0 ? "\t" + plus : "") + "\r\n").getBytes("UTF-8"));
                byte[] b = readAll(in);
                if (plus.length() > 0) {
                    int e = 0;
                    while (e + 1 < b.length && !(b[e] == '\r' && b[e + 1] == '\n')) e++;
                    String gh = new String(b, 0, Math.min(e, b.length), "UTF-8");
                    if (gh.startsWith("--")) return "Gopher+ error:\n" + new String(b, Math.min(e + 2, b.length), Math.max(0, b.length - e - 2), "UTF-8");
                    if (gh.startsWith("+")) b = java.util.Arrays.copyOfRange(b, Math.min(e + 2, b.length), b.length);
                    if (plus.equals("!") || plus.startsWith("$")) return mono(new String(b, "UTF-8"));
                }
                if (t == '1' || t == '7') return gophermenu(new String(b, "UTF-8"));
                if (t == '0' && b.length >= 3 && b[b.length - 3] == '.' && b[b.length - 2] == '\r') b = java.util.Arrays.copyOf(b, b.length - 3);
                return body(b, t == '0' ? "text/plain" : t == 'g' ? "image/gif" : t == 'I' || t == 'p' ? "image/png" : t == 'h' ? "text/html" : "application/octet-stream", u, false, fin, null);
            }
            if (sch.equals("spartan")) {
                int q = path.indexOf('?');
                byte[] data = q < 0 ? new byte[0] : dec(path.substring(q + 1)).getBytes("UTF-8");
                String p = q < 0 ? path : path.substring(0, q);
                if (p.length() == 0) p = "/";
                if (q < 0 && INP.containsKey(u)) { so.close(); ask(INP.get(u), u, false, true); return null; }
                o.write((host + " " + p + " " + data.length + "\r\n").getBytes("UTF-8"));
                o.write(data);
                String hd = line(in);
                char st = hd.length() > 0 ? hd.charAt(0) : '?';
                String meta = hd.length() > 2 ? hd.substring(2) : "";
                if (st == '3') {
                    if (redirs >= 3) return "Too many redirects";
                    so.close();
                    String nu = res(u, meta);
                    fin[0] = nu;
                    return fetch(nu, redirs + 1, fin);
                }
                if (st != '2') return "Spartan " + hd;
                byte[] sb = readAll(in);
                if (sb.length == 0 && q < 0) { ask("Empty page. Send input?", u, false, true); return null; }
                return body(sb, meta, u, true, fin, null);
            }
            if (sch.equals("nex")) {
                String p = path.startsWith("/") ? path.substring(1) : path;
                o.write((p + "\r\n").getBytes("UTF-8"));
                String body = new String(readAll(in), "UTF-8");
                if (p.length() == 0 || p.endsWith("/")) return nexdir(body, u);
                return p.endsWith(".gmi") ? gem(body, u, false, fin, null) : mono(body);
            }
            // finger
            String user = dec(path.startsWith("/") ? path.substring(1) : path);
            o.write((user + "\r\n").getBytes("UTF-8"));
            return mono(new String(readAll(in), "UTF-8"));
        } finally {
            try { so.close(); } catch (Exception e) { }
        }
    }

    SSLSocket ssl(Socket raw, String host, int port) throws Exception { return ssl(raw, host, port, "id:" + host); }

    SSLSocket ssl(Socket raw, String host, int port, String al) throws Exception {
        boolean id = false;
        try { id = ks().containsAlias(al); } catch (Exception e) { }
        SSLContext ctx;
        synchronized (CTX) {
            ctx = CTX.get(id ? al : "");
            if (ctx == null) {
                ctx = SSLContext.getInstance("TLS");
                ctx.init(id ? new javax.net.ssl.KeyManager[]{new K(al)} : null, new TrustManager[]{this}, null);
                CTX.put(id ? al : "", ctx);
            }
        }
        SSLSocket so = (SSLSocket) ctx.getSocketFactory().createSocket(raw, host, port, true);
        so.startHandshake();
        X509Certificate cert = (X509Certificate) so.getSession().getPeerCertificates()[0];
        byte[] dg = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
        StringBuilder fp = new StringBuilder();
        for (byte x : dg) fp.append(Integer.toHexString((x & 0xff) | 0x100).substring(1));
        String key = host + ":" + port, old = sp.getString(key, null);
        if (old == null) sp.edit().putString(key, fp.toString()).apply();
        else if (!old.equals(fp.toString())) { so.close(); throw new Exception("PIN\n" + key + "\n" + old + "\n" + fp); }
        return so;
    }

    // fetch a .gmi.style file (cached; "" = none)
    String stl(String u, boolean[] net) {
        String c = SC.get(u);
        if (c != null) return c;
        if (!net[0]) { net[1] = true; return ""; }
        c = "";
        try {
            URI x = new URI(u);
            int port = x.getPort() < 0 ? 1965 : x.getPort();
            Socket raw = new Socket();
            raw.connect(new InetSocketAddress(x.getHost(), port), 10000);
            raw.setSoTimeout(15000);
            SSLSocket so = ssl(raw, x.getHost(), port);
            so.getOutputStream().write((u + "\r\n").getBytes("UTF-8"));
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

    java.util.HashMap<String, String> gemstyle(String u, String meta, boolean[] net, byte[] body) {
        if (!sp.getBoolean("gs", true)) return null;
        String m = meta.toLowerCase(), s = null, dc;
        int i = m.indexOf("style=");
        if (i >= 0) {
            String v = meta.substring(i + 6).split(";")[0].trim();
            if (v.equalsIgnoreCase("none")) return null;
            s = stl(res(u, v), net);
        } else if ((dc = decl(body)) != null) {
            s = stl(res(u, dc), net);
        } else if (sp.getInt("gsm", 0) == 0) {
            return null;
        } else {
            int q = u.indexOf('?');
            String b = q < 0 ? u : u.substring(0, q);
            if (b.endsWith(".gmi")) s = stl(b + ".style", net);
            if (s == null || s.length() == 0) {
                String d = b.substring(0, b.lastIndexOf('/'));
                int h = d.indexOf("://");
                int k = d.lastIndexOf('/');
                String name = k <= h + 2 ? "root" : d.substring(k + 1);
                s = stl(res(b, name + ".gmi.style"), net);
            }
        }
        if (s == null || s.length() == 0) return null;
        return pst(s);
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

    void sty(SpannableStringBuilder sb, int st, String t, java.util.HashMap<String, String> m) {
        if (m == null || st >= sb.length()) return;
        int c = col(g(m, t, nt ? "dark-font-color" : "light-font-color"));
        if (c != 0) { span(sb, new ForegroundColorSpan(c), st); for (L x : sb.getSpans(st, sb.length(), L.class)) x.c = c; }
        String v = g(m, t, "family");
        if (v != null && !v.equals("system")) span(sb, new TypefaceSpan(v.equals("cjk-serif") || v.equals("fantasy") ? "serif" : v), st);
        if ("bold".equals(g(m, t, "weight"))) span(sb, new StyleSpan(Typeface.BOLD), st);
        if ("italic".equals(g(m, t, "slant"))) span(sb, new StyleSpan(Typeface.ITALIC), st);
        try { float f = Float.parseFloat(g(m, t, "size")); if (f >= 0.5f && f <= 2) span(sb, new RelativeSizeSpan(f), st); } catch (Exception e) { }
        v = g(m, t, "align");
        if ("center".equals(v) || "right".equals(v)) span(sb, new android.text.style.AlignmentSpan.Standard(v.equals("center") ? android.text.Layout.Alignment.ALIGN_CENTER : android.text.Layout.Alignment.ALIGN_OPPOSITE), st);
    }

    CharSequence gemini(Socket raw, String host, int port, String u, int redirs, String[] fin) throws Exception {
        SSLSocket so;
        try { so = ssl(raw, host, port); } catch (Exception e) {
            String[] p = String.valueOf(e.getMessage()).split("\n");
            if (p.length < 4 || !p[0].equals("PIN")) throw e;
            return gem("# Certificate changed\n\n" + p[1] + " now presents a different certificate than the one first seen.\n\nOld: " + p[2] + "\nNew: " + p[3] + "\n\n=> about:forget?" + p[1] + " Forget the old one (then reload)\n", u, false, null, null);
        }
        OutputStream o = so.getOutputStream();
        o.write((u + "\r\n").getBytes("UTF-8"));
        if (u.startsWith("titan:") && tdata != null) { o.write(tdata); tdata = null; }
        o.flush();
        InputStream in = so.getInputStream();
        String hd = line(in);
        char st = hd.length() > 0 ? hd.charAt(0) : '?';
        String meta = hd.length() > 3 ? hd.substring(3).trim() : "";
        if (st == '6') {
            boolean has = false;
            try { has = ks().containsAlias("id:" + host); } catch (Exception e) { }
            if (!has) { so.close(); newId(host, u, meta); return null; }
        }
        if (st == '1') { so.close(); ask(meta, u, hd.startsWith("11"), true); return null; }
        if (st == '3') {
            if (redirs >= 3) return "Too many redirects";
            so.close();
            String nu = res(u, meta);
            fin[0] = nu;
            return fetch(nu, redirs + 1, fin);
        }
        if (st != '2') return "Gemini " + hd;
        byte[] b = readAll(in);
        so.close();
        boolean[] net = {false, false};
        java.util.HashMap<String, String> gs = meta.toLowerCase().startsWith("text/gemini") || meta.length() == 0 ? gemstyle(u, meta, net, b) : null;
        if (net[1]) fin[4] = meta;
        if (gs != null) { fin[2] = gs.get(nt ? "dark-back-color" : "light-back-color"); fin[3] = gs.get("line-spacing"); }
        return body(b, meta, u, false, fin, gs);
    }

    CharSequence body(byte[] b, String mime, String u, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) throws Exception {
        TL.set(new Object[]{b, mime});
        String m = mime.toLowerCase();
        if (m.length() == 0) m = "text/gemini";
        String cs = "UTF-8";
        int i = m.indexOf("charset=");
        if (i >= 0) { cs = m.substring(i + 8).split(";")[0].trim(); }
        if (m.startsWith("text/gemini")) return gem(new String(b, cs), u, spartan, fin, gs);
        if (m.startsWith("text/")) return mono(new String(b, cs));
        if (m.startsWith("image/")) { CharSequence p = pic(b); if (p != null) return p; }
        for (byte x : b) if (x == 0) return "(" + mime + ", " + b.length + " bytes — ⋯ > Save page to file)";
        return mono(new String(b, cs));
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

    // ANSI SGR colours: strip escape sequences, turn them into spans
    void ansi(SpannableStringBuilder sb, int st) {
        int fgc = -1, bgc = -1, from = st;
        boolean bold = false;
        for (int i = st; i < sb.length(); i++) {
            if (sb.charAt(i) != 27) continue;
            int j = i + 1;
            if (j < sb.length() && sb.charAt(j) == '[') {
                j++;
                while (j < sb.length() && sb.charAt(j) < '@') j++;
            }
            if (j >= sb.length()) { sb.delete(i, sb.length()); break; }
            String a = sb.subSequence(i + 1, j).toString();
            boolean m = sb.charAt(j) == 'm';
            sb.delete(i, j + 1);
            if (!m) { i--; continue; }
            if (i > from) {
                if (fgc >= 0) sb.setSpan(new ForegroundColorSpan(0xff000000 | fgc), from, i, 33);
                if (bgc >= 0) sb.setSpan(new BackgroundColorSpan(0xff000000 | bgc), from, i, 33);
                if (bold) sb.setSpan(new StyleSpan(Typeface.BOLD), from, i, 33);
            }
            from = i;
            String[] ps = a.length() > 1 ? a.substring(1).split(";") : new String[]{"0"};
            for (int k = 0; k < ps.length; k++) {
                int v;
                try { v = ps[k].length() == 0 ? 0 : Integer.parseInt(ps[k]); } catch (Exception e) { continue; }
                if (v == 0) { fgc = bgc = -1; bold = false; }
                else if (v == 1) bold = true;
                else if (v == 22) bold = false;
                else if (v >= 30 && v <= 37) fgc = B16[v - 30];
                else if (v >= 90 && v <= 97) fgc = B16[v - 82];
                else if (v >= 40 && v <= 47) bgc = B16[v - 40];
                else if (v >= 100 && v <= 107) bgc = B16[v - 92];
                else if (v == 39) fgc = -1;
                else if (v == 49) bgc = -1;
                else if ((v == 38 || v == 48) && k + 1 < ps.length) {
                    int c = -1;
                    try {
                        if (ps[k + 1].equals("5")) { c = x256(Integer.parseInt(ps[k + 2]) & 255); k += 2; }
                        else if (ps[k + 1].equals("2")) { c = (Integer.parseInt(ps[k + 2]) & 255) << 16 | (Integer.parseInt(ps[k + 3]) & 255) << 8 | (Integer.parseInt(ps[k + 4]) & 255); k += 4; }
                    } catch (Exception e) { k = ps.length; }
                    if (v == 38) fgc = c; else bgc = c;
                }
            }
            i--;
        }
        int e = sb.length();
        if (e > from) {
            if (fgc >= 0) sb.setSpan(new ForegroundColorSpan(0xff000000 | fgc), from, e, 33);
            if (bgc >= 0) sb.setSpan(new BackgroundColorSpan(0xff000000 | bgc), from, e, 33);
            if (bold) sb.setSpan(new StyleSpan(Typeface.BOLD), from, e, 33);
        }
    }

    void fit(SpannableStringBuilder sb, int st) {
        ansi(sb, st);
        int m = 0, c = 0;
        for (int i = st; i < sb.length(); i++) { if (sb.charAt(i) == '\n') c = 0; else if (++c > m) m = c; }
        float f = 0.96f * tw / (Math.min(Math.max(m, 30), 90) * mcw);
        f = Math.max(f, Math.min(0.9f, 0.45f + (sp.getInt("fs", 16) - 16) * 0.05f));
        span(sb, new TypefaceSpan("monospace"), st);
        span(sb, new RelativeSizeSpan(Math.min(0.9f, f)), st);
    }

    CharSequence mono(String s) {
        SpannableStringBuilder sb = new SpannableStringBuilder(s);
        fit(sb, 0);
        return sb;
    }

    void link(SpannableStringBuilder sb, String url, String label, String prompt) {
        int st = sb.length();
        sb.append(prompt != null ? "✎\uFE0E " : "→ ").append(label);
        span(sb, new L(this, url, prompt), st);
    }

    CharSequence gem(String s, String base, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        boolean pre = false;
        int ps = 0;
        for (String l : s.split("\n", -1)) {
            if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
            if (l.startsWith("```")) {
                if (pre) pre(sb, ps, gs); else ps = sb.length();
                pre = !pre;
                continue;
            }
            int st = sb.length();
            String tg = "";
            if (pre) sb.append(l);
            else if (l.startsWith("=>") || (spartan && l.startsWith("=:"))) {
                String r = l.substring(2).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String url = r.substring(0, sp), lab = r.substring(sp).trim();
                tg = "=>";
                if (url.length() > 0 && l.charAt(1) == ':') INP.put(res(base, url), lab.length() > 0 ? lab : "Input");
                if (url.length() > 0) link(sb, res(base, url), lab.length() > 0 ? lab : url, l.charAt(1) == ':' ? (lab.length() > 0 ? lab : "Input") : null);
            } else if (l.startsWith("#")) {
                int n = 0;
                while (n < l.length() && n < 3 && l.charAt(n) == '#') n++;
                String hd = l.substring(n).trim();
                tg = "###".substring(3 - n);
                if (fin != null && fin[1] == null && hd.length() > 0) fin[1] = hd;
                sb.append(hd);
                span(sb, new StyleSpan(Typeface.BOLD), st);
                if (n == 1) span(sb, new ForegroundColorSpan(ac), st);
                span(sb, new RelativeSizeSpan(n == 1 ? 1.6f : n == 2 ? 1.3f : 1.1f), st);
            } else if (l.startsWith("* ")) { sb.append("• ").append(l.substring(2)); tg = "*"; }
            else if (l.startsWith(">")) { tg = ">"; sb.append(l.substring(1).trim()); span(sb, new QuoteSpan(ac), st); span(sb, new StyleSpan(Typeface.ITALIC), st); }
            else sb.append(l);
            sb.append('\n');
            if (!pre) sty(sb, st, tg, gs);
        }
        if (pre) pre(sb, ps, gs);
        return sb;
    }

    void pre(SpannableStringBuilder sb, int ps, java.util.HashMap<String, String> gs) {
        fit(sb, ps);
        if (gs == null || !gs.containsKey(nt ? "dark-back-color" : "light-back-color")) span(sb, new BackgroundColorSpan(chip), ps);
    }

    void glink(SpannableStringBuilder sb, String url, String label) {
        int st = sb.length();
        sb.append(label);
        span(sb, new L(this, url, null), st);
    }

    CharSequence gophermenu(String s) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (String l : s.split("\n")) {
            if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
            if (l.equals(".") || l.length() == 0) continue;
            char t = l.charAt(0);
            String[] f = l.substring(1).split("\t", -1);
            String d = f[0];
            if (t == 'i' || t == '3' || f.length < 4) sb.append(t == '3' ? "⚠\uFE0E " : "  ").append(d);
            else {
                String sel = f[1], hst = f[2], prt = f[3].trim(), gp = f.length > 4 ? f[4].trim() : "";
                String base = "gopher://" + hst + (prt.equals("70") ? "" : ":" + prt) + "/" + t + enc(sel).replace("%2F", "/");
                String url = sel.startsWith("URL:") ? sel.substring(4) : t == '8' || t == 'T' ? "telnet://" + hst + ":" + prt
                    : base + (gp.equals("+") ? "%09%09+" : gp.equals("?") ? "%09%09%3F" : "");
                String g = sel.startsWith("URL:") || t == 'h' ? "↗\uFE0E" : t == '1' ? "▸" : t == '0' ? "≡" : t == '7' ? "⌕" : "gIp".indexOf(t) >= 0 ? "▣" : t == '8' || t == 'T' ? "⌨\uFE0E" : t == '+' ? "+" : "⬇\uFE0E";
                glink(sb, url, g + " " + d + (gp.equals("?") ? " ✎\uFE0E" : ""));
                if (gp.length() > 0) { sb.append("  "); glink(sb, base + "%09%09!", "ⓘ"); }
            }
            sb.append('\n');
        }
        fit(sb, 0);
        return sb;
    }

    // Gopher+ +ASK form
    void gform(final String blk, final String u) {
        runOnUiThread(new Runnable() { public void run() {
            LinearLayout l = new LinearLayout(M.this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setPadding(20 * dp, 0, 20 * dp, 0);
            final ArrayList<EditText> fs = new ArrayList<>();
            for (String x : blk.split("\n")) {
                if (x.startsWith("+")) break;
                x = x.trim();
                int c = x.indexOf(':');
                if (c < 0) continue;
                String kind = x.substring(0, c);
                String[] q = x.substring(c + 1).trim().split("\t");
                if (!kind.startsWith("Ask") && !kind.equals("Choose") && !kind.equals("Select")) continue;
                TextView pr = new TextView(M.this);
                pr.setText(q[0]);
                l.addView(pr);
                EditText e = new EditText(M.this);
                if (kind.equals("AskP")) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                if (q.length > 1) { e.setText(q[1]); if (kind.equals("Choose")) { StringBuilder h = new StringBuilder(); for (int i = 1; i < q.length; i++) h.append(i > 1 ? " / " : "").append(q[i]); pr.append("  (" + h + ")"); } }
                l.addView(e);
                fs.add(e);
            }
            new AlertDialog.Builder(M.this).setTitle("Gopher+ form").setView(l).setPositiveButton("Send", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    StringBuilder b = new StringBuilder();
                    for (EditText e : fs) b.append(e.getText().toString().replace("\n", " ")).append("\r\n");
                    gask = b.toString();
                    go(u);
                }
            }).setNegativeButton("Cancel", null).show();
        } });
    }

    CharSequence nexdir(String s, String base) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (String l : s.split("\n", -1)) {
            if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
            if (l.startsWith("=> ")) {
                String r = l.substring(3).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String url = r.substring(0, sp), lab = r.substring(sp).trim();
                link(sb, res(base, url), lab.length() > 0 ? lab : url, null);
            } else sb.append(l);
            sb.append('\n');
        }
        fit(sb, 0);
        return sb;
    }

    // ---- TOFU trust manager: accept, pin checked after handshake ----
    public void checkClientTrusted(X509Certificate[] c, String a) { }
    public void checkServerTrusted(X509Certificate[] c, String a) { }
    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
}
