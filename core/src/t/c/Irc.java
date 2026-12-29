package t.c;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;

/** one IRC channel over one connection: irc://[nick@]host[:port]/channel, ircs:// for TLS (pinned like gemini) */
public abstract class Irc extends Thread {
    public final String host, chan;
    final int port;
    final boolean tls;
    final Net<?> net;
    public volatile String nick;
    volatile Socket so;
    volatile boolean bye;
    volatile long rx;

    /** kind: 0 message, 1 server/info, 2 me, 3 action, 4 mentions me */
    protected abstract void line(String who, String msg, int kind);

    public Irc(Net<?> net, String u, String nick) {
        this.net = net;
        tls = u.startsWith("ircs:");
        String r = u.substring(u.indexOf("://") + 3), p = "";
        int s = r.indexOf('/');
        if (s >= 0) { p = r.substring(s + 1); r = r.substring(0, s); }
        int a = r.lastIndexOf('@');
        if (a >= 0) { nick = r.substring(0, a); r = r.substring(a + 1); }
        int c = r.lastIndexOf(':');
        int pt = tls ? 6697 : 6667;
        if (c > 0 && r.indexOf(']') < c) { try { pt = Integer.parseInt(r.substring(c + 1)); } catch (Exception e) { } r = r.substring(0, c); }
        host = r.replace("[", "").replace("]", "");
        port = pt;
        p = Util.dec(p).replaceAll("[,?\\s].*", "");
        while (p.startsWith("#") || p.startsWith("/")) p = p.substring(1);
        chan = p.length() > 0 ? "#" + p : null;
        this.nick = nick.replaceAll("[^A-Za-z0-9_\\-\\[\\]\\\\^{}|`]", "");
        if (this.nick.length() == 0) this.nick = "tsubu";
        setDaemon(true);
    }

    public void run() {
        // a phone drops idle or backgrounded connections: reconnect by itself, a few times in a row
        for (int tries = 0; !bye && tries < 6; tries++) {
            if (tries > 0) { line(null, "Reconnecting …", 1); try { Thread.sleep(2000L * tries); } catch (InterruptedException e) { } if (bye) break; }
            try {
                line(null, "Connecting to " + host + ":" + port + (tls ? " (TLS)" : "") + " as " + nick + " …", 1);
                Socket r = Net.open(host, port, 15000, 90000);
                so = tls ? net.ssl(r, host, port) : r;
                send("NICK " + nick);
                send("USER " + nick + " 0 * :tsubu");
                BufferedReader in = new BufferedReader(new InputStreamReader(so.getInputStream(), "UTF-8"));
                String l;
                int idle = 0;
                rx = System.currentTimeMillis();
                while (true) {
                    try { l = in.readLine(); } catch (java.net.SocketTimeoutException e) {
                        if (++idle > 1) throw new Exception("no answer from server");
                        send("PING :tsubu");
                        continue;
                    }
                    if (l == null) break;
                    idle = 0;
                    rx = System.currentTimeMillis();
                    if (tries > 0 && l.indexOf(" 001 ") >= 0) tries = 0;
                    try { got(l); } catch (Exception e) { }
                }
                if (!bye) line(null, "Disconnected.", 1);
            } catch (Exception e) {
                String m = e.getMessage();
                if (m != null && m.startsWith("PIN\n")) { line(null, "Certificate changed for " + host + ":" + port + ". Not connected.", 1); break; }
                if (!bye) line(null, "Error: " + e.getMessage(), 1);
            }
            try { Socket x = so; so = null; if (x != null) x.close(); } catch (Exception e) { }
        }
        bye = true;
    }

    /** the app came back to the front: make sure the connection still answers, else drop it so run() reconnects */
    public void poke() {
        if (bye || so == null || System.currentTimeMillis() - rx < 20000) return;
        final long t0 = System.currentTimeMillis();
        new Thread() { public void run() {
            try { send("PING :tsubu"); Thread.sleep(6000); } catch (Exception e) { }
            if (!bye && rx < t0) try { Socket x = so; if (x != null) x.close(); } catch (Exception e) { }
        } }.start();
    }

