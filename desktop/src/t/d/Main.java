package t.d;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import t.c.Net;
import static t.c.Util.*;

/** tsubu for Linux, Windows and macOS: the Android app's core (t.c) with a small Swing window. */
public class Main extends Net<String> {
    static final File DIR = new File(System.getProperty("user.home"), ".tsubu");
    final Properties pins = new Properties();
    final JFrame f = new JFrame("tsubu");
    final JTextField bar = new JTextField();
    final JEditorPane view = new JEditorPane();
    final JLabel status = new JLabel(" ");
    final ArrayList<String> back = new ArrayList<>(), fwd = new ArrayList<>();
    String cur;
    int gen;

    public static void main(String[] a) {
        final String start = a.length > 0 ? a[0] : "about:home";
        SwingUtilities.invokeLater(new Runnable() { public void run() { new Main().open(start); } });
    }

    void open(String start) {
        DIR.mkdirs();
        try (InputStream in = new FileInputStream(new File(DIR, "pins"))) { pins.load(in); } catch (Exception e) { }
        view.setEditable(false);
        javax.swing.text.html.HTMLEditorKit kit = new javax.swing.text.html.HTMLEditorKit();
        kit.getStyleSheet().addRule("body{font-family:sans-serif;font-size:14pt} pre{font-family:monospace;font-size:12pt} a{text-decoration:none} h1{font-size:22pt} h2{font-size:17pt} h3{font-size:15pt} p{margin-top:3px;margin-bottom:3px}");
        view.setEditorKit(kit);
        view.addHyperlinkListener(e -> { if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) go(res(cur, e.getDescription())); });
        bar.addActionListener(e -> go(fix(bar.getText().trim())));
        JButton b = new JButton("\u2039"), n = new JButton("\u203a"), h = new JButton("\u2302");
        b.addActionListener(e -> { if (!back.isEmpty()) { fwd.add(cur); load(back.remove(back.size() - 1)); } });
        n.addActionListener(e -> { if (!fwd.isEmpty()) { back.add(cur); load(fwd.remove(fwd.size() - 1)); } });
        h.addActionListener(e -> go("about:home"));
        JPanel top = new JPanel(new BorderLayout(4, 0));
        JPanel nav = new JPanel(new GridLayout(1, 3, 2, 0));
        nav.add(b); nav.add(n); nav.add(h);
        top.add(nav, BorderLayout.WEST);
        top.add(bar, BorderLayout.CENTER);
        top.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        f.add(top, BorderLayout.NORTH);
        f.add(new JScrollPane(view), BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        f.add(status, BorderLayout.SOUTH);
        f.setSize(820, 900);
        f.setLocationRelativeTo(null);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setVisible(true);
        load(start);
    }

    static String fix(String u) {
        if (u.indexOf("://") < 0 && !u.startsWith("about:")) u = "gemini://" + u;
        return u;
    }

    void go(String u) {
        if (cur != null) back.add(cur);
        fwd.clear();
        load(u);
    }

    void load(final String u) {
        final int g = ++gen;
        bar.setText(u);
        status.setText("Loading " + u);
        new Thread(() -> {
            String[] fin = {u, null, null, null, null};
            String r;
            try { r = fetch(u, 0, fin); } catch (Throwable x) { r = text("Error: " + x); }
            final String page = r;
            SwingUtilities.invokeLater(() -> {
                if (g != gen) return;
                status.setText(" ");
                if (page == null) return;
                cur = fin[0];
                bar.setText(cur);
                f.setTitle((fin[1] != null ? fin[1] + " - " : "") + "tsubu");
                view.setText(page);
                view.setCaretPosition(0);
            });
        }).start();
    }

    // ---- turning text into HTML ----
    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

    String page(String inner, HashMap<String, String> gs) {
        String bg = "#141a22", fg = "#d9d2c0";
        if (gs != null) { if (gs.get("dark-back-color") != null) bg = gs.get("dark-back-color"); if (gs.get("dark-font-color") != null) fg = gs.get("dark-font-color"); }
        return "<html><body bgcolor='" + esc(bg) + "' text='" + esc(fg) + "' style='margin:16px'>" + inner + "</body></html>";
    }

    /** link text in the accent colour, or the capsule's => colour */
    static String lk(String t, HashMap<String, String> gs) {
        String c = gs != null && gs.get("=>dark-font-color") != null ? gs.get("=>dark-font-color") : "#f2c46b";
        return "<font color='" + esc(c) + "'>" + t + "</font>";
    }

