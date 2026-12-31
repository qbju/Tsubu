package t.d;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import t.c.Net;
import static t.c.Util.*;

/** tsubu for Linux, Windows and macOS: the Android app's core (t.c) with a small Swing window. */
public class Main extends Net<String> {
    static final File DIR = new File(System.getProperty("user.home"), ".tsubu");
    static StyleSheet BASE;
    final Properties pins = new Properties(), set = new Properties();
    final JFrame f = new JFrame("tsubu");
    JTextField bar;
    final JEditorPane view = new JEditorPane();
    JScrollPane sc;

    /** one tab: its history and what it shows */
    static final class Tab {
        final ArrayList<String> back = new ArrayList<>(), fwd = new ArrayList<>();
        String url, title = "New tab", html, bg, mime;
        byte[] raw;
        int y, gen;
        boolean busy, stale, to;
        final HashMap<String, Object[]> pc = new HashMap<>();
        final ArrayList<String> pk = new ArrayList<>();
        t.c.Irc irc;
        final StringBuilder log = new StringBuilder();
    }
    final ArrayList<Tab> tabs = new ArrayList<>();
    Tab t;
    String cur;
    final JPanel strip = new JPanel();
    final ThreadLocal<Object[]> TL = new ThreadLocal<>(), LV = new ThreadLocal<>();

    public static void main(String[] a) {
        System.setProperty("awt.useSystemAAFontSettings", "lcd");
        System.setProperty("swing.aatext", "true");
        BASE = new HTMLEditorKit().getStyleSheet();
        W.pick();
        final String start = a.length > 0 ? a[0] : null;
        SwingUtilities.invokeLater(new Runnable() { public void run() { new Main().open(start); } });
    }

    // ---- settings ----
    int num(String k, int d) { try { return Integer.parseInt(set.getProperty(k)); } catch (Exception e) { return d; } }
    boolean classic() { return num("cl", 0) == 1; }
    String home() { String h = set.getProperty("home", ""); return h.length() > 0 ? h : "about:home"; }
    void saveSet() { try (OutputStream o = new FileOutputStream(new File(DIR, "settings"))) { set.store(o, "tsubu settings"); } catch (Exception e) { } }

