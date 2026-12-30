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

abstract class N extends B {
    // the wire lives in core (t.c.Net); this layer only answers its questions with Android UI
    final Net<CharSequence> net = new Net<CharSequence>() {
        protected CharSequence text(String s) { return s; }
        protected CharSequence gem(String s, String base, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) { return N.this.gem(s, base, spartan, fin, gs); }
        protected CharSequence body(byte[] b, String mime, String u, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) throws Exception { return N.this.body(b, mime, u, spartan, fin, gs); }
        protected CharSequence mono(String s) { return N.this.mono(s); }
        protected boolean part(byte[] b, String m, String u, boolean s) { return N.this.part(b, m, u, s); }
        protected CharSequence gophermenu(String s) { return N.this.gophermenu(s); }
        protected CharSequence nexdir(String s, String base) { return N.this.nexdir(s, base); }
        protected CharSequence about(String u, String[] fin) { return N.this.about(u, fin); }
        protected void ask(String p, String u, boolean secret, boolean spartan) { N.this.ask(p, u, secret, spartan); }
        protected void newId(String host, String u, String meta) { N.this.newId(host, u, meta); }
        protected void gform(String blk, String u) { N.this.gform(blk, u); }
        protected void titan(String u) { N.this.titan(u); }
        protected String misfinMsg(String u) { return N.this.misfinMsg(u); }
        protected void external(String u) { N.this.external(u); }
        protected String pin(String k) { return sp.getString(k, null); }
        protected void pin(String k, String fp) { sp.edit().putString(k, fp).apply(); }
        protected javax.net.ssl.KeyManager key(String al) { try { return ks().containsAlias(al) ? new K(al) : null; } catch (Exception e) { return null; } }
        protected boolean gsOn() { return sp.getBoolean("gs", true); }
        protected int gsMode() { return sp.getInt("gsm", 0); }
        protected boolean night() { return nt; }
    };

    CharSequence fetch(String u, int redirs, String[] fin) throws Exception { return net.fetch(u, redirs, fin); }
    byte[] raw(String u) throws Exception { return net.raw(u); }
    java.util.HashMap<String, String> gemstyle(String u, String meta, boolean[] n, byte[] body) { return net.gemstyle(u, meta, n, body); }

    CharSequence about(String u, String[] fin) {
        if (u.startsWith("about:forget?")) {
            String p = "about:forget?" + Net.TOKEN + "&";
            if (!u.startsWith(p)) return "This link has expired or did not come from tsubu.";
            String k = u.substring(p.length()), v = k.indexOf(':') > 0 ? sp.getString(k, null) : null;
            if (v == null || v.length() != 64) return "No certificate stored for " + k;
            sp.edit().remove(k).apply();
            return "Forgot certificate for " + k;
        }
        if (u.equals("about:bookmarks")) { fin[1] = "Bookmarks"; return gem("# Bookmarks\n\n" + lst("bm", "=> ", "\n"), u, false, null, null); }
        if (u.equals("about:history")) { fin[1] = "History"; return gem("# History\n\n=> about:clearhistory?" + Net.TOKEN + " Clear history\n\n" + lst("hi", "=> ", "\n"), u, false, null, null); }
        if (u.equals("about:clearhistory?" + Net.TOKEN)) { sp.edit().remove("hi").apply(); return "History cleared."; }
        if (u.equals("about:feeds")) { fin[1] = "Feeds"; return gem(feeds(), u, false, null, null); }
        fin[1] = "tsubu";
        java.util.HashMap<String, String> hs = sp.getBoolean("gs", true) ? pst(H.STYLE) : null;
        if (hs != null) { fin[2] = hs.get(nt ? "dark-back-color" : "light-back-color"); fin[3] = hs.get("line-spacing"); }
        return gem(H.GMI + "\n## bookmarks\n" + lst("bm", "=> ", "\n"), u, false, fin, hs);
    }

    String misfinMsg(String u) {
        if (mmsg == null) { runOnUiThread(new D(this, 50, u)); return null; }
        String m = mmsg;
        mmsg = null;
        return m;
    }

    void misfinUi(String u) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(20 * dp, 0, 20 * dp, 0);
        EditText to = new EditText(this);
        to.setSingleLine();
        to.setHint("user@host");
        to.setText(u.substring(9));
        EditText tx = new EditText(this);
        tx.setHint("message (gemtext)");
        tx.setMinLines(5);
        tx.setGravity(android.view.Gravity.TOP);
        l.addView(to);
        l.addView(tx);
        if (u.length() > 9) tx.requestFocus();
        new AlertDialog.Builder(this).setTitle("Misfin mail").setView(l).setPositiveButton("Send", new D(this, 51, to, tx)).setNegativeButton("Cancel", null).show();
    }

    void external(String uu) { runOnUiThread(new D(this, 52, uu)); }

    void dlg(int k, Object[] a, int w) {
        if (k == 50) misfinUi((String) a[0]);
        else if (k == 51) { mmsg = ((EditText) a[1]).getText().toString().replace("\r", ""); go("misfin://" + ((EditText) a[0]).getText().toString().trim()); }
        else if (k == 52) new AlertDialog.Builder(this).setTitle("Open in another app?").setMessage((String) a[0]).setPositiveButton("Open", new D(this, 53, a[0])).setNegativeButton("Cancel", null).show();
        else if (k == 53) try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse((String) a[0]))); } catch (Exception e) { }
    }
}
