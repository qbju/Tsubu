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

abstract class N extends B {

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

    // ---- Misfin (prototype B) ----
    CharSequence misfin(final String u) throws Exception {
        if (mmsg == null) {
            runOnUiThread(new Runnable() { public void run() {
                LinearLayout l = new LinearLayout(N.this);
                l.setOrientation(LinearLayout.VERTICAL);
                l.setPadding(20 * dp, 0, 20 * dp, 0);
                final EditText to = new EditText(N.this);
                to.setSingleLine();
                to.setHint("user@host");
                to.setText(u.substring(9));
                final EditText tx = new EditText(N.this);
                tx.setHint("message (gemtext)");
                tx.setMinLines(5);
                tx.setGravity(android.view.Gravity.TOP);
                l.addView(to);
                l.addView(tx);
                if (u.length() > 9) tx.requestFocus();
                new AlertDialog.Builder(N.this).setTitle("Misfin mail").setView(l).setPositiveButton("Send", new android.content.DialogInterface.OnClickListener() {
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

    // ---- networking ----
    CharSequence fetch(String u, int redirs, String[] fin) throws Exception {
        if (u.startsWith("about:")) {
            if (u.startsWith("about:forget?")) { sp.edit().remove(u.substring(13)).apply(); return "Forgot certificate for " + u.substring(13); }
            if (u.equals("about:bookmarks")) { fin[1] = "Bookmarks"; return gem("# Bookmarks\n\n" + lst("bm", "=> ", "\n"), u, false, null, null); }
            if (u.equals("about:history")) { fin[1] = "History"; return gem("# History\n\n=> about:clearhistory Clear history\n\n" + lst("hi", "=> ", "\n"), u, false, null, null); }
            if (u.equals("about:clearhistory")) { sp.edit().remove("hi").apply(); return "History cleared."; }
            if (u.equals("about:feeds")) { fin[1] = "Feeds"; return gem(feeds(), u, false, null, null); }
            fin[1] = "tsubu";
            java.util.HashMap<String, String> hs = sp.getBoolean("gs", true) ? pst(as("home.gmi.style")) : null;
            if (hs != null) { fin[2] = hs.get(nt ? "dark-back-color" : "light-back-color"); fin[3] = hs.get("line-spacing"); }
            return gem(as("home.gmi") + "\n## bookmarks\n" + lst("bm", "=> ", "\n"), u, false, fin, hs);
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
                new AlertDialog.Builder(N.this).setTitle("Open in another app?").setMessage(uu)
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
}