    static String st(HashMap<String, String> gs, String tag) {
        if (gs == null) return "";
        StringBuilder s = new StringBuilder();
        String c = g(gs, tag, "dark-font-color");
        if (c != null && tag.length() > 0 && gs.get(tag + "dark-font-color") != null) s.append("color:").append(c).append(';');
        String v = gs.get(tag + "family");
        if (v != null && !v.equals("system")) s.append("font-family:").append(v.equals("cjk-serif") ? "serif" : v).append(';');
        if ("bold".equals(gs.get(tag + "weight"))) s.append("font-weight:bold;");
        if ("italic".equals(gs.get(tag + "slant"))) s.append("font-style:italic;");
        v = gs.get(tag + "align");
        if ("center".equals(v) || "right".equals(v)) s.append("text-align:").append(v).append(';');
        return s.length() == 0 ? "" : " style='" + esc(s.toString()) + "'";
    }

    String gemHtml(String s, String base, boolean spartan, HashMap<String, String> gs, String[] fin) {
        StringBuilder o = new StringBuilder();
        boolean pre = false;
        for (String l : s.replace("\r", "").split("\n", -1)) {
            if (l.startsWith("```")) { o.append(pre ? "</pre>" : "<pre style='font-family:monospace'>"); pre = !pre; continue; }
            if (pre) { o.append(esc(l)).append('\n'); continue; }
            if (l.startsWith("=>") || (spartan && l.startsWith("=:"))) {
                String r = l.substring(2).trim();
                int sp = r.indexOf(' '), tb = r.indexOf('\t');
                if (tb >= 0 && (sp < 0 || tb < sp)) sp = tb;
                String url = sp < 0 ? r : r.substring(0, sp), lab = sp < 0 ? url : r.substring(sp).trim();
                if (url.length() == 0) continue;
                String full = res(base, url);
                if (l.charAt(1) == ':') INP.put(full, lab);
                o.append("<p" + st(gs, "=>") + ">\u2192 <a href='").append(esc(full)).append("'>").append(lk(esc(lab), gs)).append("</a></p>");
            } else if (l.startsWith("###")) o.append("<h3" + st(gs, "###") + ">").append(esc(l.substring(3).trim())).append("</h3>");
            else if (l.startsWith("##")) o.append("<h2" + st(gs, "##") + ">").append(esc(l.substring(2).trim())).append("</h2>");
            else if (l.startsWith("#")) {
                String t = l.substring(1).trim();
                if (fin != null && fin[1] == null) fin[1] = t;
                o.append("<h1" + (gs != null && gs.get("#dark-font-color") != null ? st(gs, "#") : " style='color:#f2c46b'") + ">").append(esc(t)).append("</h1>");
            }
            else if (l.startsWith("* ")) o.append("<p" + st(gs, "*") + ">\u2022 ").append(esc(l.substring(2))).append("</p>");
            else if (l.startsWith(">")) o.append("<p" + st(gs, ">") + "><i>").append(esc(l.substring(1).trim())).append("</i></p>");
            else if (l.trim().length() == 0) o.append("<br>");
            else o.append("<p" + st(gs, "") + ">").append(esc(l)).append("</p>");
        }
        if (pre) o.append("</pre>");
        return page(o.toString(), gs);
    }

    // ---- Net: what the window provides ----
    protected String text(String s) { return page("<pre style='font-family:monospace'>" + esc(s) + "</pre>", null); }
    protected String mono(String s) { return text(s); }
    protected String gem(String s, String base, boolean spartan, String[] fin, HashMap<String, String> gs) { return gemHtml(s, base, spartan, gs, fin); }

    protected String body(byte[] b, String mime, String u, boolean spartan, String[] fin, HashMap<String, String> gs) throws Exception {
        String m = mime == null ? "" : mime.toLowerCase();
        if (m.startsWith("text/gemini") || m.length() == 0) return gem(new String(b, "UTF-8"), u, spartan, fin, gs);
        if (m.startsWith("text/") || m.startsWith("application/json")) return mono(new String(b, "UTF-8"));
        return text(mime + ", " + b.length + " bytes (not shown)");
    }

    protected String gophermenu(String s) {
        StringBuilder o = new StringBuilder();
        for (String l : s.replace("\r", "").split("\n")) {
            if (l.equals(".") || l.length() == 0) continue;
            char t = l.charAt(0);
            String[] f = l.substring(1).split("\t");
            String d = f[0];
            if (t == 'i' || f.length < 4) { o.append(esc(d)).append('\n'); continue; }
            String url = t == 'h' && f[1].startsWith("URL:") ? f[1].substring(4) : "gopher://" + f[2] + (f[3].equals("70") ? "" : ":" + f[3]) + "/" + t + enc(f[1]).replace("%2F", "/");
            o.append(t == '1' ? "\u25b8 " : t == '7' ? "\u2315 " : "  ").append("<a href='").append(esc(url)).append("'>").append(lk(esc(d), null)).append("</a>\n");
        }
        return page("<pre style='font-family:monospace'>" + o + "</pre>", null);
    }

