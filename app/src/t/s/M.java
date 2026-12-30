package t.s;

import t.c.Net;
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

public class M extends U implements TextView.OnEditorActionListener, View.OnApplyWindowInsetsListener, View.OnTouchListener, View.OnLongClickListener, View.OnClickListener {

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
        // long-press back: this tab's history, newest first; tapping one jumps there from memory
        bk.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
            final ArrayList<String> h = cur.hist;
            final int n = h.size() - 1;
            if (n < 1) return true;
            String[] it = new String[n];
            for (int i = 0; i < n; i++) { String u = h.get(n - 1 - i); Object[] c = cur.pc.get(u); it[i] = c != null && c[3] != null ? c[3] + "\n" + u : u; }
            new AlertDialog.Builder(M.this).setItems(it, new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    keep(cur);
                    for (int i = 0; i <= w; i++) cur.fwd.add(h.remove(h.size() - 1));
                    String u = h.get(h.size() - 1);
                    if (!cached(cur, u)) { h.remove(h.size() - 1); cur.nav = true; go(u); }
                }
            }).show();
            return true;
        } });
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
        tv.setTypeface(face(sp.getInt("ff", 0)));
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
        // IRC: what you type here goes to the channel of the current tab
        in = new EditText(this);
        in.setSingleLine();
        in.setTextSize(15);
        in.setTextColor(fg);
        in.setHint("Message");
        in.setBackground(rnd(chip, 20));
        in.setPadding(14 * dp, 8 * dp, 14 * dp, 8 * dp);
        in.setImeOptions(EditorInfo.IME_ACTION_SEND);
        in.setOnEditorActionListener(this);
        in.setVisibility(View.GONE);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.setMargins(6 * dp, 4 * dp, 6 * dp, 6 * dp);
        l.addView(in, ip);
        setContentView(l);
        android.graphics.Paint mp = new android.graphics.Paint();
        mp.setTypeface(Typeface.MONOSPACE);
        mp.setTextSize(tv.getTextSize());
        mcw = mp.measureText("m");
        tw = getResources().getDisplayMetrics().widthPixels - 34 * dp;
        String[] saved = sp.getString("tabs", "").split("\n");
        Object kept = getLastNonConfigurationInstance();
        if (kept != null) for (Object o : (ArrayList<?>) kept) {
            // rendered pages belong to the old activity (colours, link targets): drop them, keep the history
            T t = (T) o;
            t.gen++; t.busy = false; t.to = false; t.nav = true; t.body = null; t.raw = null; t.lim = 0; t.pc.clear(); t.pk.clear();
            tabs.add(t);
        }
        else {
            String[] hs = sp.getString("tabh", "").split("\n", -1), fs = sp.getString("tabf", "").split("\n", -1);
            for (int i = 0; i < saved.length; i++) if (saved[i].indexOf(':') > 0) {
                T t = new T();
                t.url = saved[i];
                t.nav = true; // loading it again must not clear the forward list
                if (i < hs.length) for (String u : hs[i].split("\t")) if (u.length() > 0) t.hist.add(u);
                if (i < fs.length) for (String u : fs[i].split("\t")) if (u.length() > 0) t.fwd.add(u);
                tabs.add(t);
            }
        }
        Uri d = b == null ? getIntent().getData() : null;
        if (d != null) newTab(d.toString());
        else if (tabs.isEmpty()) newTab("about:home");
        else show(tabs.get(Math.min(sp.getInt("cur", 0), tabs.size() - 1)));
    }

    @Override
    public Object onRetainNonConfigurationInstance() { return new ArrayList<T>(tabs); }

    @Override
    protected void onResume() {
        super.onResume();
        if (tabs != null) for (T t : tabs) if (t.irc != null) t.irc.poke();
    }

    @Override
    protected void onPause() {
        super.onPause();
        StringBuilder s = new StringBuilder();
        StringBuilder h = new StringBuilder(), f = new StringBuilder();
        for (T t : tabs) if (t.url != null) {
            s.append(Net.clean(t.url)).append('\n');
            h.append(join(t.hist)).append('\n');
            f.append(join(t.fwd)).append('\n');
        }
        sp.edit().putString("tabh", h.toString()).putString("tabf", f.toString()).putString("tabs", s.toString()).putInt("cur", tabs.indexOf(cur)).apply();
    }

    // the newest 30 entries, on one line
    static String join(ArrayList<String> l) {
        StringBuilder b = new StringBuilder();
        for (String u : l.subList(Math.max(0, l.size() - 30), l.size())) b.append(Net.clean(u).replace('\t', ' ').replace('\n', ' ')).append('\t');
        return b.toString();
    }

    @Override
    public boolean onTouch(View v, MotionEvent e) { tx = e.getX(); ty = e.getY(); return false; }

    @Override
    public boolean onLongClick(View v) {
        if (v.getTag() instanceof T) { close((T) v.getTag()); return true; }
        if (!(tv.getText() instanceof Spanned)) return false;
        int o = tv.getOffsetForPosition(tx, ty);
        L[] s = ((Spanned) tv.getText()).getSpans(o, o, L.class);
        if (s.length == 0) return false;
        // long-press a link: see where it goes, then open, open in a new tab, copy or share
        final L l = s[0];
        new AlertDialog.Builder(this).setTitle(l.url).setItems(new String[]{"Open", "Open in new tab", "Copy link", "Share link"}, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) {
                if (w == 0) l.onClick(tv);
                else if (w == 1) newTab(l.url);
                else if (w == 2) ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("url", l.url));
                else startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, l.url), null));
            }
        }).show();
        return true;
    }

    public void onClick(View v) {
        Object tg = v.getTag();
        if (tg instanceof T) { sw((T) tg); return; }
        if ("@new".equals(tg)) { if (cur != null) cur.y = sv.getScrollY(); newTab(sp.getString("home", "about:home")); return; }
        if ("@menu".equals(tg)) { menu(); return; }
        if (pick(v)) return;
        if (cur == null || cur.url == null) return;
        if (v == bk) { if (cur.hist.size() > 1 || offHist()) onBackPressed(); }
        else if (v == fw) { if (!cur.fwd.isEmpty()) { keep(cur); String u = cur.fwd.remove(cur.fwd.size() - 1); if (cached(cur, u)) cur.hist.add(u); else { cur.nav = true; go(u); } } }
        else { if (has("bm", Net.clean(cur.url))) del("bm", Net.clean(cur.url)); else put("bm", Net.clean(cur.url), Net.SECRET.contains(cur.url) ? null : cur.ttl, 9999); upd(); }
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

    boolean offHist() { return cur.to && !cur.hist.isEmpty() && !cur.hist.get(cur.hist.size() - 1).equals(cur.url); }

    void upd() {
        if (cur == null) return;
        bk.setAlpha(cur.hist.size() > 1 || offHist() ? 1 : 0.3f);
        fw.setAlpha(cur.fwd.isEmpty() ? 0.3f : 1);
        st.setText(cur.url != null && has("bm", Net.clean(cur.url)) ? "★\uFE0E" : "☆\uFE0E");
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
        in.setVisibility(t.irc != null ? View.VISIBLE : View.GONE);
        if (t.body == null) { tv.setText(""); if (!t.busy) load(t, t.url, 0); else { bar.setText(t.url); pb.setVisibility(View.VISIBLE); strip(); } return; }
        bar.setText(t.url);
        sv.setBackgroundColor(t.pbg);
        tv.setLineSpacing(0, t.ls > 0 ? 1.15f * t.ls : 1.15f);
        if (t.lim < 12000) t.lim = 12000;
        if (t.irc != null) { t.lim = t.body.length(); sv.post(toEnd); }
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
            tag(c, t);
            if (t == cur) { final View cv = c; hs.post(new Runnable() { public void run() { hs.smoothScrollTo(Math.max(0, cv.getLeft() - 40 * dp), 0); } }); }
            c.setOnLongClickListener(this);
            add(c);
        }
        TextView p = new TextView(this);
        p.setText("＋");
        p.setTextSize(15);
        p.setTextColor(ac);
        p.setPadding(12 * dp, 4 * dp, 12 * dp, 4 * dp);
        tag(p, "@new");
        add(p);
        TextView g = new TextView(this);
        g.setText("⋯");
        g.setTextSize(15);
        g.setTextColor(ac);
        g.setPadding(8 * dp, 4 * dp, 12 * dp, 4 * dp);
        tag(g, "@menu");
        add(g);
    }

    // ---- lists in prefs: lines "url<TAB>title" ----
    boolean has(String k, String u) { for (String l : sp.getString(k, "").split("\n")) if (l.split("\t")[0].equals(u)) return true; return false; }

    void add(View c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, 6 * dp, 0);
        strip.addView(c, lp);
    }

    void close(T t) {
        if (t.irc != null) { t.irc.quit(null); t.irc = null; }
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
        if (askDl != null && askDl.isShowing()) askDl.dismiss();
        if (it.getData() != null) newTab(it.getData().toString());
    }

    @Override
    public boolean onEditorAction(TextView v, int a, KeyEvent e) {
        if (v == in) { if (cur.irc != null) cur.irc.say(in.getText().toString()); in.setText(""); return true; }
        String u = bar.getText().toString().trim();
        if (u.length() == 0) return true;
        if (u.indexOf("://") < 0 && !u.startsWith("about:") && !u.startsWith("mailto:")) u = "gemini://" + u;
        go(u);
        tv.requestFocus();
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(bar.getWindowToken(), 0);
        return true;
    }

    @Override
    public void onBackPressed() {
        ArrayList<String> h = cur.hist;
        int n = h.size();
        if (offHist()) {
            String last = h.get(n - 1);
            if (!cached(cur, last)) { h.remove(n - 1); cur.to = false; cur.nav = true; go(last); }
            return;
        }
        if (n < 2) { super.onBackPressed(); return; }
        keep(cur);
        cur.fwd.add(h.remove(n - 1));
        String u = h.get(n - 2);
        if (cached(cur, u)) return;
        h.remove(n - 2);
        cur.nav = true;
        go(u);
    }

    // pages already seen in a tab come back from memory: going back never re-sends a request (a ?query post stays posted once)
    void keep(T t) {
        if (t.url == null || t.body == null || t.to || t.busy || t.irc != null) return;
        if (t == cur) t.y = sv.getScrollY();
        if (t.pc.put(t.url, new Object[]{t.body, t.raw, t.mime, t.ttl, t.pbg, t.ls, t.y}) == null) t.pk.add(t.url);
        if (t.pk.size() > 24) t.pc.remove(t.pk.remove(0));
    }

    boolean cached(T t, String u) {
        Object[] c = t.pc.get(u);
        if (c == null) return false;
        t.gen++;
        t.busy = false;
        t.to = false;
        t.url = u;
        t.body = (CharSequence) c[0];
        t.raw = (byte[]) c[1];
        t.mime = (String) c[2];
        t.ttl = (String) c[3];
        t.pbg = (Integer) c[4];
        t.ls = (Float) c[5];
        t.y = (Integer) c[6];
        t.lim = 0;
        if (t == cur) show(t); else strip();
        return true;
    }

    void go(String u) { load(cur, u, 0); }

    /** an IRC channel lives in its tab: the page is the chat log, the box under it sends */
    final Runnable toEnd = new Runnable() { public void run() { sv.fullScroll(View.FOCUS_DOWN); } };

    void irc(final T t, String u) {
        t.gen++;
        t.busy = false;
        t.to = false;
        if (t.hist.isEmpty() || !t.hist.get(t.hist.size() - 1).equals(u)) t.hist.add(u);
        if (!t.nav) t.fwd.clear();
        t.nav = false;
        put("hi", u, null, 300);
        t.url = u;
        t.raw = null;
        t.mime = null;
        t.y = 0;
        t.lim = 0;
        t.pbg = col(null);
        t.ls = 0;
        final SpannableStringBuilder b = new SpannableStringBuilder();
        t.body = b;
        String n = sp.getString("nick", null);
        if (n == null) sp.edit().putString("nick", n = "tsubu" + (100 + new java.util.Random().nextInt(900))).apply();
        t.irc = new t.c.Irc(net, u, n) {
            protected void line(final String who, final String msg, final int k) {
                runOnUiThread(new Runnable() { public void run() {
                    SpannableStringBuilder s = new SpannableStringBuilder();
                    java.util.Calendar c = java.util.Calendar.getInstance();
                    s.append(String.format("%02d:%02d ", c.get(11), c.get(12)));
                    s.setSpan(new ForegroundColorSpan(fg & 0x88ffffff), 0, s.length(), 33);
                    int a = s.length();
                    if (who == null) { s.append(msg); s.setSpan(new ForegroundColorSpan(fg & 0x99ffffff), a, s.length(), 33); s.setSpan(new StyleSpan(2), a, s.length(), 33); }
                    else {
                        s.append(k == 3 ? "* " + who + " " : who + "  ");
                        s.setSpan(new ForegroundColorSpan(k == 2 ? fg : ac), a, s.length(), 33);
                        s.setSpan(new StyleSpan(1), a, s.length(), 33);
                        s.append(msg);
                        if (k == 4) s.setSpan(new BackgroundColorSpan(ac & 0x33ffffff), a, s.length(), 33);
                    }
                    s.append('\n');
                    if (b.length() > 200000) b.delete(0, b.length() - 150000);
                    b.append(s);
                    if (t != cur || t.body != b) return;
                    boolean end = sv.getScrollY() + sv.getHeight() + 80 * dp >= tv.getHeight();
                    tv.append(s);
                    t.lim = b.length();
                    if (end) sv.post(toEnd);
                } });
            }
        };
        t.ttl = t.irc.chan != null ? t.irc.chan : t.irc.host;
        if (t == cur) show(t); else strip();
        t.irc.start();
    }

    /** a stream still coming in: show what is here, stick to the bottom; stop once the tab is left or reloaded */
    boolean part(byte[] b, final String m, final String u, boolean s) {
        Object[] v = LV.get();
        if (v == null) return true;
        final T t = (T) v[0];
        final int g = (Integer) v[1];
        if (g != t.gen || t != cur) return false;
        if (b == null) return true;
        final CharSequence r;
        try { r = body(b, m, u, s, new String[5], null); } catch (Exception e) { return true; }
        runOnUiThread(new Runnable() { public void run() {
            if (g != t.gen) return;
            boolean end = t.busy || sv.getScrollY() + sv.getHeight() + 80 * dp >= tv.getHeight();
            t.busy = false;
            t.url = u;
            t.body = r;
            t.lim = r.length();
            t.y = sv.getScrollY();
            if (t == cur) { show(t); pb.setVisibility(View.VISIBLE); if (end) sv.post(toEnd); }
        } });
        return true;
    }

    void load(final T t, final String u, final int redirs) {
        keep(t);
        if (t.irc != null) { t.irc.quit(null); t.irc = null; if (t == cur) in.setVisibility(View.GONE); }
        if (u.startsWith("irc://") || u.startsWith("ircs://")) { irc(t, u); return; }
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
                LV.set(new Object[]{t, g});
                try { r = fetch(u, redirs, fin); } catch (Throwable x) { r = "Error: " + x; }
                final Object[] rw = TL.get();
                final CharSequence rr = r;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (g != t.gen) return;
                        t.busy = false;
                        if (rr == null) { t.nav = false; if (t.body != null) t.url = prev; if (t == cur) { if (t.body != null) show(t); else { pb.setVisibility(View.INVISIBLE); bar.setText(t.url); } } return; }
                        t.to = false;
                        String f = fin[0];
                        if (t.hist.isEmpty() || !t.hist.get(t.hist.size() - 1).equals(f)) t.hist.add(f);
                        if (!t.nav) t.fwd.clear();
                        t.nav = false;
                        if (!f.startsWith("about:") && !Net.SECRET.contains(f)) put("hi", f, fin[1], 300);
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
        // nothing after 1 s: blank page; nothing after 5 s: give up and show the timeout page
        tv.postDelayed(new Runnable() { public void run() { if (g == t.gen && t.busy && t == cur) tv.setText(""); } }, 1000);
        tv.postDelayed(new Runnable() {
            public void run() {
                if (g != t.gen || !t.busy) return;
                // an answer that turns up later still replaces this page (same gen)
                t.busy = false;
                t.to = true;
                t.nav = false;
                t.url = u;
                t.raw = null;
                t.mime = null;
                t.body = gem(timedOut(u), u, false, new String[5], null);
                t.y = 0;
                t.lim = 0;
                t.pbg = col(null);
                t.ls = 0;
                t.ttl = "Timed out";
                if (t == cur) show(t); else strip();
            }
        }, 5000);
    }
}
