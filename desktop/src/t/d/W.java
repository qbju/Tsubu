package t.d;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Small hand-drawn widgets so the desktop window looks like the Android app, not like Swing. */
final class W {
    static final Color BG = new Color(0x141a22), BAR = new Color(0x10151c), CHIP = new Color(0x1f2733),
        FG = new Color(0xd9d2c0), DIM = new Color(0x7d8794), AC = new Color(0xf2c46b);
    static final Font UI = new Font(Font.SANS_SERIF, Font.PLAIN, 14);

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
            setSelectionColor(new Color(0x3a4656));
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
        void live(boolean b) { on = b; setForeground(b ? AC : new Color(0x4a5360)); }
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
        protected void configureScrollBarColors() { thumbColor = new Color(0x343e4b); trackColor = BG; }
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