    protected String nexdir(String s, String base) {
        StringBuilder o = new StringBuilder();
        for (String l : s.replace("\r", "").split("\n")) {
            if (l.startsWith("=>")) { String r = l.substring(2).trim(); int sp = r.indexOf(' '); String u = sp < 0 ? r : r.substring(0, sp); o.append("\u2192 <a href='").append(esc(res(base, u))).append("'>").append(lk(esc(sp < 0 ? u : r.substring(sp).trim()), null)).append("</a>\n"); }
            else o.append(esc(l)).append('\n');
        }
        return page("<pre style='font-family:monospace'>" + o + "</pre>", null);
    }

    static String res0(String n) {
        try (InputStream in = Main.class.getResourceAsStream("/" + n)) { return in == null ? "" : new String(readAll(in), "UTF-8"); } catch (Exception e) { return ""; }
    }

    protected String about(String u, String[] fin) {
        if (u.startsWith("about:forget?")) { pins.remove(u.substring(13)); save(); return text("Forgot certificate for " + u.substring(13)); }
        fin[1] = "tsubu";
        HashMap<String, String> hs = pst(res0("home.gmi.style"));
        return gem(res0("home.gmi"), u, false, fin, hs);
    }

    void ui(Runnable r) { SwingUtilities.invokeLater(r); }

    protected void ask(final String p, final String u, final boolean secret, final boolean spartan) {
        ui(() -> {
            String a;
            if (secret) { JPasswordField pf = new JPasswordField(); a = JOptionPane.showConfirmDialog(f, new Object[]{p, pf}, "Input", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION ? new String(pf.getPassword()) : null; }
            else a = JOptionPane.showInputDialog(f, p, "Input", JOptionPane.QUESTION_MESSAGE);
            if (a == null) { status.setText(" "); return; }
            int q = u.indexOf('?');
            String b = q < 0 ? u : u.substring(0, q);
            go(u.startsWith("gopher:") ? b + "%09" + enc(a) : b + "?" + enc(a));
        });
    }

    protected void newId(String host, String u, String meta) { ui(() -> { status.setText(" "); JOptionPane.showMessageDialog(f, host + " asks for a client certificate:\n" + meta + "\n\nClient certificates are not in the desktop version yet."); }); }
    protected void gform(String blk, String u) { ui(() -> { status.setText(" "); JOptionPane.showMessageDialog(f, "Gopher+ forms are not in the desktop version yet."); }); }

    protected void titan(final String u) {
        ui(() -> {
            JTextArea t = new JTextArea(12, 50);
            if (JOptionPane.showConfirmDialog(f, new JScrollPane(t), "Upload to " + u, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) { status.setText(" "); return; }
            try { tdata = t.getText().getBytes("UTF-8"); } catch (Exception e) { return; }
            int q = u.indexOf(';');
            go((q < 0 ? u : u.substring(0, q)) + ";mime=text/plain;size=" + tdata.length);
        });
    }

    String mmsg;
    protected String misfinMsg(final String u) {
        if (mmsg != null) { String m = mmsg; mmsg = null; return m; }
        ui(() -> {
            JTextField to = new JTextField(u.substring(9));
            JTextArea t = new JTextArea(10, 50);
            if (JOptionPane.showConfirmDialog(f, new Object[]{"To (user@host)", to, "Message", new JScrollPane(t)}, "Misfin mail", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) { status.setText(" "); return; }
            mmsg = t.getText();
            go("misfin://" + to.getText().trim());
        });
        return null;
    }

    protected void external(final String u) {
        ui(() -> {
            status.setText(" ");
            try { Desktop.getDesktop().browse(new java.net.URI(u)); } catch (Exception e) { JOptionPane.showMessageDialog(f, "Can't open " + u); }
        });
    }

    void save() { try (OutputStream o = new FileOutputStream(new File(DIR, "pins"))) { pins.store(o, "tsubu TOFU pins"); } catch (Exception e) { } }
    protected String pin(String k) { return pins.getProperty(k); }
    protected void pin(String k, String fp) { pins.setProperty(k, fp); save(); }
    protected javax.net.ssl.KeyManager key(String al) { return null; }
    protected boolean gsOn() { return true; }
    protected int gsMode() { return 0; }
    protected boolean night() { return true; }
    protected boolean styleNow() { return true; }
}
