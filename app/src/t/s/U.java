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

abstract class U extends R {

    // ---- menu ----
    void menu() {
        final String u = cur.url, ti = cur.ttl;
        final boolean bm = has("bm", Net.clean(u)), sb = has("sub", Net.clean(u)), gm = u.startsWith("gemini:");
        String[] it = {"Reload", "Bookmarks", "History", sb ? "Unsubscribe" : "Subscribe to this page", "Feeds", "Find in page", "Upload here (Titan)", "Send Misfin mail", "Save page to file", "Share link", "Set as home page", "Settings"};
        if (t.c.V.TR) { it = java.util.Arrays.copyOf(it, 13); it[12] = "Translate page"; }
        new AlertDialog.Builder(this).setItems(it, new D(this, 1, u, ti, sb, gm)).show();
    }

    /** the translator settings: the chosen preset, with whatever fields the user filled in (unless only the preset is wanted) */
    t.c.Tr.Cfg trc(boolean preset) {
        String lg = sp.getString("trl", "");
        t.c.Tr.Cfg c = t.c.Tr.preset(new String[]{"google", "deepl", "libre"}[sp.getInt("trp", 0) % 3], lg.length() > 0 ? lg : t.c.Util.langs().split(",")[0]);
        if (preset) return c;
        String v;
        if ((v = sp.getString("tru", "")).length() > 0) c.url = v;
        if ((v = sp.getString("trh", "")).length() > 0) c.headers = v;
        if ((v = sp.getString("trb", "")).length() > 0) c.body = v;
        if ((v = sp.getString("trr", "")).length() > 0) c.regex = v;
        return c;
    }

    CharSequence rn(String s, boolean gp, boolean nx, boolean gm, T ta) throws Exception {
        return gp ? gophermenu(s) : nx ? nexdir(s, ta.url) : body(s.getBytes("UTF-8"), gm ? "text/gemini" : "text/plain", ta.url, false, new String[]{ta.url, null, null, null, null}, null);
    }

    /** show a (partly) translated page in place, keeping the scroll position; busy: more batches to come */
    void put(final int g, final T ta, final CharSequence b, final boolean busy) {
        runOnUiThread(new Runnable() { public void run() {
            if (!busy) pb.setVisibility(View.INVISIBLE);
            if (g != ta.gen || b == null) return;
            if (ta == cur) ta.y = sv.getScrollY();
            int l = ta.lim;
            ta.body = b;
            ta.lim = l;
            if (ta == cur) { show(ta); if (busy) pb.setVisibility(View.VISIBLE); }
        } });
    }

    /** tsubu+: translate this page through the configured service (sends the page's text there) and show it in place */
    void tr() {
        final T ta = cur;
        final byte[] raw = ta.raw;
        final String m = ta.mime == null ? "" : ta.mime.toLowerCase();
        final boolean gp = m.equals("application/gopher-menu"), nx = m.equals("text/x-nex-dir");
        if (raw == null || !(gp || m.length() == 0 || m.startsWith("text/"))) { new AlertDialog.Builder(this).setMessage("Nothing to translate on this page.").show(); return; }
        final t.c.Tr.Cfg c = trc(false);
        final int g = ta.gen;
        pb.setVisibility(View.VISIBLE);
        new Thread() { public void run() {
            String err = null;
            CharSequence b = null;
            try {
                String s = new String(raw, "UTF-8");
                final boolean gm = m.length() == 0 || m.startsWith("text/gemini");
                t.c.Tr.P p = new t.c.Tr.P() { public void on(String pg) throws Exception { if (g != ta.gen) throw new InterruptedException(); put(g, ta, rn(pg, gp, nx, gm, ta), true); } };
                b = rn(gp ? t.c.Tr.translateGopher(s, c, p) : gm || nx ? t.c.Tr.translateGem(s, c, p) : t.c.Tr.translateLines(s, c, p), gp, nx, gm, ta);
            } catch (Exception e) { err = "Translation failed: " + e.getMessage(); }
            final String er = err;
            if (er != null && g == ta.gen) runOnUiThread(new Runnable() { public void run() { pb.setVisibility(View.INVISIBLE); new AlertDialog.Builder(U.this).setMessage(er).show(); } });
            else if (er == null) put(g, ta, b, false);
            else put(g, ta, null, false);
        } }.start();
    }