    void open(String start) {
        DIR.mkdirs();
        try (InputStream in = new FileInputStream(new File(DIR, "pins"))) { pins.load(in); } catch (Exception e) { }
        try (InputStream in = new FileInputStream(new File(DIR, "settings"))) { set.load(in); } catch (Exception e) { }
        loadList("bookmarks", bm);
        loadList("history", hi);
        loadList("sub", sub);
        view.setEditable(false);
        view.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                String u = res(cur, e.getDescription());
                InputEvent ie = e.getInputEvent();
                if (ie != null && (ie.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK)) != 0) newTab(u);
                else if (inlineImg(u)) img(t, u);
                else go(u);
            } else {
                view.setCursor(Cursor.getPredefinedCursor(e.getEventType() == HyperlinkEvent.EventType.ENTERED ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
                if (e.getEventType() == HyperlinkEvent.EventType.ENTERED) hint.setText(" " + res(cur, e.getDescription())); else hint.setText(" ");
            }
        });
        int mod = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        key(KeyStroke.getKeyStroke(KeyEvent.VK_T, mod), () -> { newTab(home()); bar.requestFocusInWindow(); });
        key(KeyStroke.getKeyStroke(KeyEvent.VK_W, mod), () -> close(t));
        key(KeyStroke.getKeyStroke(KeyEvent.VK_L, mod), () -> bar.requestFocusInWindow());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_R, mod), () -> reload());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_F, mod), () -> find());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_S, mod), () -> savePage());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_D, mod), () -> star());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, mod), () -> settings());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.ALT_DOWN_MASK), () -> back());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.ALT_DOWN_MASK), () -> fwd());
        key(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK), () -> show(tabs.get((tabs.indexOf(t) + 1) % tabs.size())));
        key(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK), () -> show(tabs.get((tabs.indexOf(t) + tabs.size() - 1) % tabs.size())));
        f.addWindowListener(new WindowAdapter() { public void windowClosing(WindowEvent e) {
            saveTabs();
        } });
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setSize(980, 940);
        f.setLocationRelativeTo(null);
        build();
        f.setVisible(true);
        if (start != null || !restoreTabs()) newTab(start != null ? start : home());
    }

    // a line is: marker, url, number of back entries, back entries, forward entries (tab separated)
    void saveTabs() {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(DIR, "tabs")), "UTF-8")) {
            for (Tab x : tabs) {
                if (x.url == null) continue;
                java.util.List<String> b = x.back.subList(Math.max(0, x.back.size() - 30), x.back.size());
                StringBuilder l = new StringBuilder(x == t ? "*" : "-").append('\t').append(clean(x.url)).append('\t').append(b.size());
                for (String u : b) l.append('\t').append(clean(u));
                for (String u : x.fwd.subList(Math.max(0, x.fwd.size() - 30), x.fwd.size())) l.append('\t').append(clean(u));
                w.write(l.append('\n').toString());
            }
        } catch (Exception e) { }
    }

    boolean restoreTabs() {
        Tab sel = null;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(DIR, "tabs")), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) {
                String[] p = l.split("\t");
                Tab x = new Tab();
                boolean current;
                if (p.length >= 3) {
                    current = p[0].equals("*");
                    x.url = p[1];
                    int n = Integer.parseInt(p[2]);
                    for (int i = 3; i < p.length; i++) (i < 3 + n ? x.back : x.fwd).add(p[i]);
                } else { // the old "url marker" format
                    int i = l.lastIndexOf(' ');
                    if (i <= 0) continue;
                    current = l.substring(i + 1).equals("*");
                    x.url = l.substring(0, i);
                }
                tabs.add(x);
                show(x);
                load(x, x.url);
                if (current) sel = x;
            }
        } catch (Exception e) { }
        if (sel != null) show(sel);
        return !tabs.isEmpty();
    }

    void key(KeyStroke k, final Runnable r) {
        f.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(k, k.toString());
        f.getRootPane().getActionMap().put(k.toString(), new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    // ---- the window: tsubu style, or plain Swing when "Classic Swing look" is on ----
    W.Btn bk, fw, star;
    JButton cbk, cfw;
    final W.Load lb = new W.Load();
    final JLabel hint = new JLabel(" ");
    /** IRC: what you type here goes to the channel of the current tab */
    final JTextField ircIn = new JTextField();
    final JPanel findBar = new JPanel(new BorderLayout(6, 0));
    final JTextField findField = new JTextField(24);
    final JLabel findCount = new JLabel();

    static final String[] UIK = {"Panel.background", "OptionPane.background", "OptionPane.messageForeground", "Label.foreground", "Label.background",
        "TextField.background", "TextField.foreground", "TextField.caretForeground", "TextArea.background", "TextArea.foreground", "TextArea.caretForeground",
        "PasswordField.background", "PasswordField.foreground", "CheckBox.background", "CheckBox.foreground", "Button.background", "Button.foreground",
        "ComboBox.background", "ComboBox.foreground", "List.background", "List.foreground", "Spinner.background", "FormattedTextField.background", "FormattedTextField.foreground",
        "PopupMenu.border", "PopupMenu.background", "MenuItem.selectionBackground", "MenuItem.selectionForeground", "ScrollPane.background", "Viewport.background",
        "Label.font", "Button.font", "TextField.font", "TextArea.font", "CheckBox.font", "ComboBox.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont", "ToolTip.font"};

    void build() {
        boolean cl = classic();
        W.theme(num("th", 0) != 1, num("ac", 0));
        for (String k : UIK) UIManager.put(k, null);
        try { UIManager.setLookAndFeel(new javax.swing.plaf.metal.MetalLookAndFeel()); } catch (Exception e) { }
        if (!cl) {
            Color fld = W.dark ? new Color(0x0e1218) : Color.white;
            Object[][] kv = {{"Panel.background", W.BG}, {"OptionPane.background", W.BG}, {"OptionPane.messageForeground", W.FG}, {"Label.foreground", W.FG}, {"Label.background", W.BG},
                {"TextField.background", fld}, {"TextField.foreground", W.FG}, {"TextField.caretForeground", W.AC}, {"TextArea.background", fld}, {"TextArea.foreground", W.FG}, {"TextArea.caretForeground", W.AC},
                {"PasswordField.background", fld}, {"PasswordField.foreground", W.FG}, {"CheckBox.background", W.BG}, {"CheckBox.foreground", W.FG}, {"Button.background", W.CHIP}, {"Button.foreground", W.FG},
                {"ComboBox.background", W.CHIP}, {"ComboBox.foreground", W.FG}, {"List.background", fld}, {"List.foreground", W.FG}, {"Spinner.background", W.CHIP},
                {"FormattedTextField.background", fld}, {"FormattedTextField.foreground", W.FG},
                {"PopupMenu.border", BorderFactory.createLineBorder(W.CHIP, 4)}, {"PopupMenu.background", W.CHIP}, {"MenuItem.selectionBackground", W.HOT}, {"MenuItem.selectionForeground", W.AC},
                {"ScrollPane.background", W.BG}, {"Viewport.background", W.BG}};
            for (Object[] x : kv) UIManager.put(x[0], x[1]);
            javax.swing.plaf.FontUIResource fu = new javax.swing.plaf.FontUIResource(W.UI);
            for (String k : new String[]{"Label.font", "Button.font", "TextField.font", "TextArea.font", "CheckBox.font", "ComboBox.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont", "ToolTip.font"}) UIManager.put(k, fu);
        }
        Container cp = f.getContentPane();
        cp.removeAll();
        cp.setLayout(new BorderLayout());

        int fs = num("fs", 16);
        String own = set.getProperty("font", "").replace("'", "");
        String sans = own.length() > 0 ? own : cl ? "SansSerif" : W.SANS, mono = cl ? "Monospaced" : W.MONO;
        final StyleSheet ss = new StyleSheet();
        ss.addStyleSheet(BASE);
        ss.addRule("body{font-family:'" + sans + "';font-size:" + fs + "pt} pre{font-family:'" + mono + "';font-size:" + Math.max(9, fs - 3) + "pt} h1{font-size:" + (fs + 10) + "pt;margin-bottom:6px} h2{font-size:" + (fs + 3) + "pt;margin-top:14px} h3{font-size:" + (fs + 1) + "pt} p{margin-top:4px;margin-bottom:4px}" + (cl ? "" : " a{text-decoration:none}"));
        view.setEditorKit(new HTMLEditorKit() { public StyleSheet getStyleSheet() { return ss; } });

        JPanel top = new JPanel(new BorderLayout());
        if (cl) {
            bar = new JTextField();
            cbk = new JButton("<"); cbk.addActionListener(e -> back());
            cfw = new JButton(">"); cfw.addActionListener(e -> fwd());
            JButton hm = new JButton("Home"); hm.addActionListener(e -> go(home()));
            final JButton more = new JButton("Menu");
            final JPopupMenu menu = menu();
            more.addActionListener(e -> menu.show(more, 0, more.getHeight()));
            JPanel l = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
            l.add(cbk); l.add(cfw); l.add(hm);
            JPanel row = new JPanel(new BorderLayout(4, 0));
            row.add(l, BorderLayout.WEST); row.add(bar, BorderLayout.CENTER); row.add(more, BorderLayout.EAST);
            row.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            strip.setLayout(new FlowLayout(FlowLayout.LEFT, 2, 2));
            strip.setBackground(UIManager.getColor("Panel.background"));
            strip.setBorder(null);
            top.add(strip, BorderLayout.NORTH);
            top.add(row, BorderLayout.CENTER);
        } else {
            bar = new W.Field();
            bk = new W.Btn("\u2039", () -> back());
            fw = new W.Btn("\u203a", () -> fwd());
            star = new W.Btn("\u2606", () -> star());
            star.setFont(W.UI.deriveFont(20f));
            final JPopupMenu menu = menu();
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
            strip.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 0));
            strip.setBackground(W.BAR);
            strip.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
            top.add(strip, BorderLayout.NORTH);
            top.add(row, BorderLayout.CENTER);
            top.add(lb, BorderLayout.SOUTH);
        }
        bar.addActionListener(e -> { view.requestFocusInWindow(); go(fix(bar.getText().trim())); });

        sc = new JScrollPane(view);
        sc.setBorder(null);
        sc.getVerticalScrollBar().setUnitIncrement(24);
        if (!cl) {
            sc.getVerticalScrollBar().setUI(new W.Thin());
            sc.getHorizontalScrollBar().setUI(new W.Thin());
            sc.getVerticalScrollBar().setPreferredSize(new Dimension(12, 0));
        }
        final JScrollPane s2 = sc;
        sc.getViewport().addComponentListener(new ComponentAdapter() { public void componentResized(ComponentEvent e) { pad(s2); } });

        // find bar (Ctrl+F)
        findBar.removeAll();
        findBar.setBackground(cl ? UIManager.getColor("Panel.background") : W.BAR);
        findBar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        JLabel fl = new JLabel("Find");
        for (ActionListener a : findField.getActionListeners()) findField.removeActionListener(a);
        findField.addActionListener(e -> findNext());
        findField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "esc");
        findField.getActionMap().put("esc", new AbstractAction() { public void actionPerformed(ActionEvent e) { endFind(); } });
        findField.setBackground(UIManager.getColor("TextField.background"));
        findField.setForeground(UIManager.getColor("TextField.foreground"));
        findField.setCaretColor(UIManager.getColor("TextField.caretForeground"));
        JPanel fr = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fr.setOpaque(false);
        fr.add(fl); fr.add(findField); fr.add(findCount);
        findBar.add(fr, BorderLayout.CENTER);
        findBar.setVisible(false);
        hint.setFont(W.UI.deriveFont(12f));
        hint.setForeground(cl ? Color.darkGray : W.DIM);
        hint.setOpaque(true);
        hint.setBackground(cl ? UIManager.getColor("Panel.background") : W.BAR);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(findBar, BorderLayout.NORTH);
        bottom.add(hint, BorderLayout.SOUTH);
        bottom.add(ircIn, BorderLayout.CENTER);
        ircIn.setFont(W.UI.deriveFont(14f));
        ircIn.setBackground(cl ? Color.white : W.BAR);
        ircIn.setForeground(cl ? Color.black : W.FG);
        ircIn.setCaretColor(cl ? Color.black : W.FG);
        ircIn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        ircIn.setVisible(t != null && t.irc != null);
        if (ircIn.getActionListeners().length == 0) ircIn.addActionListener(e -> { if (t != null && t.irc != null) t.irc.say(ircIn.getText()); ircIn.setText(""); });

        cp.setBackground(cl ? Color.white : W.BG);
        cp.add(top, BorderLayout.NORTH);
        cp.add(sc, BorderLayout.CENTER);
        cp.add(bottom, BorderLayout.SOUTH);
        SwingUtilities.updateComponentTreeUI(f);
        f.revalidate();
        f.repaint();
        if (t != null) show(t);
    }

    /** keep the text column readable: at most ~780 px wide, centred */
    void pad(JScrollPane s) {
        int p = classic() ? 10 : Math.max(24, (s.getViewport().getWidth() - 780) / 2);
        view.setBorder(BorderFactory.createEmptyBorder(classic() ? 6 : 18, p, 40, p));
    }

    JPopupMenu menu() {
        JPopupMenu m = new JPopupMenu();
        boolean cl = classic();
        Object[][] it = {
            {"New tab", (Runnable) () -> newTab(home())}, {"Close tab", (Runnable) () -> close(t)}, null,
            {"Bookmark this page", (Runnable) () -> star()}, {"Bookmarks", (Runnable) () -> go("about:bookmarks")}, {"History", (Runnable) () -> go("about:history")},
            {"Subscribe / unsubscribe", (Runnable) () -> subscribe()}, {"Feeds", (Runnable) () -> go("about:feeds")}, null,
            {"Find in page", (Runnable) () -> find()}, {"Reload", (Runnable) () -> reload()}, {"Save page to file", (Runnable) () -> savePage()},
            {"Copy link", (Runnable) () -> copy(cur)}, {"Set as home page", (Runnable) () -> { set.setProperty("home", cur == null ? "" : clean(cur)); saveSet(); }}, null,
            {"Upload here (Titan)", (Runnable) () -> titanHere()}, {"Send Misfin mail", (Runnable) () -> go("misfin://")}, null,
            {"Settings", (Runnable) () -> settings()}};
        for (Object[] x : it) {
            if (x == null) { m.addSeparator(); continue; }
            final Runnable r = (Runnable) x[1];
            if (cl) { JMenuItem i = new JMenuItem((String) x[0]); i.addActionListener(e -> r.run()); m.add(i); }
            else m.add(W.item((String) x[0], r));
        }
        return m;
    }

    void copy(String s) { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(s == null ? "" : s), null); }
    void back() { if (!t.back.isEmpty()) { keep(t); t.fwd.add(cur); String u = t.back.remove(t.back.size() - 1); if (!cached(t, u)) load(t, u); } }
    void fwd() { if (!t.fwd.isEmpty()) { keep(t); t.back.add(cur); String u = t.fwd.remove(t.fwd.size() - 1); if (!cached(t, u)) load(t, u); } }

    // pages already seen in a tab come back from memory: back and forward never re-send a request
    void keep(Tab x) {
        if (x.url == null || x.html == null || x.to || x.busy || x.irc != null) return;
        if (x == t && sc != null) x.y = sc.getViewport().getViewPosition().y;
        if (x.pc.put(x.url, new Object[]{x.title, x.html, x.bg, x.mime, x.raw, x.y}) == null) x.pk.add(x.url);
        if (x.pk.size() > 24) x.pc.remove(x.pk.remove(0));
    }

    boolean cached(Tab x, String u) {
        Object[] c = x.pc.get(u);
        if (c == null) return false;
        x.gen++;
        x.busy = false;
        x.to = false;
        x.url = u;
        x.title = (String) c[0];
        x.html = (String) c[1];
        x.bg = (String) c[2];
        x.mime = (String) c[3];
        x.raw = (byte[]) c[4];
        x.y = (Integer) c[5];
        if (x == t) show(x); else strip();
        return true;
    }
    void reload() { if (cur != null) { t.pc.remove(cur); load(t, cur); } }
    void star() {
        if (cur == null || cur.startsWith("about:")) return;
        String u = clean(cur);
        if (bm.containsKey(u)) bm.remove(u); else bm.put(u, t.title);
        saveList("bookmarks", bm);
        upd();
    }
    void subscribe() {
        if (cur == null || cur.startsWith("about:")) return;
        String u = clean(cur);
        boolean had = sub.remove(u) != null;
        if (!had) sub.put(u, t.title);
        saveList("sub", sub);
        msg(had ? "Unsubscribed from " + t.title : "Subscribed to " + t.title + ". New posts show up in Feeds.");
    }
    void titanHere() {
        String u = cur == null ? "" : cur;
        if (u.startsWith("gemini://")) u = "titan://" + u.substring(9);
        String a = JOptionPane.showInputDialog(f, "Titan URL to upload to", u);
        if (a != null && a.trim().length() > 0) titan(a.trim());
    }
    void msg(String s) { JOptionPane.showMessageDialog(f, s, "tsubu", JOptionPane.PLAIN_MESSAGE); }

    final LinkedHashMap<String, String> bm = new LinkedHashMap<>(), hi = new LinkedHashMap<>(), sub = new LinkedHashMap<>();

    void upd() {
        if (classic()) { if (cbk != null) { cbk.setEnabled(!t.back.isEmpty()); cfw.setEnabled(!t.fwd.isEmpty()); } return; }
        bk.live(!t.back.isEmpty());
        fw.live(!t.fwd.isEmpty());
        star.setText(cur != null && bm.containsKey(clean(cur)) ? "\u2605" : "\u2606");
    }

    void loadList(String n, Map<String, String> m) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(DIR, n)), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) { int i = l.indexOf(' '); if (i > 0) m.put(l.substring(0, i), l.substring(i + 1)); }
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
        if (u.indexOf("://") < 0 && !u.startsWith("about:") && !u.startsWith("mailto:")) u = "gemini://" + u;
        return u;
    }

    // ---- tabs ----
    void newTab(String u) {
        Tab x = new Tab();
        tabs.add(tabs.indexOf(t) + 1, x);
        show(x);
        load(x, u, true);
    }

    void close(Tab x) {
        if (x.irc != null) { x.irc.quit(null); x.irc = null; }
        int i = tabs.indexOf(x);
        tabs.remove(x);
        if (tabs.isEmpty()) { t = null; newTab(home()); return; }
        if (x == t) show(tabs.get(Math.max(0, i - 1)));
        else strip();
    }

    void show(Tab x) {
        if (t != null && t != x && sc != null) t.y = sc.getViewport().getViewPosition().y;
        t = x;
        cur = x.url;
        bar.setText(x.url == null ? "" : x.url);
        f.setTitle(x.title + " - tsubu");
        if (x.stale && x.url != null) { x.stale = false; strip(); load(x, x.url); return; }
        view.setText(x.html == null ? "" : x.html);
        Color c = classic() ? Color.white : W.BG;
        if (x.bg != null && !classic()) { int v = col(x.bg); if (v != 0) c = new Color(v & 0xffffff); }
        view.setBackground(c);
        sc.getViewport().setBackground(c);
        pad(sc);
        final int y = x.y;
        SwingUtilities.invokeLater(() -> sc.getViewport().setViewPosition(new Point(0, x.irc != null ? Integer.MAX_VALUE / 2 : y)));
        ircIn.setVisible(x.irc != null);
        ircIn.getParent().revalidate();
        if (x.irc != null) ircIn.requestFocusInWindow();
        lb.busy(x.busy);
        strip();
        upd();
        if (findBar.isVisible()) mark();
    }

    void strip() {
        strip.removeAll();
        boolean cl = classic();
        for (final Tab x : tabs) {
            if (cl) {
                String s = x.title.length() > 22 ? x.title.substring(0, 21) + "\u2026" : x.title;
                JToggleButton b = new JToggleButton(s + "  \u00d7", x == t);
                b.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { if (SwingUtilities.isMiddleMouseButton(e) || e.getX() > b.getWidth() - 22) close(x); else show(x); } });
                strip.add(b);
            } else {
                final W.Tab c = new W.Tab(x.title, x == t);
                c.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isMiddleMouseButton(e) || e.getX() > c.getWidth() - 26) close(x); else show(x);
                } });
                strip.add(c);
            }
        }
        if (cl) { JButton p = new JButton("+"); p.addActionListener(e -> newTab(home())); strip.add(p); }
        else {
            W.Btn plus = new W.Btn("+", () -> newTab(home()));
            plus.setPreferredSize(new Dimension(30, 30));
            plus.setFont(W.UI.deriveFont(20f));
            strip.add(plus);
        }
        strip.revalidate();
        strip.repaint();
    }

    // ---- loading ----
    void go(String u) {
        load(t, u, true);
    }

    /** a stream still coming in (chat): show it as it grows, stick to the bottom; stop once the tab is left or reloaded */
    @Override protected boolean part(byte[] b, String m, String u, boolean s) {
        Object[] v = LV.get();
        if (v == null) return true;
        final Tab x = (Tab) v[0];
        final int g = (Integer) v[1];
        if (g != x.gen || x != t) return false;
        if (b == null) return true;
        final String h;
        try { h = body(b, m, u, s, new String[5], null); } catch (Exception e) { return true; }
        ui(() -> {
            if (g != x.gen || x != t) return;
            boolean end = x.busy || sc.getVerticalScrollBar().getValue() + sc.getViewport().getHeight() + 80 >= view.getHeight();
            x.busy = false;
            x.url = u;
            x.html = h;
            bar.setText(u);
            view.setText(h);
            lb.busy(true);
            if (end) ui(() -> sc.getViewport().setViewPosition(new Point(0, Math.max(0, view.getHeight() - sc.getViewport().getHeight()))));
        });
        return true;
    }

    void load(Tab x, String u) { load(x, u, false); }

    void load(final Tab x, final String u, final boolean push) {
        keep(x);
        if (x.irc != null) { x.irc.quit(null); x.irc = null; }
        if (u.startsWith("irc://") || u.startsWith("ircs://")) { irc(x, u, push); return; }
        final String from = x.url;
        final boolean[] pushed = {false};
        final int g = ++x.gen;
        x.busy = true;
        if (x == t) { bar.setText(u); lb.busy(true); }
        new Thread(() -> {
            String[] fin = {u, null, null, null, null};
            String r;
            TL.remove();
            LV.set(new Object[]{x, g});
            try { r = fetch(u, 0, fin); }
            catch (Throwable e) {
                String m = String.valueOf(e.getMessage());
                if (m.startsWith("PIN\n")) { final String[] p = m.split("\n"); r = null; SwingUtilities.invokeLater(() -> pinChanged(x, u, p)); }
                else r = text("Error: " + e);
            }
            final String page = r;
            final Object[] rb = TL.get();
            SwingUtilities.invokeLater(() -> {
                if (g != x.gen) return;
                x.busy = false;
                if (page == null) { if (x == t) show(x); return; }
                x.to = false;
                if (push && !pushed[0] && from != null && !from.equals(fin[0])) { x.back.add(from); x.fwd.clear(); }
                x.url = fin[0];
                x.title = fin[1] != null ? fin[1] : clean(x.url).replaceFirst("^[a-z]+://", "");
                x.html = page;
                x.bg = fin[2];
                x.raw = rb == null ? null : (byte[]) rb[0];
                x.mime = rb == null ? null : (String) rb[1];
                x.y = 0;
                if (!x.url.startsWith("about:") && !SECRET.contains(x.url)) { hi.remove(x.url); hi.put(x.url, x.title); while (hi.size() > 300) hi.remove(hi.keySet().iterator().next()); saveList("history", hi); }
                if (x == t) show(x); else strip();
            });
        }).start();
        // nothing after 1 s: blank page; nothing after 5 s: give up and show the timeout page
        javax.swing.Timer a1 = new javax.swing.Timer(1000, e -> { if (g == x.gen && x.busy && x == t) view.setText(""); });
        javax.swing.Timer a5 = new javax.swing.Timer(5000, e -> {
            if (g != x.gen || !x.busy) return;
            // an answer that turns up later still replaces this page (same gen)
            x.busy = false;
            x.to = true;
            if (push && from != null && !from.equals(u)) { x.back.add(from); x.fwd.clear(); pushed[0] = true; }
            x.url = u;
            x.title = "Timed out";
            x.html = gem(timedOut(u), u, false, new String[5], null);
            x.bg = null;
            x.raw = null;
            x.mime = null;
            x.y = 0;
            if (x == t) show(x); else strip();
        });
        a1.setRepeats(false); a5.setRepeats(false); a1.start(); a5.start();
    }

    /** an IRC channel lives in its tab: the page is the chat log, the box under it sends */
    void irc(final Tab x, String u, boolean push) {
        x.gen++;
        x.busy = false;
        x.to = false;
        if (push && x.url != null && !x.url.equals(u)) { x.back.add(x.url); x.fwd.clear(); }
        x.url = u;
        x.raw = null;
        x.mime = null;
        x.bg = null;
        x.y = 0;
        hi.remove(u); hi.put(u, u); saveList("history", hi);
        final StringBuilder lg = x.log;
        lg.setLength(0);
        String n = set.getProperty("nick");
        if (n == null) { set.setProperty("nick", n = "tsubu" + (100 + new Random().nextInt(900))); saveSet(); }
        final t.c.Irc[] me = {null};
        me[0] = x.irc = new t.c.Irc(this, u, n) {
            protected void line(String who, String msg, int k) {
                java.util.Calendar c = java.util.Calendar.getInstance();
                StringBuilder s = new StringBuilder("<div><font color='#888888'>").append(String.format("%02d:%02d", c.get(11), c.get(12))).append("</font> ");
                if (who == null) s.append("<i><font color='#888888'>").append(esc(msg)).append("</font></i>");
                else s.append("<b><font color='").append(k == 2 ? (classic() ? "#000000" : W.hex(W.FG)) : accent()).append("'>").append(k == 3 ? "* " : "").append(esc(who)).append("</font></b> ").append(k == 4 ? "<b>" + esc(msg) + "</b>" : esc(msg));
                s.append("</div>");
                ui(() -> {
                    if (x.irc != me[0]) return;
                    lg.append(s);
                    if (lg.length() > 120000) lg.delete(0, Math.max(0, lg.indexOf("<div", lg.length() - 90000)));
                    x.html = page("<div style='font-family:" + W.UI.getFamily() + "'>" + lg + "</div>", null);
                    if (x == t) { boolean end = sc.getVerticalScrollBar().getValue() + sc.getViewport().getHeight() + 80 >= view.getHeight(); view.setText(x.html); if (end) SwingUtilities.invokeLater(() -> sc.getViewport().setViewPosition(new Point(0, Math.max(0, view.getHeight() - sc.getViewport().getHeight())))); }
                });
            }
        };
        x.title = x.irc.chan != null ? x.irc.chan : x.irc.host;
        x.html = page("", null);
        if (x == t) show(x); else strip();
        x.irc.start();
    }

    void pinChanged(Tab x, String u, String[] p) {
        if (JOptionPane.showConfirmDialog(f, "The certificate of " + p[1] + " has changed.\n\nPinned: " + p[2] + "\nNow:    " + p[3] + "\n\nTrust the new one?", "Certificate changed", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
            pin(p[1], p[3]);
            load(x, u, true);
        } else { x.busy = false; if (x == t) lb.busy(false); }
    }

    // ---- inline images ----
    boolean inlineImg(String u) { return (isImg(u) && !u.startsWith("http")) || gimg(u); }

    String imgTag(byte[] b) { return imgTag(b, 760); }

    String imgTag(byte[] b, int mw) {
        try {
            try (javax.imageio.stream.ImageInputStream is = javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(b))) {
                Iterator<javax.imageio.ImageReader> rs = javax.imageio.ImageIO.getImageReaders(is);
                if (!rs.hasNext()) return null;
                javax.imageio.ImageReader rd = rs.next();
                rd.setInput(is);
                long px = (long) rd.getWidth(0) * rd.getHeight(0);
                rd.dispose();
                if (px > 24000000) return null; // decoding it could run out of memory
            }
            java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(new ByteArrayInputStream(b));
            if (im == null) return null;
            File tf = File.createTempFile("tsubu", ".img");
            tf.deleteOnExit();
            try (OutputStream o = new FileOutputStream(tf)) { o.write(b); }
            int w = im.getWidth(), h = im.getHeight();
            if (w > mw) { h = h * mw / w; w = mw; }
            return "<img src='" + tf.toURI() + "' width='" + w + "' height='" + h + "'>";
        } catch (Throwable e) { return null; }
    }

    void img(final Tab x, final String u) {
        lb.busy(true);
        new Thread(() -> {
            String tag = null;
            try { byte[] b = raw(u); if (b != null) tag = imgTag(b); } catch (Exception e) { }
            final String tg = tag;
            SwingUtilities.invokeLater(() -> {
                lb.busy(x.busy);
                if (tg == null) { go(u); return; }
                String h = x.html, k = "href=\"" + esc(u) + "\"", k2 = "href='" + esc(u) + "'";
                int i = h.indexOf(k2); if (i < 0) i = h.indexOf(k);
                if (i < 0) return;
                int e = h.indexOf("</a>", i);
                if (e < 0) return;
                e += 4;
                boolean pre = h.lastIndexOf("<pre", i) > h.lastIndexOf("</pre>", i);
                if (pre) { int nl = h.indexOf('\n', e); e = nl < 0 ? e : nl + 1; }
                else { int pe = h.indexOf("</p>", e); if (pe >= 0) e = pe + 4; }
                x.html = h.substring(0, e) + (pre ? tg + "\n" : "<p>" + tg + "</p>") + h.substring(e);
                if (x == t) { x.y = sc.getViewport().getViewPosition().y; show(x); }
            });
        }).start();
    }

    // ---- find in page ----
    int findAt = -1;
    void find() {
        findBar.setVisible(true);
        f.revalidate();
        findField.requestFocusInWindow();
        findField.selectAll();
    }
    void endFind() { findBar.setVisible(false); view.getHighlighter().removeAllHighlights(); view.requestFocusInWindow(); f.revalidate(); }
    String docText() { try { return low(view.getDocument().getText(0, view.getDocument().getLength())); } catch (Exception e) { return ""; } }
    void mark() {
        view.getHighlighter().removeAllHighlights();
        String q = low(findField.getText());
        if (q.length() == 0) { findCount.setText(""); return; }
        String d = docText();
        javax.swing.text.Highlighter.HighlightPainter all = new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(new Color(W.AC.getRed(), W.AC.getGreen(), W.AC.getBlue(), 90));
        javax.swing.text.Highlighter.HighlightPainter one = new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(W.AC);
        int n = 0, idx = 0, me = 0;
        for (int i = d.indexOf(q); i >= 0 && n < 1000; i = d.indexOf(q, i + q.length())) {
            n++;
            if (i == findAt) me = n;
            try { view.getHighlighter().addHighlight(i, i + q.length(), i == findAt ? one : all); } catch (Exception e) { }
        }
        findCount.setText(n == 0 ? "no matches" : (me > 0 ? me + " / " : "") + n);
    }
    void findNext() {
        String q = low(findField.getText());
        String d = docText();
        int i = d.indexOf(q, findAt + 1);
        if (i < 0) i = d.indexOf(q);
        findAt = i;
        mark();
        if (i >= 0) try {
            Rectangle r = view.modelToView2D(i).getBounds();
            r.y -= 120; r.height += 240;
            view.scrollRectToVisible(r);
        } catch (Exception e) { }
    }

    // ---- save page ----
    void savePage() {
        if (t == null || (t.raw == null && t.html == null)) return;
        String n = cur == null ? "page" : cur.replaceAll("[?#].*", "").replaceAll(".*/", "");
        if (n.length() == 0) n = "index.gmi";
        JFileChooser c = new JFileChooser();
        c.setSelectedFile(new File(n));
        if (c.showSaveDialog(f) != JFileChooser.APPROVE_OPTION) return;
        try (OutputStream o = new FileOutputStream(c.getSelectedFile())) {
            o.write(t.raw != null ? t.raw : view.getText().getBytes("UTF-8"));
        } catch (Exception e) { msg("Could not save: " + e.getMessage()); }
    }

    // ---- turning text into HTML ----
    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }

    String pfx() { return night() ? "dark-" : "light-"; }
    String accent() { return W.hex(W.AC); }

    String page(String inner, HashMap<String, String> gs) {
        boolean cl = classic();
        String bg = cl ? "#ffffff" : W.hex(W.BG), fg = cl ? "#000000" : W.hex(W.FG);
        if (gs != null && !cl) {
            if (gs.get(pfx() + "back-color") != null) bg = gs.get(pfx() + "back-color");
            if (gs.get(pfx() + "font-color") != null) fg = gs.get(pfx() + "font-color");
        }
        return "<html><body bgcolor='" + esc(bg) + "' text='" + esc(fg) + "'>" + inner + "</body></html>";
    }

    /** link text in the accent colour, or the capsule's => colour */
    String lk(String s, HashMap<String, String> gs) {
        if (classic()) return s;
        String c = gs != null && gs.get("=>" + pfx() + "font-color") != null ? gs.get("=>" + pfx() + "font-color") : accent();
        return "<font color='" + esc(c) + "'>" + s + "</font>";
    }

    String st(HashMap<String, String> gs, String tag) {
        if (gs == null || classic()) return "";
        StringBuilder s = new StringBuilder();
        if (tag.length() > 0 && gs.get(tag + pfx() + "font-color") != null) s.append("color:").append(gs.get(tag + pfx() + "font-color")).append(';');
        String v = gs.get(tag + "family");
        if (v != null && !v.equals("system")) s.append("font-family:").append(v.equals("cjk-serif") ? "serif" : v.equals("monospace") ? W.MONO : v).append(';');
        if ("bold".equals(gs.get(tag + "weight"))) s.append("font-weight:bold;");
        if ("italic".equals(gs.get(tag + "slant"))) s.append("font-style:italic;");
        v = gs.get(tag + "align");
        if ("center".equals(v) || "right".equals(v)) s.append("text-align:").append(v).append(';');
        return s.length() == 0 ? "" : " style='" + esc(s.toString()) + "'";
    }

    /** text with ANSI SGR colours turned into font tags, everything else escaped */
    static String ansi(String s) {
        if (s.indexOf(27) < 0) return esc(s);
        StringBuilder o = new StringBuilder(), run = new StringBuilder();
        int fgc = -1, bgc = -1;
        boolean bold = false;
        for (int i = 0; i <= s.length(); i++) {
            if (i < s.length() && s.charAt(i) != 27) { run.append(s.charAt(i)); continue; }
            if (run.length() > 0) {
                String r = esc(run.toString());
                if (bold) r = "<b>" + r + "</b>";
                if (fgc >= 0) r = "<font color='" + String.format("#%06x", fgc) + "'>" + r + "</font>";
                if (bgc >= 0) r = "<span style='background-color:" + String.format("#%06x", bgc) + "'>" + r + "</span>";
                o.append(r);
                run.setLength(0);
            }
            if (i >= s.length()) break;
            int j = i + 1;
            if (j < s.length() && s.charAt(j) == '[') { j++; while (j < s.length() && s.charAt(j) < '@') j++; }
            if (j >= s.length()) break;
            String a = s.substring(i + 1, j);
            boolean m = s.charAt(j) == 'm';
            i = j;
            if (!m) continue;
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
                    if (v == 38) fgc = c & 0xffffff; else bgc = c & 0xffffff;
                }
            }
        }
        return o.toString();
    }

    String gemHtml(String s, String base, boolean spartan, HashMap<String, String> gs, String[] fin) {
        StringBuilder o = new StringBuilder();
        boolean pre = false;
        String h1 = gs != null && gs.get("#" + pfx() + "font-color") != null ? st(gs, "#") : classic() ? "" : " style='color:" + accent() + "'";
        for (String l : s.replace("\r", "").split("\n", -1)) {
            if (l.startsWith("```")) { o.append(pre ? "</pre>" : "<pre>"); pre = !pre; continue; }
            if (pre) { o.append(ansi(l)).append('\n'); continue; }
            if (l.startsWith("\uE004")) {
                // a picture inside a Scrolldoc, at most a third of the page
                int k = l.indexOf(' ');
                byte[] b = PKG.get(k < 0 ? l.substring(1) : l.substring(1, k));
                String tg = b == null ? null : imgTag(b, 250);
                o.append("<p>").append(tg != null ? tg : esc(k < 0 ? "" : l.substring(k + 1))).append("</p>");
                continue;
            }
            if (l.startsWith("=>") || (spartan && l.startsWith("=:"))) {
                String r = l.substring(2).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String url = r.substring(0, sp), lab = r.substring(sp).trim();
                if (url.length() == 0) continue;
                if (lab.length() == 0) lab = url;
                String full = res(base, url);
                if (l.charAt(1) == ':') INP.put(full, lab);
                String g = l.charAt(1) == ':' ? "\u270e " : inlineImg(full) ? "\u25a3 " : full.matches("^(https?|mailto|ftp)s?:.*") ? "\u2197 " : "\u2192 ";
                o.append("<p" + st(gs, "=>") + ">" + g + "<a href='").append(esc(full)).append("'>").append(lk(esc(lab), gs)).append("</a></p>");
            } else if (l.startsWith("###")) o.append("<h3" + st(gs, "###") + ">").append(esc(l.substring(3).trim())).append("</h3>");
            else if (l.startsWith("##")) o.append("<h2" + st(gs, "##") + ">").append(esc(l.substring(2).trim())).append("</h2>");
            else if (l.startsWith("#")) {
                String tt = l.substring(1).trim();
                if (fin != null && fin[1] == null) fin[1] = tt;
                o.append("<h1" + h1 + ">").append(esc(tt)).append("</h1>");
            }
            else if (l.startsWith("* ")) o.append("<p" + st(gs, "*") + ">\u2022 ").append(il(esc(l.substring(2)))).append("</p>");
            else if (l.startsWith(">")) o.append("<p" + st(gs, ">") + "><i>").append(il(esc(l.substring(1).trim()))).append("</i></p>");
            else if (l.trim().length() == 0) o.append("<br>");
            else o.append("<p" + st(gs, "") + ">").append(il(esc(l))).append("</p>");
        }
        if (pre) o.append("</pre>");
        return page(o.toString(), gs);
    }

    /** Scrolltext strong / emphasis / code toggles (\uE001-3) as HTML */
    static String il(String s) {
        StringBuilder o = new StringBuilder();
        boolean[] on = new boolean[3];
        String[] t = {"b", "i", "code"};
        for (char c : s.toCharArray()) {
            int k = c - 0xE001;
            if (k >= 0 && k < 3) { o.append(on[k] ? "</" : "<").append(t[k]).append('>'); on[k] = !on[k]; }
            else o.append(c);
        }
        return o.toString();
    }

    // ---- Net: what the window provides ----
    protected String text(String s) { return page("<pre>" + esc(s) + "</pre>", null); }
    protected String mono(String s) { return page("<pre>" + ansi(s) + "</pre>", null); }
    protected String gem(String s, String base, boolean spartan, String[] fin, HashMap<String, String> gs) { return gemHtml(s, base, spartan, gs, fin); }

    protected String body(byte[] b, String mime, String u, boolean spartan, String[] fin, HashMap<String, String> gs) throws Exception {
        TL.set(new Object[]{b, mime});
        String m = mime == null ? "" : mime.toLowerCase();
        if (m.length() == 0) m = "text/gemini";
        String cs = "UTF-8";
        int i = m.indexOf("charset=");
        if (i >= 0) cs = m.substring(i + 8).split(";")[0].trim();
        if (m.startsWith("text/gemini")) return gem(new String(b, cs), u, spartan, fin, gs);
        if (m.startsWith("text/")) return mono(new String(b, cs));
        if (m.startsWith("image/")) { String tg = imgTag(b); if (tg != null) return page("<p>" + tg + "</p>", null); }
        for (byte x : b) if (x == 0) return text("(" + mime + ", " + b.length + " bytes \u2014 \u22ef > Save page to file)");
        return mono(new String(b, cs));
    }

    protected String gophermenu(String s) {
        StringBuilder o = new StringBuilder();
        for (String l : s.split("\n")) {
            String[] g = gopher(l);
            if (g == null) continue;
            String d = g[0].replace("\uFE0E", "");
            if (g[1] == null) { o.append(ansi(d)).append('\n'); continue; }
            o.append(g[2].replace("\uFE0E", "")).append(" <a href='").append(esc(g[1])).append("'>").append(lk(esc(d), null)).append("</a>");
            if (g[3] != null) o.append("  <a href='").append(esc(g[3])).append("'>").append(lk("\u24d8", null)).append("</a>");
            o.append('\n');
        }
        return page("<pre>" + o + "</pre>", null);
    }

    protected String nexdir(String s, String base) {
        StringBuilder o = new StringBuilder();
        for (String l : s.replace("\r", "").split("\n", -1)) {
            if (l.startsWith("=> ")) {
                String r = l.substring(2).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String u = r.substring(0, sp), lab = r.substring(sp).trim();
                o.append("\u2192 <a href='").append(esc(res(base, u))).append("'>").append(lk(esc(lab.length() == 0 ? u : lab), null)).append("</a>\n");
            } else o.append(ansi(l)).append('\n');
        }
        return page("<pre>" + o + "</pre>", null);
    }

    static String res0(String n) {
        try (InputStream in = Main.class.getResourceAsStream("/" + n)) { return in == null ? "" : new String(readAll(in), "UTF-8"); } catch (Exception e) { return ""; }
    }

    String feeds() {
        ArrayList<String> e = new ArrayList<>();
        for (Map.Entry<String, String> s : new ArrayList<>(sub.entrySet())) {
            String u = s.getKey(), name = s.getValue();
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
                        e.add(lab.substring(0, 10) + "\t" + res(u, r.substring(0, sp)) + "\t" + lab.substring(10).replaceFirst("^[\\s:\\-\u2013\u2014]+", "") + " \u00b7 " + name);
                }
            } catch (Exception x) { }
        }
        Collections.sort(e, Collections.reverseOrder());
        StringBuilder b = new StringBuilder("# Feeds\n");
        String last = "";
        for (int i = 0; i < e.size() && i < 150; i++) {
            String[] fl = e.get(i).split("\t");
            if (!fl[0].equals(last)) { b.append("\n### ").append(fl[0]).append('\n'); last = fl[0]; }
            b.append("=> ").append(fl[1]).append(' ').append(fl[2]).append('\n');
        }
        if (e.isEmpty()) b.append("\nNo entries. Open a gemlog and choose Subscribe from the \u22ef menu.\n");
        return b.toString();
    }

    protected String about(String u, String[] fin) {
        if (u.startsWith("about:forget?")) {
            String p = "about:forget?" + TOKEN + "&";
            if (!u.startsWith(p)) return text("This link has expired or did not come from tsubu.");
            pins.remove(u.substring(p.length())); savePins(); return text("Forgot certificate for " + u.substring(p.length()));
        }
        if (u.equals("about:bookmarks")) { fin[1] = "Bookmarks"; return gem("# Bookmarks\n\n" + (bm.isEmpty() ? "No bookmarks yet. Press \u2606 or Ctrl+D on a page.\n" : lst(bm, false)), u, false, fin, null); }
        if (u.equals("about:history")) { fin[1] = "History"; return gem("# History\n\n=> about:clearhistory?" + TOKEN + " Clear history\n\n" + lst(hi, true), u, false, fin, null); }
        if (u.equals("about:clearhistory?" + TOKEN)) { hi.clear(); saveList("history", hi); return text("History cleared."); }
        if (u.equals("about:feeds")) { fin[1] = "Feeds"; return gem(feeds(), u, false, fin, null); }
        fin[1] = "tsubu";
        HashMap<String, String> hs = pst(res0("home.gmi.style"));
        if (!classic()) fin[2] = hs.get(pfx() + "back-color");
        return gem(res0("home.gmi") + (bm.isEmpty() ? "" : "\n## bookmarks\n" + lst(bm, false)), u, false, fin, hs);
    }

    void ui(Runnable r) { SwingUtilities.invokeLater(r); }
    void idle() { if (t != null) { t.busy = false; lb.busy(false); bar.setText(cur == null ? "" : cur); } }

    protected void ask(final String p, final String u, final boolean secret, final boolean spartan) {
        ui(() -> {
            String a;
            if (secret) { JPasswordField pf = new JPasswordField(); a = JOptionPane.showConfirmDialog(f, new Object[]{p, pf}, "Input", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION ? new String(pf.getPassword()) : null; }
            else {
                JTextArea ta = new JTextArea(spartan ? 6 : 3, 44);
                ta.setLineWrap(true);
                // Spartan can send a whole file as the data block
                boolean sf = u.startsWith("spartan:");
                int r = JOptionPane.showOptionDialog(f, new Object[]{p, new JScrollPane(ta)}, "Input", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, sf ? new Object[]{"OK", "File\u2026", "Cancel"} : new Object[]{"OK", "Cancel"}, "OK");
                if (sf && r == 1) {
                    JFileChooser c = new JFileChooser();
                    try { if (c.showOpenDialog(f) == JFileChooser.APPROVE_OPTION) { tdata = java.nio.file.Files.readAllBytes(c.getSelectedFile().toPath()); go(u.replaceFirst("\\?.*", "")); return; } } catch (Exception x) { }
                    idle();
                    return;
                }
                a = r == 0 ? ta.getText() : null;
            }
            if (a == null) { idle(); return; }
            int q = u.indexOf('?');
            String b = q < 0 ? u : u.substring(0, q);
            if (u.startsWith("gopher:") && b.indexOf("%09") > 0) b = b.substring(0, b.indexOf("%09"));
            String to = u.startsWith("gopher:") ? b + "%09" + enc(a.replace('\n', ' ')) : b + "?" + enc(a);
            if (secret) SECRET.add(to);
            go(to);
        });
    }

    protected void newId(final String host, final String u, final String meta) {
        ui(() -> {
            idle();
            JTextField cn = new JTextField(20);
            if (JOptionPane.showConfirmDialog(f, new Object[]{meta, " ", "Create an identity for " + host + "?", "Name (CN)", cn}, "Certificate requested", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                Ids.create("id:" + host, cn.getText().trim().replaceAll("[,=+<>#;\"\\\\]", ""));
                load(t, u, true);
            } catch (Exception e) { msg("Could not create identity: " + e); }
        });
    }

    protected void gform(final String blk, final String u) {
        ui(() -> {
            idle();
            ArrayList<Object> rows = new ArrayList<>();
            final ArrayList<JTextField> fs = new ArrayList<>();
            for (String x : blk.split("\n")) {
                if (x.startsWith("+")) break;
                x = x.trim();
                int c = x.indexOf(':');
                if (c < 0) continue;
                String kind = x.substring(0, c);
                String[] q = x.substring(c + 1).trim().split("\t");
                if (!kind.startsWith("Ask") && !kind.equals("Choose") && !kind.equals("Select")) continue;
                String pr = q[0];
                JTextField e = kind.equals("AskP") ? new JPasswordField(30) : new JTextField(30);
                if (q.length > 1) { e.setText(q[1]); if (kind.equals("Choose")) { StringBuilder h = new StringBuilder(); for (int i = 1; i < q.length; i++) h.append(i > 1 ? " / " : "").append(q[i]); pr += "  (" + h + ")"; } }
                rows.add(pr); rows.add(e);
                fs.add(e);
            }
            if (JOptionPane.showConfirmDialog(f, rows.toArray(), "Gopher+ form", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            StringBuilder b = new StringBuilder();
            for (JTextField e : fs) b.append(e.getText().replace("\n", " ")).append("\r\n");
            gask = b.toString();
            go(u);
        });
    }

    protected void titan(final String u) {
        ui(() -> {
            idle();
            JTextArea ta = new JTextArea(14, 56);
            final String[] file = {null};
            final JButton pick = new JButton("Upload a file instead\u2026");
            pick.addActionListener(e -> {
                JFileChooser c = new JFileChooser();
                if (c.showOpenDialog(f) == JFileChooser.APPROVE_OPTION) { file[0] = c.getSelectedFile().getPath(); pick.setText(c.getSelectedFile().getName()); }
            });
            String tok = "";
            int ti = u.indexOf(";token=");
            if (ti >= 0) tok = u.substring(ti + 7).split(";")[0];
            JTextField tk = new JTextField(dec(tok), 20);
            if (JOptionPane.showConfirmDialog(f, new Object[]{"Text", new JScrollPane(ta), pick, "Token (if the server wants one)", tk}, "Upload to " + u.replaceAll(";.*", ""), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            String mime = "text/plain";
            try {
                if (file[0] != null) {
                    tdata = java.nio.file.Files.readAllBytes(new File(file[0]).toPath());
                    String pm = java.nio.file.Files.probeContentType(new File(file[0]).toPath());
                    if (pm != null) mime = pm; else if (file[0].endsWith(".gmi")) mime = "text/gemini";
                } else tdata = ta.getText().getBytes("UTF-8");
            } catch (Exception e) { msg("Could not read the file: " + e); return; }
            int q = u.indexOf(';');
            String tkn = tk.getText().trim();
            go((q < 0 ? u : u.substring(0, q)) + ";mime=" + mime + ";size=" + tdata.length + (tkn.length() > 0 ? ";token=" + enc(tkn) : ""));
        });
    }

    String mmsg;
    protected String misfinMsg(final String u) {
        if (mmsg != null) { String m = mmsg; mmsg = null; return m; }
        ui(() -> {
            idle();
            JTextField to = new JTextField(u.length() > 9 ? u.substring(9) : "", 30);
            JTextArea ta = new JTextArea(10, 50);
            ta.setLineWrap(true);
            String from = Ids.list().contains("id:misfin") ? "From: " + Ids.who("id:misfin") : "No sender identity yet: import your Misfin PEM in Settings > Identities (host \"misfin\").";
            if (JOptionPane.showConfirmDialog(f, new Object[]{from, " ", "To (user@host)", to, "Message", new JScrollPane(ta)}, "Misfin mail", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            mmsg = ta.getText();
            go("misfin://" + to.getText().trim());
        });
        return null;
    }

    protected void external(final String u) {
        ui(() -> {
            idle();
            try {
                if (!u.matches("(?i)(https?://|mailto:).*")) throw new Exception("scheme not allowed");
                Desktop.getDesktop().browse(new java.net.URI(u));
            } catch (Exception e) { copy(u); msg("Can't open " + u + " here. The link is copied."); }
        });
    }

    void savePins() { try (OutputStream o = new FileOutputStream(new File(DIR, "pins"))) { pins.store(o, "tsubu TOFU pins"); } catch (Exception e) { } }
    protected String pin(String k) { return pins.getProperty(k); }
    protected void pin(String k, String fp) { pins.setProperty(k, fp); savePins(); }
    protected javax.net.ssl.KeyManager key(String al) { return Ids.km(al); }
    protected boolean gsOn() { return num("gs", 1) == 1; }
    protected int gsMode() { return num("gsm", 0); }
    protected boolean night() { return num("th", 0) != 1; }
    protected boolean styleNow() { return true; }

    // ---- settings window ----
    void settings() {
        final JDialog d = new JDialog(f, "Settings", true);
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(6, 4, 6, 12);
        final JSpinner fs = new JSpinner(new SpinnerNumberModel(num("fs", 16), 10, 30, 1));
        final JComboBox<String> th = new JComboBox<>(new String[]{"Auto (dark)", "Light", "Dark"});
        th.setSelectedIndex(Math.max(0, Math.min(2, num("th", 0))));
        final JComboBox<String> ac = new JComboBox<>(W.ACN);
        ac.setSelectedIndex(Math.max(0, Math.min(4, num("ac", 0))));
        final JCheckBox gs = new JCheckBox("Use Gemstyle when a capsule offers one", gsOn());
        final JCheckBox gsm = new JCheckBox("Also look for undeclared .gmi.style files", gsMode() == 1);
        final JCheckBox cl = new JCheckBox("Classic Swing look (plain Metal, default fonts)", classic());
        final JTextField hm = new JTextField(set.getProperty("home", ""), 26);
        final JComboBox<String> ff = new JComboBox<>(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        ff.insertItemAt("Auto", 0);
        ff.setSelectedIndex(0);
        ff.setSelectedItem(set.getProperty("font", "")); // stays on Auto when unset or no longer installed
        Object[][] rows = {{"Font", ff}, {"Text size", fs}, {"Theme", th}, {"Accent", ac}, {"Gemstyle", gs}, {"", gsm}, {"Look", cl}, {"Home page", hm}};
        int y = 0;
        for (Object[] r : rows) {
            c.gridx = 0; c.gridy = y; p.add(new JLabel((String) r[0]), c);
            c.gridx = 1; p.add((Component) r[1], c);
            y++;
        }
        JButton certs = new JButton("Known certificates\u2026"), ids = new JButton("Identities\u2026");
        certs.addActionListener(e -> certs(d));
        ids.addActionListener(e -> ids(d));
        JPanel more = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        more.add(certs); more.add(Box.createHorizontalStrut(8)); more.add(ids);
        c.gridx = 1; c.gridy = y++; p.add(more, c);
        JButton ok = new JButton("Save"), cancel = new JButton("Cancel");
        ok.addActionListener(e -> {
            set.setProperty("font", ff.getSelectedIndex() > 0 ? (String) ff.getSelectedItem() : "");
            set.setProperty("fs", String.valueOf(fs.getValue()));
            set.setProperty("th", String.valueOf(th.getSelectedIndex()));
            set.setProperty("ac", String.valueOf(ac.getSelectedIndex()));
            set.setProperty("gs", gs.isSelected() ? "1" : "0");
            set.setProperty("gsm", gsm.isSelected() ? "1" : "0");
            set.setProperty("cl", cl.isSelected() ? "1" : "0");
            set.setProperty("home", hm.getText().trim());
            saveSet();
            d.dispose();
            SC.clear();
            for (Tab x : tabs) x.stale = true;
            build();
        });
        cancel.addActionListener(e -> d.dispose());
        JPanel btn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btn.add(cancel); btn.add(ok);
        c.gridx = 0; c.gridy = y; c.gridwidth = 2; c.anchor = GridBagConstraints.EAST; c.insets = new Insets(16, 4, 0, 4);
        p.add(btn, c);
        d.setContentPane(p);
        d.getRootPane().setDefaultButton(ok);
        d.pack();
        d.setLocationRelativeTo(f);
        d.setVisible(true);
    }

    void certs(Window w) {
        final DefaultListModel<String> m = new DefaultListModel<>();
        TreeSet<String> ks = new TreeSet<>(pins.stringPropertyNames());
        for (String k : ks) m.addElement(k);
        final JList<String> l = new JList<>(m);
        l.setVisibleRowCount(12);
        Object[] opt = {"Forget selected", "Close"};
        int r = JOptionPane.showOptionDialog(w, new Object[]{"Certificates trusted on first use (host:port)", new JScrollPane(l)}, "Known certificates", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opt, opt[1]);
        if (r == 0 && l.getSelectedValuesList().size() > 0) { for (String k : l.getSelectedValuesList()) pins.remove(k); savePins(); certs(w); }
    }

    boolean sure(Window w, String s) { return JOptionPane.showConfirmDialog(w, s, "tsubu", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION; }

    void ids(Window w) {
        final DefaultListModel<String> m = new DefaultListModel<>();
        for (String a : Ids.list()) m.addElement(a.replaceFirst("^id:", "") + "  \u2014  " + Ids.who(a));
        final JList<String> l = new JList<>(m);
        l.setVisibleRowCount(8);
        Object[] opt = {"New\u2026", "Import PEM\u2026", "Delete selected", "Close"};
        int r = JOptionPane.showOptionDialog(w, new Object[]{"Client certificates, by host (\"misfin\" = Misfin sender)", new JScrollPane(l)}, "Identities", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opt, opt[3]);
        try {
            if (r == 0) {
                JTextField h = new JTextField(cur != null && cur.startsWith("gemini://") ? cur.substring(9).replaceAll("[/:].*", "") : "", 24), cn = new JTextField(20);
                if (JOptionPane.showConfirmDialog(w, new Object[]{"Host", h, "Name (CN)", cn}, "New identity", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION && h.getText().trim().length() > 0)
                    if (!Ids.list().contains("id:" + h.getText().trim()) || sure(w, "Replace the existing identity? The old key cannot be recovered."))
                    Ids.create("id:" + h.getText().trim(), cn.getText().trim().replaceAll("[,=+<>#;\"\\\\]", ""));
                ids(w);
            } else if (r == 1) {
                JFileChooser c = new JFileChooser();
                if (c.showOpenDialog(w) == JFileChooser.APPROVE_OPTION) {
                    String pem = new String(java.nio.file.Files.readAllBytes(c.getSelectedFile().toPath()), "UTF-8");
                    String h = JOptionPane.showInputDialog(w, "Use it for which host? (\"misfin\" = sender for Misfin mail)", "misfin");
                    if (h != null && h.trim().length() > 0 && (!Ids.list().contains("id:" + h.trim()) || sure(w, "Replace the existing identity? The old key cannot be recovered."))) msg("Imported identity: " + Ids.importPem(pem, "id:" + h.trim()));
                }
                ids(w);
            } else if (r == 2 && l.getSelectedIndex() >= 0) {
                java.util.List<String> al = Ids.list();
                if (sure(w, "Delete the selected identities? The keys cannot be recovered.")) for (int i : l.getSelectedIndices()) Ids.delete(al.get(i));
                ids(w);
            }
        } catch (Exception e) { msg("Identity error: " + e); }
    }
}
