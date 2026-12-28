package t.d;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Small hand-drawn widgets so the desktop window looks like the Android app, not like Swing. */
final class W {
    static Color BG = new Color(0x141a22), BAR = new Color(0x10151c), CHIP = new Color(0x1f2733),
        FG = new Color(0xd9d2c0), DIM = new Color(0x7d8794), AC = new Color(0xf2c46b), HOT = new Color(0x2a3442);
    static final int[] AN = {0xf2c46b, 0x7cb7ff, 0x7ad69a, 0xff8fb3, 0xc3a6ff}, AD = {0xa14f00, 0x1f5fbf, 0x1d7a3e, 0xb0306a, 0x6a3fc0};
    static final String[] ACN = {"Amber", "Blue", "Green", "Pink", "Violet"};
    static boolean dark = true;

    /** the same two palettes as the Android app */
    static void theme(boolean d, int a) {
        dark = d;
        a = Math.max(0, Math.min(4, a));
        if (d) { BG = new Color(0x141a22); BAR = new Color(0x10151c); CHIP = new Color(0x1f2733); FG = new Color(0xd9d2c0); DIM = new Color(0x7d8794); HOT = new Color(0x2a3442); AC = new Color(AN[a]); }
        else { BG = new Color(0xfbf8f1); BAR = new Color(0xf1ece2); CHIP = new Color(0xe4ded2); FG = new Color(0x2a2a2a); DIM = new Color(0x8a8378); HOT = new Color(0xd8d1c3); AC = new Color(AD[a]); }
    }

    static String hex(Color c) { return String.format("#%06x", c.getRGB() & 0xffffff); }
    static Font UI = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    static String SANS = "SansSerif", MONO = "Monospaced";

    /** pick the nicest installed fonts: the OS's own UI face (with Japanese), then common ones */
    static void pick() {
        java.util.Set<String> have = new java.util.HashSet<>(java.util.Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : new String[]{"Hiragino Sans", "Yu Gothic UI", "Noto Sans CJK JP", "Noto Sans JP", "Inter", "Segoe UI", "Helvetica Neue", "Noto Sans", "Ubuntu", "Cantarell"})
            if (have.contains(n)) { SANS = n; break; }
        for (String n : new String[]{"JetBrains Mono", "SF Mono", "Cascadia Mono", "Menlo", "Noto Sans Mono CJK JP", "Noto Sans Mono", "Ubuntu Mono", "Consolas", "DejaVu Sans Mono"})
            if (have.contains(n)) { MONO = n; break; }
        UI = new Font(SANS, Font.PLAIN, 14);
    }

    private W() { }

    static void aa(Graphics g) {
        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /** rounded address field */
    static final class Field extends JTextField {
        Field() {
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            setForeground(FG);
            setCaretColor(AC);
            setSelectionColor(HOT);
            setSelectedTextColor(FG);
            setFont(UI.deriveFont(15f));
            addFocusListener(new FocusAdapter() { public void focusGained(FocusEvent e) { selectAll(); } });
        }
        protected void paintComponent(Graphics g) {
            aa(g);
            g.setColor(CHIP);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            super.paintComponent(g);
        }
    }

    /** a glyph that acts as a button */
    static final class Btn extends JLabel {
        boolean on = true, hot;
        Btn(String s, final Runnable r) {
            super(s, SwingConstants.CENTER);
            setFont(UI.deriveFont(22f));
            setForeground(AC);
            setPreferredSize(new Dimension(38, 38));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { if (on && r != null) r.run(); }
                public void mouseEntered(MouseEvent e) { hot = true; repaint(); }
                public void mouseExited(MouseEvent e) { hot = false; repaint(); }
            });
        }
        void live(boolean b) { on = b; setForeground(b ? AC : DIM.darker()); }
        protected void paintComponent(Graphics g) {
            if (hot && on) { aa(g); g.setColor(CHIP); g.fillOval(1, 1, getWidth() - 2, getHeight() - 2); }
            super.paintComponent(g);
        }
    }

    /** a rounded chip, like the tab chips on Android */
    static final class Chip extends JLabel {
        Chip(String s) {
            super(s);
            setFont(UI.deriveFont(Font.BOLD, 13f));
            setForeground(BG);
            setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        }
        protected void paintComponent(Graphics g) {
            aa(g);
            g.setColor(AC);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            super.paintComponent(g);
        }
    }

    /** a tab chip: amber when it is the current tab, with a close mark */
    static final class Tab extends JComponent {
        final String s;
        final boolean cur;
        boolean hot;
        Tab(String title, boolean c) {
            s = title.length() > 22 ? title.substring(0, 21) + "\u2026" : title;
            cur = c;
            setFont(UI.deriveFont(c ? Font.BOLD : Font.PLAIN, 13f));
            setToolTipText(title);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            FontMetrics m = getFontMetrics(getFont());
            setPreferredSize(new Dimension(m.stringWidth(s) + 44, 30));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hot = true; repaint(); }
                public void mouseExited(MouseEvent e) { hot = false; repaint(); }
            });
        }
        protected void paintComponent(Graphics g) {
            aa(g);
            int w = getWidth(), h = getHeight();
            g.setColor(cur ? AC : hot ? HOT : CHIP);
            g.fillRoundRect(0, 0, w, h, h, h);
            g.setFont(getFont());
            FontMetrics m = g.getFontMetrics();
            g.setColor(cur ? BG : FG);
            g.drawString(s, 14, (h + m.getAscent() - m.getDescent()) / 2);
            g.setColor(cur ? BG.darker() : DIM);
            g.drawString("\u00d7", w - 20, (h + m.getAscent() - m.getDescent()) / 2);
        }
    }

    /** 2 px loading bar that slides while busy */
    static final class Load extends JComponent {
        int x;
        final Timer t = new Timer(16, e -> { x = (x + 8) % 2000; repaint(); });
        Load() { setPreferredSize(new Dimension(10, 2)); setOpaque(true); }
        void busy(boolean b) { if (b) t.start(); else t.stop(); repaint(); }
        protected void paintComponent(Graphics g) {
            g.setColor(BAR);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (!t.isRunning()) return;
            int w = getWidth() / 3, p = x % (getWidth() + w) - w;
            g.setColor(AC);
            g.fillRect(p, 0, w, getHeight());
        }
    }

    /** thin dark scrollbar */
    static final class Thin extends BasicScrollBarUI {
        protected void configureScrollBarColors() { thumbColor = HOT; trackColor = BG; }
        protected JButton createDecreaseButton(int o) { return zero(); }
        protected JButton createIncreaseButton(int o) { return zero(); }
        static JButton zero() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            aa(g);
            g.setColor(thumbColor);
            g.fillRoundRect(r.x + 3, r.y + 2, r.width - 6, r.height - 4, 8, 8);
        }
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) { g.setColor(BG); g.fillRect(r.x, r.y, r.width, r.height); }
    }

    /** dark popup menu item */
    static JMenuItem item(String s, Runnable r) {
        JMenuItem i = new JMenuItem(s);
        i.setFont(UI.deriveFont(14f));
        i.setBackground(CHIP);
        i.setForeground(FG);
        i.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 24));
        i.addActionListener(e -> r.run());
        return i;
    }
}