    void got(String l) throws Exception {
        String pre = null;
        if (l.startsWith("@")) l = l.substring(l.indexOf(' ') + 1);
        if (l.startsWith(":")) { int s = l.indexOf(' '); pre = l.substring(1, s); l = l.substring(s + 1); }
        String tr = null;
        int t = l.indexOf(" :");
        if (t >= 0) { tr = l.substring(t + 2); l = l.substring(0, t); }
        String[] a = l.split(" +");
        String cmd = a[0].toUpperCase(), from = pre == null ? "" : pre.replaceFirst("!.*", "");
        if (cmd.equals("PING")) { send("PONG :" + (tr != null ? tr : a.length > 1 ? a[1] : "")); return; }
        if (cmd.equals("001")) { if (a.length > 1) nick = a[1]; if (chan != null) send("JOIN " + chan); else line(null, tr, 1); return; }
        if (cmd.equals("433")) { if (!bye) { nick = nick + "_"; send("NICK " + nick); } return; }
        if (cmd.equals("PRIVMSG") || cmd.equals("NOTICE")) {
            if (tr == null) return;
            String to = a.length > 1 ? a[1] : "";
            boolean pm = !to.startsWith("#") && !to.startsWith("&");
            if (pre != null && pre.indexOf('!') < 0 && cmd.equals("NOTICE")) { line(null, tr, 1); return; }
            if (tr.startsWith("\u0001ACTION ")) { line(from, strip(tr.substring(8)), 3); return; }
            if (tr.startsWith("\u0001")) { if (tr.startsWith("\u0001VERSION") && pm) send("NOTICE " + from + " :\u0001VERSION tsubu\u0001"); return; }
            String m = strip(tr);
            line(pm ? from + " → you" : cmd.equals("NOTICE") ? "-" + from + "-" : from, m, m.toLowerCase().contains(nick.toLowerCase()) || pm ? 4 : 0);
            return;
        }
        if (cmd.equals("JOIN")) { line(null, from + " joined " + (tr != null ? tr : a.length > 1 ? a[1] : ""), 1); return; }
        if (cmd.equals("PART")) { line(null, from + " left" + (tr != null ? " (" + tr + ")" : ""), 1); return; }
        if (cmd.equals("QUIT")) { line(null, from + " quit" + (tr != null && tr.length() > 0 ? " (" + tr + ")" : ""), 1); return; }
        if (cmd.equals("NICK")) { String n = tr != null ? tr : a[1]; if (from.equals(nick)) nick = n; line(null, from + " is now " + n, 1); return; }
        if (cmd.equals("KICK")) { line(null, (a.length > 2 ? a[2] : "") + " was kicked by " + from + (tr != null ? " (" + tr + ")" : ""), 1); return; }
        if (cmd.equals("TOPIC") || cmd.equals("332")) { line(null, "Topic: " + strip(tr), 1); return; }
        if (cmd.equals("353")) { line(null, "Here: " + tr, 1); return; }
        if (cmd.equals("ERROR")) { line(null, tr, 1); return; }
        if (cmd.matches("\\d\\d\\d") && tr != null && !cmd.equals("366") && !cmd.equals("333")
                && (cmd.charAt(0) >= '4' || cmd.equals("002"))) line(null, strip(tr), 1);
    }

    /** drop mIRC colour and format codes */
    static String strip(String s) { return s == null ? "" : s.replaceAll("\u0003(\\d{1,2}(,\\d{1,2})?)?|[\u0002\u000f\u0016\u001d\u001e\u001f]", ""); }

    synchronized void send(String s) throws Exception {
        Socket x = so;
        if (x == null) throw new Exception("not connected");
        OutputStream o = x.getOutputStream();
        o.write((s.replaceAll("[\r\n]", " ") + "\r\n").getBytes("UTF-8"));
        o.flush();
    }

    /** what the user typed: text goes to the channel; /me, /nick, /msg, /quit, /raw; anything else is sent as a command */
    public void say(final String s) {
        if (s.length() == 0) return;
        new Thread() { public void run() {
            try {
                if (!s.startsWith("/") || s.startsWith("//")) {
                    String m = s.startsWith("//") ? s.substring(1) : s;
                    if (chan == null) { line(null, "No channel. Use /join #name", 1); return; }
                    send("PRIVMSG " + chan + " :" + m);
                    line(nick, m, 2);
                    return;
                }
                String[] w = s.substring(1).split(" ", 2);
                String c = w[0].toLowerCase(), rest = w.length > 1 ? w[1] : "";
                if (c.equals("me")) { send("PRIVMSG " + chan + " :\u0001ACTION " + rest + "\u0001"); line(nick, rest, 3); }
                else if (c.equals("msg") && rest.indexOf(' ') > 0) { int i = rest.indexOf(' '); send("PRIVMSG " + rest.substring(0, i) + " :" + rest.substring(i + 1)); line("you → " + rest.substring(0, i), rest.substring(i + 1), 2); }
                else if (c.equals("quit")) quit(rest);
                else if (c.equals("raw") || c.equals("quote")) send(rest);
                else send(c.toUpperCase() + (rest.length() > 0 ? " " + rest : ""));
            } catch (Exception e) { line(null, "Not sent: " + e.getMessage(), 1); }
        } }.start();
    }

    public void quit(final String why) {
        if (bye) return;
        bye = true;
        new Thread() { public void run() {
            try { send("QUIT :" + (why == null || why.length() == 0 ? "tsubu" : why)); } catch (Exception e) { }
            try { Socket x = so; if (x != null) x.close(); } catch (Exception e) { }
        } }.start();
        line(null, "Left.", 1);
    }

    public boolean live() { return !bye; }
}