    static Typeface face(int i) { return i == 1 ? Typeface.SERIF : i == 2 ? Typeface.MONOSPACE : Typeface.DEFAULT; }

    // ---- find in page ----
    void find() {
        final EditText e = new EditText(this);
        e.setSingleLine();
        e.setText(fq);
        final AlertDialog d = new AlertDialog.Builder(this).setView(e).setPositiveButton("Next", null).setNegativeButton("Close", null).create();
        d.getWindow().setGravity(android.view.Gravity.BOTTOM);
        d.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new D(this, 2, e, d));
    }

    // ---- titan upload (text) ----
    void titan(String u) { runOnUiThread(new D(this, 30, u)); }

    void titanUi(String u) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(20 * dp, 0, 20 * dp, 0);
        EditText tx = new EditText(this);
        tx.setHint("text/plain content");
        tx.setMinLines(5);
        tx.setGravity(android.view.Gravity.TOP);
        EditText tk = new EditText(this);
        tk.setSingleLine();
        tk.setHint("token (optional)");
        l.addView(tx);
        l.addView(tk);
        int q = u.indexOf(';');
        String base = q < 0 ? u : u.substring(0, q);
        new AlertDialog.Builder(this).setTitle(base).setView(l).setPositiveButton("Upload", new D(this, 3, tx, tk, base)).setNegativeButton("Cancel", null).show();
    }

    // ---- client certificates (identities) in AndroidKeyStore ----
    void newId(String host, String u, String meta) { runOnUiThread(new D(this, 40, host, u, meta)); }

    void newIdUi(String host, String u, String meta) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setHint("name (CN)");
        new AlertDialog.Builder(this).setTitle("Certificate requested").setMessage(meta + "\n\nCreate an identity for " + host + "?").setView(e)
            .setPositiveButton("Create", new D(this, 4, e, host, u)).setNegativeButton("Cancel", null).show();
    }

    void createId(EditText e, String host, String u) {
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

    void ids() {
        final ArrayList<String> a = new ArrayList<>();
        try { for (java.util.Enumeration<String> e = ks().aliases(); e.hasMoreElements(); ) { String x = e.nextElement(); if (x.startsWith("id:")) a.add(x.substring(3)); } } catch (Exception e) { }
        final String[] it = a.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(it.length == 0 ? "No identities yet" : "Tap to delete an identity").setItems(it, new D(this, 5, (Object) it)).setNegativeButton("Close", null).show();
    }

    void confirm(String msg, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", new D(this, 7, yes)).setNegativeButton("Cancel", null).show();
    }

    void img(final L l) {
        final T t = cur;
        new Thread() { public void run() {
            CharSequence p = null;
            try { byte[] b = raw(l.url); if (b != null) p = pic(b, tw); } catch (Throwable e) { }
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
            if (rq == 3) { InputStream i = getContentResolver().openInputStream(d.getData()); net.tdata = readAll(i); i.close(); go(pu); }
            if (rq == 2) { InputStream i = getContentResolver().openInputStream(d.getData()); final String pem = new String(readAll(i), "US-ASCII"); i.close(); importPem(pem); }
        } catch (Exception e) { tv.setText("Error: " + e); }
    }

    void importPem(String pem) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setText("misfin");
        new AlertDialog.Builder(this).setTitle("Import identity").setMessage("Use it for which host? (\"misfin\" = sender for Misfin mail)").setView(e)
            .setPositiveButton("Import", new D(this, 8, e, pem)).setNegativeButton("Cancel", null).show();
    }

    void importNow(String al, String pem) {
                    try {
                        X509Certificate c = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(pem(pem, "CERTIFICATE")));
                        String alg = c.getPublicKey().getAlgorithm();
                        byte[] k = pem(pem, "PRIVATE KEY"), r = pem(pem, "RSA PRIVATE KEY"), ec = pem(pem, "EC PRIVATE KEY");
                        if (k == null && r != null) k = der(0x30, hx("020100300d06092a864886f70d0101010500"), der(4, r));
                        if (k == null && ec != null) k = der(0x30, hx("020100301306072a8648ce3d020106082a8648ce3d030107"), der(4, ec));
                        java.security.PrivateKey pk = java.security.KeyFactory.getInstance(alg).generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(k));
                        ks().setEntry(al, new java.security.KeyStore.PrivateKeyEntry(pk, new java.security.cert.Certificate[]{c}),
                            new android.security.keystore.KeyProtection.Builder(alg.equals("RSA") ? 7 : 4) // RSA: sign + raw decrypt, which TLS 1.3 PSS uses
                                .setDigests("NONE", "SHA-256", "SHA-384", "SHA-512").setSignaturePaddings("PKCS1", "PSS")
                                .setEncryptionPaddings("NoPadding").setRandomizedEncryptionRequired(false).build());
                        tv.setText("Imported identity: " + c.getSubjectX500Principal().getName());
                    } catch (Exception x) { tv.setText("Import failed: " + x); }
    }

    void settings() {
        final android.content.SharedPreferences.Editor ed = sp.edit();
        final String before = look();
        final android.app.Dialog dl = new android.app.Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        int sbh = getResources().getIdentifier("status_bar_height", "dimen", "android");
        root.setPadding(0, sbh > 0 ? getResources().getDimensionPixelSize(sbh) : 24 * dp, 0, 0);
        root.setOnApplyWindowInsetsListener((View.OnApplyWindowInsetsListener) this);
        LinearLayout hd = new LinearLayout(this);
        hd.setGravity(android.view.Gravity.CENTER_VERTICAL);
        hd.setPadding(4 * dp, 8 * dp, 0, 8 * dp);
        TextView x = new TextView(this);
        x.setText("‹");
        x.setTextSize(26);
        x.setTextColor(ac);
        x.setGravity(android.view.Gravity.CENTER);
        tag(x, "@x");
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
        sed = ed;
        sdl = dl;
        sec(l, "DISPLAY");
        final TextView fl = lab(l, "Font size: " + sp.getInt("fs", 16));
        final TextView pv = spv = new TextView(this);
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
        pv.setTypeface(face(sp.getInt("ff", 0)));
        l.addView(pv);
        choose(l, "Font", "ff", "Default", "Serif", "Mono");
        choose(l, "Theme", "th", "Auto", "Light", "Dark");
        choose(l, "Accent colour", "ac", "●", "●", "●", "●", "●");
        final android.widget.CheckBox gs = new android.widget.CheckBox(this);
        gs.setText("Use Gemstyle (capsule colours & fonts)");
        gs.setTextColor(fg);
        gs.setChecked(sp.getBoolean("gs", true));
        l.addView(gs);
        choose(l, "Fetch Gemstyle", "gsm", "Only when declared", "Also look for it");
        // tsubu+: the translator (a preset, or your own request template; empty fields keep the preset's)
        final EditText[] tf = new EditText[5];
        if (t.c.V.TR) {
            sec(l, "TRANSLATION");
            choose(l, "Service", "trp", "Google", "DeepL", "LibreTranslate");
            t.c.Tr.Cfg pc = trc(true);
            String[] k = {"trl", "tru", "trh", "trb", "trr"}, hn = {"Language (" + pc.lang + ")", "URL", "Headers, one per line", "Body (empty: GET)", "Answer regex"}, hv = {pc.lang, pc.url, pc.headers, pc.body, pc.regex};
            for (int i = 0; i < 5; i++) {
                lab(l, hn[i]);
                EditText e = tf[i] = new EditText(this);
                e.setTextColor(fg);
                e.setTextSize(13);
                e.setHint(hv[i]);
                e.setText(sp.getString(k[i], ""));
                if (i == 0) e.setSingleLine();
                l.addView(e);
            }
        }
        sec(l, "HOME PAGE");
        final EditText hp = new EditText(this);
        hp.setSingleLine();
        hp.setTextColor(fg);
        hp.setText(sp.getString("home", "about:home"));
        hp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        l.addView(hp);
        sec(l, "CERTIFICATES & IDENTITIES");
        act(l, "Known server certificates (TOFU)…", "@pins");
        act(l, "Client identities…", "@ids");
        act(l, "Import identity (PEM)…", "@pem");
        sec(l, "DATA");
        act(l, "Bookmarks", "@bm");
        act(l, "Clear history", "@hi");
        sec(l, "ABOUT");
        String vn = "";
        try { vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { }
        lab(l, "tsubu " + vn + " — smolnet in a grain.\ngemini · kepler · mercury · scroll · gopher(+) · spartan · nex · finger · guppy · misfin · titan · text · irc · dict" + (t.c.V.NEWS ? " · nntp" : ""));
        l.setFocusableInTouchMode(true);
        l.requestFocus();
        dl.setContentView(root);
        dl.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dl.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                String h = hp.getText().toString().trim();
                if (t.c.V.TR) { String[] k = {"trl", "tru", "trh", "trb", "trr"}; for (int i = 0; i < 5; i++) ed.putString(k[i], tf[i].getText().toString().trim()); }
                ed.putBoolean("gs", gs.isChecked()).putString("home", h.length() > 0 ? h : "about:home").commit();
                if (look().equals(before)) return;
                Net.SC.clear();
                recreate();
            }
        });
        dl.show();
    }

    // settings: every button goes to the activity's onClick, the tag says which
    android.content.SharedPreferences.Editor sed;
    android.app.Dialog sdl;
    TextView spv;

    void choose(LinearLayout l, String title, String key, String... names) {
        lab(l, title);
        LinearLayout r = new LinearLayout(this);
        l.addView(r);
        for (int i = 0; i < names.length; i++) {
            TextView c = opt(r, names[i], sp.getInt(key, 0) == i);
            if (key.equals("ac")) c.setTextColor(nt ? AN[i] : AD[i]);
            tag(c, key + i);
        }
    }

    /** a settings button was pressed: true when it was one */
    boolean pick(View v) {
        if (!(v.getTag() instanceof String)) return false;
        String t = (String) v.getTag();
        if (t.equals("@x")) sdl.dismiss();
        else if (t.equals("@pins")) pins();
        else if (t.equals("@ids")) ids();
        else if (t.equals("@pem")) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2);
        else if (t.equals("@bm")) { sdl.dismiss(); go("about:bookmarks"); }
        else if (t.equals("@hi")) { sp.edit().remove("hi").apply(); ((TextView) v).setText("History cleared ✓"); }
        else {
            int n = t.length() - 1, k = t.charAt(n) - '0';
            String key = t.substring(0, n);
            sed.putInt(key, k);
            if (key.equals("ff")) spv.setTypeface(face(k));
            android.view.ViewGroup r = (android.view.ViewGroup) v.getParent();
            for (int j = 0; j < r.getChildCount(); j++) {
                TextView c = (TextView) r.getChildAt(j);
                if (key.equals("ac")) c.setBackground(rnd(j == k ? fg : chip, 14));
                else { c.setTextColor(j == k ? bg : fg); c.setBackground(rnd(j == k ? ac : chip, 14)); }
            }
        }
        return true;
    }

    String look() { return sp.getInt("ff", 0) + " " + sp.getInt("fs", 16) + " " + sp.getInt("th", 0) + " " + sp.getInt("ac", 0) + " " + sp.getBoolean("gs", true) + " " + sp.getInt("gsm", 0); }

    void pins() {
        final ArrayList<String> k = new ArrayList<>();
        for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet())
            if (e.getKey().indexOf(':') > 0 && e.getValue() instanceof String && ((String) e.getValue()).length() == 64) k.add(e.getKey());
        java.util.Collections.sort(k);
        final String[] a = k.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Tap to forget a certificate").setItems(a, new D(this, 10, (Object) a)).setNeutralButton("Forget all", new D(this, 11, (Object) a)).setNegativeButton("Close", null).show();
    }

    AlertDialog askDl;

    void ask(String prompt, String base, boolean secret, boolean spartan) { runOnUiThread(new D(this, 120, prompt, base, secret, spartan)); }

    void askUi(String prompt, String base, boolean secret, boolean spartan) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setImeOptions(EditorInfo.IME_ACTION_GO);
        if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog[] dl = {null};
        D ok = new D(this, 12, dl, cur, e, base, secret, spartan);
        e.setOnEditorActionListener(ok);
        AlertDialog.Builder ab = new AlertDialog.Builder(this).setMessage(prompt).setView(e).setPositiveButton("OK", ok).setNegativeButton("Cancel", null);
        // Spartan can send a whole file as the data block
        if (base.startsWith("spartan:")) ab.setNeutralButton("File\u2026", new D(this, 14, base));
        dl[0] = ab.create();
        dl[0].getWindow().setSoftInputMode(5);
        askDl = dl[0];
        dl[0].show();
        e.requestFocus();
    }

    void answer(AlertDialog dl, T at, EditText e, String base, boolean secret, boolean spartan) {
        dl.dismiss();
        // the prompt belongs to the tab that asked; answer there even if another tab is in front
        if (at != cur && tabs.contains(at)) show(at);
        String q = enc(e.getText().toString());
        int i = base.indexOf('?');
        String b = i < 0 ? base : base.substring(0, i);
        int k = b.indexOf("%09");
        if (!spartan && b.startsWith("gopher") && k > 0) b = b.substring(0, k);
        String to = !spartan && b.startsWith("gopher") ? b + "%09" + q : b + "?" + q;
        if (secret) Net.SECRET.add(to);
        go(to);
    }

    // Gopher+ +ASK form
    void gform(String blk, String u) { runOnUiThread(new D(this, 130, blk, u)); }

    void gformUi(String blk, String u) {
        LinearLayout l = new LinearLayout(this);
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
            TextView pr = new TextView(this);
            pr.setText(q[0]);
            l.addView(pr);
            EditText e = new EditText(this);
            if (kind.equals("AskP")) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            if (q.length > 1) { e.setText(q[1]); if (kind.equals("Choose")) { StringBuilder h = new StringBuilder(); for (int i = 1; i < q.length; i++) h.append(i > 1 ? " / " : "").append(q[i]); pr.append("  (" + h + ")"); } }
            l.addView(e);
            fs.add(e);
        }
        new AlertDialog.Builder(this).setTitle("Gopher+ form").setView(l).setPositiveButton("Send", new D(this, 13, fs, u)).setNegativeButton("Cancel", null).show();
    }

    @SuppressWarnings("unchecked")
    void dlg(int k, Object[] a, int w) {
        switch (k) {
            case 1: {
                String u = (String) a[0], ti = (String) a[1];
                boolean sb = (Boolean) a[2], gm = (Boolean) a[3];
                switch (w - 1) {
                    case -1: cur.nav = true; cur.pc.remove(u); go(u); break;
                    case 0: newTab("about:bookmarks"); break;
                    case 1: newTab("about:history"); break;
                    case 2: if (sb) del("sub", Net.clean(u)); else put("sub", Net.clean(u), Net.SECRET.contains(u) ? null : ti, 9999); break;
                    case 3: newTab("about:feeds"); break;
                    case 4: find(); break;
                    case 5: if (gm) titan("titan" + u.substring(6)); break;
                    case 6: go("misfin://"); break;
                    case 7: save(); break;
                    case 8: startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u), null)); break;
                    case 9: sp.edit().putString("home", Net.clean(u)).apply(); break;
                    case 11: if (t.c.V.TR) tr(); break;
                    default: settings();
                }
                return;
            }
            case 2: {
                EditText e = (EditText) a[0];
                AlertDialog d = (AlertDialog) a[1];
                String q = low(e.getText().toString());
                if (q.length() == 0 || !(cur.body instanceof android.text.Spannable)) return;
                if (!q.equals(fq)) fi = -1;
                fq = q;
                String t = low(cur.body.toString());
                int i = t.indexOf(q, fi + 1);
                if (i < 0) i = t.indexOf(q);
                if (i < 0) { d.setTitle("Not found"); return; }
                d.setTitle(null);
                fi = i;
                ((android.text.Spannable) cur.body).setSpan(hl, i, i + q.length(), 33);
                tv.setText(cur.body);
                cur.lim = cur.body.length();
                final int o = i;
                tv.post(new Runnable() { public void run() { if (tv.getLayout() != null) sv.smoothScrollTo(0, Math.max(0, tv.getLayout().getLineTop(tv.getLayout().getLineForOffset(o)) - 80 * dp)); } });
                return;
            }
            case 3: try {
                EditText tx = (EditText) a[0], tk = (EditText) a[1];
                net.tdata = tx.getText().toString().getBytes("UTF-8");
                String t = tk.getText().toString().trim();
                go(a[2] + ";mime=text/plain;size=" + net.tdata.length + (t.length() > 0 ? ";token=" + enc(t) : ""));
            } catch (Exception e) { } return;
            case 30: titanUi((String) a[0]); return;
            case 4: createId((EditText) a[0], (String) a[1], (String) a[2]); return;
            case 40: newIdUi((String) a[0], (String) a[1], (String) a[2]); return;
            case 5: { String[] it = (String[]) a[0]; confirm("Delete the identity for " + it[w] + "? The key cannot be recovered.", new D(this, 6, it[w])); return; }
            case 6: try { ks().deleteEntry("id:" + a[0]); } catch (Exception e) { } return;
            case 7: ((Runnable) a[0]).run(); return;
            case 8: {
                String al = "id:" + ((EditText) a[0]).getText().toString().trim();
                D now = new D(this, 9, al, a[1]);
                boolean has = false;
                try { has = ks().containsAlias(al); } catch (Exception x) { }
                if (has) confirm("Replace the existing identity? The old key cannot be recovered.", now);
                else now.run();
                return;
            }
            case 9: importNow((String) a[0], (String) a[1]); return;
            case 10: sp.edit().remove(((String[]) a[0])[w]).apply(); return;
            case 11: { android.content.SharedPreferences.Editor e = sp.edit(); for (String x : (String[]) a[0]) e.remove(x); e.apply(); return; }
            case 12: answer(((AlertDialog[]) a[0])[0], (T) a[1], (EditText) a[2], (String) a[3], (Boolean) a[4], (Boolean) a[5]); return;
            case 120: askUi((String) a[0], (String) a[1], (Boolean) a[2], (Boolean) a[3]); return;
            case 13: {
                StringBuilder b = new StringBuilder();
                for (EditText e : (ArrayList<EditText>) a[0]) b.append(e.getText().toString().replace("\n", " ")).append("\r\n");
                net.gask = b.toString();
                go((String) a[1]);
                return;
            }
            case 130: gformUi((String) a[0], (String) a[1]); return;
            case 14: pu = ((String) a[0]).replaceFirst("\\?.*", ""); startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 3); return;
        }
        super.dlg(k, a, w);
    }
}
