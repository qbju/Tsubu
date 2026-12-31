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

abstract class R extends N {

    // ---- images ----
    CharSequence pic(byte[] b, int mw) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        int s = 1;
        while (o.outWidth / (s * 2) >= mw || (long) (o.outWidth / s) * (o.outHeight / s) > 8000000) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (bm == null) return null;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(getResources(), bm);
        int w = Math.min(mw, bm.getWidth() * dp), h = bm.getHeight() * w / Math.max(1, bm.getWidth());
        d.setBounds(0, 0, w, h);
        SpannableStringBuilder sb = new SpannableStringBuilder("\uFFFC");
        span(sb, new android.text.style.ImageSpan(d), 0);
        return sb;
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

    CharSequence body(byte[] b, String mime, String u, boolean spartan, String[] fin, java.util.HashMap<String, String> gs) throws Exception {
        TL.set(new Object[]{b, mime});
        String m = mime.toLowerCase();
        if (m.length() == 0) m = "text/gemini";
        String cs = "UTF-8";
        int i = m.indexOf("charset=");
        if (i >= 0) { cs = m.substring(i + 8).split(";")[0].trim(); }
        if (m.startsWith("text/gemini")) return gem(new String(b, cs), u, spartan, fin, gs);
        if (m.startsWith("text/")) return mono(new String(b, cs));
        if (m.startsWith("image/")) { CharSequence p = pic(b, tw); if (p != null) return p; }
        for (byte x : b) if (x == 0) return "(" + mime + ", " + b.length + " bytes — ⋯ > Save page to file)";
        return mono(new String(b, cs));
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
            else if (l.startsWith("\uE004")) {
                // a picture inside a Scrolldoc: at most a third of the text width
                int k = l.indexOf(' ');
                byte[] b = PKG.get(k < 0 ? l.substring(1) : l.substring(1, k));
                CharSequence p = b == null ? null : pic(b, tw / 3);
                sb.append(p != null ? p : k < 0 ? "" : l.substring(k + 1));
            } else if (l.startsWith("=>") || (spartan && l.startsWith("=:"))) {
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
            if (!pre) mk(sb, st);
            sb.append('\n');
            if (!pre) sty(sb, st, tg, gs);
        }
        if (pre) pre(sb, ps, gs);
        return sb;
    }

    /** Scrolltext strong / emphasis / code toggles (\uE001-3) become styles */
    static void mk(SpannableStringBuilder sb, int st) {
        int[] o = {-1, -1, -1};
        for (int i = st; i < sb.length(); i++) {
            int k = sb.charAt(i) - 0xE001;
            if (k < 0 || k > 2) continue;
            sb.delete(i, i + 1);
            if (o[k] < 0) o[k] = i;
            else { sb.setSpan(k == 2 ? new TypefaceSpan("monospace") : new StyleSpan(k + 1), o[k], i, 33); o[k] = -1; }
            i--;
        }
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
            String[] g = gopher(l);
            if (g == null) continue;
            if (g[1] == null) sb.append(g[0]);
            else {
                glink(sb, g[1], g[2] + " " + g[0]);
                if (g[3] != null) { sb.append("  "); glink(sb, g[3], "\u24d8"); }
            }
            sb.append('\n');
        }
        fit(sb, 0);
        return sb;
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
}
