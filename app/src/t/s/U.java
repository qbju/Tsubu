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
        final String[] it = {"Reload", "Bookmarks", "History", sb ? "Unsubscribe" : "Subscribe to this page", "Feeds", "Find in page", "Upload here (Titan)", "Send Misfin mail", "Save page to file", "Share link", "Set as home page", "Settings"};
        new AlertDialog.Builder(this).setItems(it, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) {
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
                    default: settings();
                }
            }
        }).show();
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
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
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
            }
        });
    }

    // ---- titan upload (text) ----
    void titan(final String u) {
        runOnUiThread(new Runnable() { public void run() {
            LinearLayout l = new LinearLayout(U.this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setPadding(20 * dp, 0, 20 * dp, 0);
            final EditText tx = new EditText(U.this);
            tx.setHint("text/plain content");
            tx.setMinLines(5);
            tx.setGravity(android.view.Gravity.TOP);
            final EditText tk = new EditText(U.this);
            tk.setSingleLine();
            tk.setHint("token (optional)");
            l.addView(tx);
            l.addView(tk);
            int q = u.indexOf(';');
            final String base = q < 0 ? u : u.substring(0, q);
            new AlertDialog.Builder(U.this).setTitle(base).setView(l).setPositiveButton("Upload", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    try {
                        net.tdata = tx.getText().toString().getBytes("UTF-8");
                        String t = tk.getText().toString().trim();
                        go(base + ";mime=text/plain;size=" + net.tdata.length + (t.length() > 0 ? ";token=" + enc(t) : ""));
                    } catch (Exception e) { }
                }
            }).setNegativeButton("Cancel", null).show();
        } });
    }

    // ---- client certificates (identities) in AndroidKeyStore ----
    void newId(final String host, final String u, final String meta) {
        runOnUiThread(new Runnable() { public void run() {
            final EditText e = new EditText(U.this);
            e.setSingleLine();
            e.setHint("name (CN)");
            new AlertDialog.Builder(U.this).setTitle("Certificate requested").setMessage(meta + "\n\nCreate an identity for " + host + "?").setView(e)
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
            public void onClick(android.content.DialogInterface d, final int w) {
                confirm("Delete the identity for " + it[w] + "? The key cannot be recovered.", new Runnable() { public void run() { try { ks().deleteEntry("id:" + it[w]); } catch (Exception e) { } } });
            }
        }).setNegativeButton("Close", null).show();
    }

    void confirm(String msg, final Runnable yes) {
        new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { yes.run(); }
        }).setNegativeButton("Cancel", null).show();
    }

    void img(final L l) {
        final T t = cur;
        new Thread() { public void run() {
            CharSequence p = null;
            try { byte[] b = raw(l.url); if (b != null) p = pic(b); } catch (Throwable e) { }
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
            if (rq == 2) { InputStream i = getContentResolver().openInputStream(d.getData()); final String pem = new String(readAll(i), "US-ASCII"); i.close(); importPem(pem); }
        } catch (Exception e) { tv.setText("Error: " + e); }
    }

    void importPem(final String pem) {
        final EditText e = new EditText(this);
        e.setSingleLine();
        e.setText("misfin");
        new AlertDialog.Builder(this).setTitle("Import identity").setMessage("Use it for which host? (\"misfin\" = sender for Misfin mail)").setView(e)
            .setPositiveButton("Import", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    final String al = "id:" + e.getText().toString().trim();
                    final Runnable doImport = new Runnable() { public void run() {
                    try {
                        X509Certificate c = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(pemBlock(pem, "CERTIFICATE")));
                        String alg = c.getPublicKey().getAlgorithm();
                        byte[] k = pemBlock(pem, "PRIVATE KEY"), r = pemBlock(pem, "RSA PRIVATE KEY"), ec = pemBlock(pem, "EC PRIVATE KEY");
                        if (k == null && r != null) k = der(0x30, hx("020100300d06092a864886f70d0101010500"), der(4, r));
                        if (k == null && ec != null) k = der(0x30, hx("020100301306072a8648ce3d020106082a8648ce3d030107"), der(4, ec));
                        java.security.PrivateKey pk = java.security.KeyFactory.getInstance(alg).generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(k));
                        ks().setEntry(al, new java.security.KeyStore.PrivateKeyEntry(pk, new java.security.cert.Certificate[]{c}),
                            new android.security.keystore.KeyProtection.Builder(android.security.keystore.KeyProperties.PURPOSE_SIGN)
                                .setDigests("NONE", "SHA-256", "SHA-384", "SHA-512").setSignaturePaddings("PKCS1").build());
                        tv.setText("Imported identity: " + c.getSubjectX500Principal().getName());
                    } catch (Exception x) { tv.setText("Import failed: " + x); }
                    } };
                    boolean has = false;
                    try { has = ks().containsAlias(al); } catch (Exception x) { }
                    if (has) confirm("Replace the existing identity? The old key cannot be recovered.", doImport);
                    else doImport.run();
                }
            }).setNegativeButton("Cancel", null).show();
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
        lab(l, "Font");
        final LinearLayout r0 = new LinearLayout(this);
        l.addView(r0);
        pv.setTypeface(face(sp.getInt("ff", 0)));
        String[] ffn = {"Default", "Serif", "Mono"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            opt(r0, ffn[i], sp.getInt("ff", 0) == i).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                ed.putInt("ff", k);
                pv.setTypeface(face(k));
                for (int j = 0; j < 3; j++) { TextView c = (TextView) r0.getChildAt(j); c.setTextColor(j == k ? bg : fg); c.setBackground(rnd(j == k ? ac : chip, 14)); }
            } });
        }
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
        lab(l, "tsubu " + vn + " — smolnet in a grain.\ngemini · gopher(+) · spartan · nex · finger · guppy · misfin · titan · irc · dict · nntp");
        l.setFocusableInTouchMode(true);
        l.requestFocus();
        dl.setContentView(root);
        dl.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dl.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                String h = hp.getText().toString().trim();
                ed.putBoolean("gs", gs.isChecked()).putString("home", h.length() > 0 ? h : "about:home").commit();
                if (look().equals(before)) return;
                Net.SC.clear();
                recreate();
            }
        });
        dl.show();
    }

    String look() { return sp.getInt("ff", 0) + " " + sp.getInt("fs", 16) + " " + sp.getInt("th", 0) + " " + sp.getInt("ac", 0) + " " + sp.getBoolean("gs", true) + " " + sp.getInt("gsm", 0); }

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

    AlertDialog askDl;

    void ask(final String prompt, final String base, final boolean secret, final boolean spartan) {
        runOnUiThread(new Runnable() {
            public void run() {
                final T at = cur;
                final EditText e = new EditText(U.this);
                e.setSingleLine();
                e.setImeOptions(EditorInfo.IME_ACTION_GO);
                if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                final AlertDialog[] dl = {null};
                final Runnable ok = new Runnable() {
                    public void run() {
                        dl[0].dismiss();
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
                };
                e.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                    public boolean onEditorAction(TextView v, int a, KeyEvent k) { ok.run(); return true; }
                });
                dl[0] = new AlertDialog.Builder(U.this).setMessage(prompt).setView(e)
                    .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) { ok.run(); }
                    }).setNegativeButton("Cancel", null).create();
                dl[0].getWindow().setSoftInputMode(5);
                askDl = dl[0];
                dl[0].show();
                e.requestFocus();
            }
        });
    }

    // Gopher+ +ASK form
    void gform(final String blk, final String u) {
        runOnUiThread(new Runnable() { public void run() {
            LinearLayout l = new LinearLayout(U.this);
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
                TextView pr = new TextView(U.this);
                pr.setText(q[0]);
                l.addView(pr);
                EditText e = new EditText(U.this);
                if (kind.equals("AskP")) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                if (q.length > 1) { e.setText(q[1]); if (kind.equals("Choose")) { StringBuilder h = new StringBuilder(); for (int i = 1; i < q.length; i++) h.append(i > 1 ? " / " : "").append(q[i]); pr.append("  (" + h + ")"); } }
                l.addView(e);
                fs.add(e);
            }
            new AlertDialog.Builder(U.this).setTitle("Gopher+ form").setView(l).setPositiveButton("Send", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    StringBuilder b = new StringBuilder();
                    for (EditText e : fs) b.append(e.getText().toString().replace("\n", " ")).append("\r\n");
                    net.gask = b.toString();
                    go(u);
                }
            }).setNegativeButton("Cancel", null).show();
        } });
    }
}
