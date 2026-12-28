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
    final W.Field bar = new W.Field();
    final JEditorPane view = new JEditorPane();
    /** one tab: its history and what it shows */
    static final class Tab {
        final ArrayList<String> back = new ArrayList<>(), fwd = new ArrayList<>();
        String url, title = "New tab", html, bg;
        int y, gen;
        boolean busy;
    }
    final ArrayList<Tab> tabs = new ArrayList<>();
    Tab t;
    String cur;
    final JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));

    public static void main(String[] a) {
        System.setProperty("awt.useSystemAAFontSettings", "lcd");
        System.setProperty("swing.aatext", "true");
        W.pick();
        final String start = a.length > 0 ? a[0] : "about:home";
        SwingUtilities.invokeLater(new Runnable() { public void run() { new Main().open(start); } });
    }

    void open(String start) {
        DIR.mkdirs();
        try (InputStream in = new FileInputStream(new File(DIR, "pins"))) { pins.load(in); } catch (Exception e) { }
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(W.CHIP, 4));
        UIManager.put("PopupMenu.background", W.CHIP);
        UIManager.put("MenuItem.selectionBackground", new Color(0x2c3644));
        UIManager.put("MenuItem.selectionForeground", W.AC);
        view.setEditable(false);
        view.setBackground(W.BG);
        javax.swing.text.html.HTMLEditorKit kit = new javax.swing.text.html.HTMLEditorKit();
        kit.getStyleSheet().addRule("body{font-family:'" + W.SANS + "';font-size:16pt} pre{font-family:'" + W.MONO + "';font-size:13pt} a{text-decoration:none} h1{font-size:26pt;margin-bottom:6px} h2{font-size:19pt;margin-top:14px} h3{font-size:17pt} p{margin-top:4px;margin-bottom:4px}");
        view.setEditorKit(kit);
        view.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) { if ((e.getInputEvent() != null && (e.getInputEvent().getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK)) != 0)) newTab(res(cur, e.getDescription())); else go(res(cur, e.getDescription())); }
            else view.setCursor(Cursor.getPredefinedCursor(e.getEventType() == HyperlinkEvent.EventType.ENTERED ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
        });
        bar.addActionListener(e -> { view.requestFocusInWindow(); go(fix(bar.getText().trim())); });
        bk = new W.Btn("\u2039", () -> { if (!t.back.isEmpty()) { t.fwd.add(cur); load(t, t.back.remove(t.back.size() - 1)); } });
        fw = new W.Btn("\u203a", () -> { if (!t.fwd.isEmpty()) { t.back.add(cur); load(t, t.fwd.remove(t.fwd.size() - 1)); } });
        star = new W.Btn("\u2606", () -> { if (cur == null || cur.startsWith("about:")) return; if (bm.containsKey(cur)) bm.remove(cur); else bm.put(cur, t.title); saveList("bookmarks", bm); upd(); });
        star.setFont(W.UI.deriveFont(20f));
        final JPopupMenu menu = new JPopupMenu();
        menu.add(W.item("Home", () -> go("about:home")));
        menu.add(W.item("Bookmarks", () -> go("about:bookmarks")));
        menu.add(W.item("History", () -> go("about:history")));
        menu.add(W.item("New tab", () -> newTab("about:home")));
        menu.add(W.item("Close tab", () -> close(t)));
        menu.add(W.item("Reload", () -> { if (cur != null) load(t, cur); }));
        menu.add(W.item("Copy link", () -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(cur == null ? "" : cur), null)));
        final W.Btn more = new W.Btn("\u22ef", null);
        more.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { menu.show(more, 0, more.getHeight()); } });
        more.setFont(W.UI.deriveFont(20f));

        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setBackground(W.BAR);
        JPanel l = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)), r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        l.setOpaque(false); r.setOpaque(false);
        l.add(bk); l.add(fw); r.add(star); r.add(more);
        row.add(l, BorderLayout.WEST); row.add(bar, BorderLayout.CENTER); row.add(r, BorderLayout.EAST);
        row.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel top = new JPanel(new BorderLayout());
        strip.setBackground(W.BAR);
        strip.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        top.add(strip, BorderLayout.NORTH);
        top.add(row, BorderLayout.CENTER);
        top.add(lb, BorderLayout.SOUTH);

        final JScrollPane sc = new JScrollPane(view);
        sc.setBorder(null);
        sc.getViewport().setBackground(W.BG);
        sc.getVerticalScrollBar().setUI(new W.Thin());
        sc.getHorizontalScrollBar().setUI(new W.Thin());
        sc.getVerticalScrollBar().setUnitIncrement(24);
        sc.getVerticalScrollBar().setPreferredSize(new Dimension(12, 0));
        // keep the text column readable: at most ~780 px wide, centred
        sc.getViewport().addComponentListener(new ComponentAdapter() { public void componentResized(ComponentEvent e) {
            int pad = Math.max(24, (sc.getViewport().getWidth() - 780) / 2);
            view.setBorder(BorderFactory.createEmptyBorder(18, pad, 40, pad));
        } });
        f.getContentPane().setBackground(W.BG);
        f.add(top, BorderLayout.NORTH);
        f.add(sc, BorderLayout.CENTER);
        f.setSize(900, 940);
        f.setLocationRelativeTo(null);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        loadList("bookmarks", bm);
        loadList("history", hi);
        // keyboard: Ctrl/Cmd+T new tab, +W close, +L address, +R reload, Alt+Left/Right back/forward
        int mod = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        key(KeyStroke.getKeyStroke(KeyEvent.VK_T, mod), () -> { newTab("about:home"); bar.requestFocusInWindow(); });
        key(KeyStroke.getKeyStroke(KeyEvent.VK_W, mod), () -> close(t));
        key(KeyStroke.getKeyStroke(KeyEvent.VK_L, mod), () -> bar.requestFocusInWindow());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_R, mod), () -> { if (cur != null) load(t, cur); });
        key(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.ALT_DOWN_MASK), () -> { if (!t.back.isEmpty()) { t.fwd.add(cur); load(t, t.back.remove(t.back.size() - 1)); } });
        key(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.ALT_DOWN_MASK), () -> { if (!t.fwd.isEmpty()) { t.back.add(cur); load(t, t.fwd.remove(t.fwd.size() - 1)); } });
        f.addWindowListener(new WindowAdapter() { public void windowClosing(WindowEvent e) {
            LinkedHashMap<String, String> o = new LinkedHashMap<>();
            for (Tab x : tabs) if (x.url != null) o.put(x.url, x == t ? "*" : "-");
            saveList("tabs", o);
        } });
        f.setVisible(true);
        LinkedHashMap<String, String> o = new LinkedHashMap<>();
        if (start.equals("about:home")) loadList("tabs", o);
        if (o.isEmpty()) newTab(start);
        else { Tab sel = null; for (Map.Entry<String, String> e : o.entrySet()) { newTab(e.getKey()); if (e.getValue().equals("*")) sel = t; } if (sel != null) show(sel); }
    }

    void key(KeyStroke k, final Runnable r) {
        f.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(k, k.toString());
        f.getRootPane().getActionMap().put(k.toString(), new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    void newTab(String u) {
        Tab x = new Tab();
        tabs.add(tabs.indexOf(t) + 1, x);
        show(x);
        load(x, u);
    }

    void close(Tab x) {
        int i = tabs.indexOf(x);
        tabs.remove(x);
        if (tabs.isEmpty()) { newTab("about:home"); return; }
        if (x == t) show(tabs.get(Math.max(0, i - 1)));
        else strip();
    }

    /** make x the visible tab */
    void show(Tab x) {
        if (t != null && t != x) t.y = ((JViewport) view.getParent()).getViewPosition().y;
        t = x;
        cur = x.url;
        bar.setText(x.url == null ? "" : x.url);
        f.setTitle(x.title + " - tsubu");
        view.setText(x.html == null ? "" : x.html);
        Color c = W.BG;
        try { if (x.bg != null) c = Color.decode(x.bg.length() == 4 ? "#" + x.bg.charAt(1) + x.bg.charAt(1) + x.bg.charAt(2) + x.bg.charAt(2) + x.bg.charAt(3) + x.bg.charAt(3) : x.bg); } catch (Exception e) { }
        view.setBackground(c);
        view.getParent().setBackground(c);
        final int y = x.y;
        SwingUtilities.invokeLater(() -> ((JViewport) view.getParent()).setViewPosition(new Point(0, y)));
        lb.busy(x.busy);
        strip();
        upd();
    }

    /** redraw the tab chips */
    void strip() {
        strip.removeAll();
        for (final Tab x : tabs) {
            final W.Tab c = new W.Tab(x.title, x == t);
            c.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isMiddleMouseButton(e) || e.getX() > c.getWidth() - 26) close(x); else show(x);
            } });
            strip.add(c);
        }
        W.Btn plus = new W.Btn("+", () -> newTab("about:home"));
        plus.setPreferredSize(new Dimension(30, 30));
        plus.setFont(W.UI.deriveFont(20f));
        strip.add(plus);
        strip.revalidate();
        strip.repaint();
    }

    W.Btn bk, fw, star;
    final W.Load lb = new W.Load();
    final LinkedHashMap<String, String> bm = new LinkedHashMap<>(), hi = new LinkedHashMap<>();

    void upd() {
        bk.live(!t.back.isEmpty());
        fw.live(!t.fwd.isEmpty());
        star.setText(cur != null && bm.containsKey(cur) ? "\u2605" : "\u2606");
    }

    void loadList(String n, Map<String, String> m) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(DIR, n)), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) { int t = l.indexOf(' '); if (t > 0) m.put(l.substring(0, t), l.substring(t + 1)); }
        } catch (Exception e) { }
    }

    void saveList(String n, Map<String, String> m) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(DIR, n)), "UTF-8")) {
            for (Map.Entry<String, String> e : m.entrySet()) w.write(e.getKey() + " " + e.getValue().replace('\n', ' ') + "\n");
        } catch (Exception e) { }
    }

    String lst(Map<String, String> m, boolean newest) {
        ArrayList<String> k = new ArrayList<>(m.keySet());
        if (newest) Collections.reverse(k);
        StringBuilder s = new StringBuilder();
        for (String u : k) s.append("=> ").append(u).append(' ').append(m.get(u)).append('\n');
        return s.toString();
    }

    static String fix(String u) {
        if (u.indexOf("://") < 0 && !u.startsWith("about:")) u = "gemini://" + u;
        return u;
    }

    void go(String u) {
        if (cur != null) t.back.add(cur);
        t.fwd.clear();
        load(t, u);
    }

    void load(final Tab x, final String u) {
        final int g = ++x.gen;
        x.busy = true;
        if (x == t) { bar.setText(u); lb.busy(true); }
        new Thread(() -> {
            String[] fin = {u, null, null, null, null};
            String r;
            try { r = fetch(u, 0, fin); } catch (Throwable e) { r = text("Error: " + e); }
            final String page = r;
            SwingUtilities.invokeLater(() -> {
                if (g != x.gen) return;
                x.busy = false;
                if (page == null) { if (x == t) { lb.busy(false); upd(); } return; }
                x.url = fin[0];
                x.title = fin[1] != null ? fin[1] : x.url.replaceFirst("^[a-z]+://", "");
                x.html = page;
                x.bg = fin[2];
                x.y = 0;
                if (!x.url.startsWith("about:")) { hi.remove(x.url); hi.put(x.url, x.title); while (hi.size() > 300) hi.remove(hi.keySet().iterator().next()); saveList("history", hi); }
                if (x == t) show(x); else strip();
            });
        }).start();
    }

    // ---- turning text into HTML ----
    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

    String page(String inner, HashMap<String, String> gs) {
        String bg = "#141a22", fg = "#d9d2c0";
        if (gs != null) { if (gs.get("dark-back-color") != null) bg = gs.get("dark-back-color"); if (gs.get("dark-font-color") != null) fg = gs.get("dark-font-color"); }
        return "<html><body bgcolor='" + esc(bg) + "' text='" + esc(fg) + "'>" + inner + "</body></html>";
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
        if (u.equals("about:bookmarks")) { fin[1] = "Bookmarks"; return gem("# Bookmarks\n\n" + lst(bm, false), u, false, fin, null); }
        if (u.equals("about:history")) { fin[1] = "History"; return gem("# History\n\n=> about:clearhistory Clear history\n\n" + lst(hi, true), u, false, fin, null); }
        if (u.equals("about:clearhistory")) { hi.clear(); saveList("history", hi); return text("History cleared."); }
        if (u.equals("about:feeds")) { fin[1] = "Feeds"; return gem("# Feeds\n\nFeed subscriptions are in the Android app for now.\n", u, false, fin, null); }
        fin[1] = "tsubu";
        HashMap<String, String> hs = pst(res0("home.gmi.style"));
        fin[2] = hs.get("dark-back-color");
        return gem(res0("home.gmi") + "\n## bookmarks\n" + lst(bm, false), u, false, fin, hs);
    }

    void ui(Runnable r) { SwingUtilities.invokeLater(r); }

    protected void ask(final String p, final String u, final boolean secret, final boolean spartan) {
        ui(() -> {
            String a;
            if (secret) { JPasswordField pf = new JPasswordField(); a = JOptionPane.showConfirmDialog(f, new Object[]{p, pf}, "Input", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION ? new String(pf.getPassword()) : null; }
            else a = JOptionPane.showInputDialog(f, p, "Input", JOptionPane.QUESTION_MESSAGE);
            if (a == null) { lb.busy(false); return; }
            int q = u.indexOf('?');
            String b = q < 0 ? u : u.substring(0, q);
            go(u.startsWith("gopher:") ? b + "%09" + enc(a) : b + "?" + enc(a));
        });
    }

    protected void newId(String host, String u, String meta) { ui(() -> { lb.busy(false); JOptionPane.showMessageDialog(f, host + " asks for a client certificate:\n" + meta + "\n\nClient certificates are not in the desktop version yet."); }); }
    protected void gform(String blk, String u) { ui(() -> { lb.busy(false); JOptionPane.showMessageDialog(f, "Gopher+ forms are not in the desktop version yet."); }); }

    protected void titan(final String u) {
        ui(() -> {
            JTextArea t = new JTextArea(12, 50);
            if (JOptionPane.showConfirmDialog(f, new JScrollPane(t), "Upload to " + u, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) { lb.busy(false); return; }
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
            if (JOptionPane.showConfirmDialog(f, new Object[]{"To (user@host)", to, "Message", new JScrollPane(t)}, "Misfin mail", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) { lb.busy(false); return; }
            mmsg = t.getText();
            go("misfin://" + to.getText().trim());
        });
        return null;
    }

    protected void external(final String u) {
        ui(() -> {
            lb.busy(false);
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
