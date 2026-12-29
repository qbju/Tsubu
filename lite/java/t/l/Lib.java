package t.l;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.graalvm.nativeimage.IsolateThread;
import org.graalvm.nativeimage.UnmanagedMemory;
import org.graalvm.nativeimage.c.function.CEntryPoint;
import org.graalvm.nativeimage.c.type.CCharPointer;
import org.graalvm.nativeimage.c.type.CTypeConversion;
import t.c.Net;
import static t.c.Util.*;

/**
 * tsubu desktop-lite: core (t.c) compiled by native-image into libtsubu, driven by a small FLTK window.
 * One C entry point, tsubu_call("cmd\targ\targ..."), answers with lines of tab-separated records:
 *   U url | T title | C bg fg link h1 | 1/2/3 heading | P text | Q quote | * item | X preformatted | L url label glyph | B blank
 *   ASK secret prompt url | CERT host meta url | PIN key old new url | EXT url | MISFIN url | TITAN url | ERR text
 */
public final class Lib extends Net<String> {
    static final File DIR = new File(System.getProperty("user.home"), ".tsubu");
    static Lib L;
    final Properties pins = new Properties();
    final LinkedHashMap<String, String> bm = new LinkedHashMap<>(), hi = new LinkedHashMap<>();
    final ThreadLocal<String> pend = new ThreadLocal<>(), mail = new ThreadLocal<>();

    static synchronized Lib lib() {
        if (L == null) {
            L = new Lib();
            DIR.mkdirs();
            try (InputStream in = new FileInputStream(new File(DIR, "pins"))) { L.pins.load(in); } catch (Exception e) { }
            L.loadList("bookmarks", L.bm);
            L.loadList("history", L.hi);
        }
        return L;
    }

    @CEntryPoint(name = "tsubu_call")
    static CCharPointer call(IsolateThread th, CCharPointer cmd) {
        String r;
        try { r = lib().run(CTypeConversion.toJavaString(cmd).split("\t", -1)); }
        catch (Throwable e) { r = "ERR\t" + cl(String.valueOf(e)); }
        byte[] b = r.getBytes(StandardCharsets.UTF_8);
        CCharPointer p = UnmanagedMemory.malloc(b.length + 1);
        for (int i = 0; i < b.length; i++) p.write(i, b[i]);
        p.write(b.length, (byte) 0);
        return p;
    }

    @CEntryPoint(name = "tsubu_free")
    static void free(IsolateThread th, CCharPointer p) { UnmanagedMemory.free(p); }

    String run(String[] a) throws Exception {
        switch (a[0]) {
            case "fetch": return page(a[1]);
            case "trust": pin(a[1], a[2]); return "OK";
            case "timedout": return "U\t" + cl(a[1]) + "\nT\tTimed out\n" + gemRec(timedOut(a[1]), a[1], false, null, null);
            case "star": {
                String su = Net.clean(a[1]);
                boolean had = bm.remove(su) != null;
                if (!had) bm.put(su, a.length > 2 ? a[2] : su);
                saveList("bookmarks", bm);
                return had ? "0" : "1";
            }
            case "starred": return bm.containsKey(Net.clean(a[1])) ? "1" : "0";
            case "secret": SECRET.add(a[1]); return "OK";
            case "irc": return irc(a);
            case "newid": t.d.Ids.create("id:" + a[1], a[2].replaceAll("[,=+<>#;\"\\\\]", "")); return "OK";
            case "importpem": return "OK\t" + t.d.Ids.importPem(new String(java.nio.file.Files.readAllBytes(new File(a[1]).toPath()), "UTF-8"), "id:" + a[2]);
            case "misfin": mail.set(a[2]); try { return page(a[1]); } finally { mail.remove(); }
            case "titan": {
                byte[] d = a[2].equals("file") ? java.nio.file.Files.readAllBytes(new File(a[3]).toPath()) : a[3].getBytes("UTF-8");
                String mime = a[2].equals("file") ? (a[3].endsWith(".gmi") ? "text/gemini" : Optional.ofNullable(java.nio.file.Files.probeContentType(new File(a[3]).toPath())).orElse("application/octet-stream")) : "text/plain";
                tdata = d;
                return page(a[1].replaceAll(";.*", "") + ";mime=" + mime + ";size=" + d.length);
            }
            default: return "ERR\tunknown command " + a[0];
        }
    }

    String page(String u) {
        String[] fin = {u, null, null, null, null};
        String r;
        try { r = fetch(u, 0, fin); }
        catch (Throwable e) {
            String m = String.valueOf(e.getMessage());
            if (m.startsWith("PIN\n")) { String[] p = m.split("\n"); return "PIN\t" + p[1] + "\t" + p[2] + "\t" + p[3] + "\t" + u; }
            r = text("Error: " + e);
        }
        if (r == null) { String p = pend.get(); pend.remove(); return p != null ? p : "B"; }
        String fu = fin[0];
        if (!fu.startsWith("about:") && !SECRET.contains(fu)) { hi.remove(fu); hi.put(fu, fin[1] != null ? fin[1] : fu); while (hi.size() > 300) hi.remove(hi.keySet().iterator().next()); saveList("history", hi); }
        return "U\t" + cl(fu) + "\nT\t" + cl(fin[1] != null ? fin[1] : fu.replaceFirst("^[a-z]+://", "")) + "\n" + r;
    }

    static String cl(String s) { return s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' '); }

    static String strip(String s) {
        // ANSI escape sequences have no colour here: drop them
        return s.indexOf(27) < 0 ? s : s.replaceAll("\u001b\\[[0-?]*[ -/]*[@-~]", "").replace("\u001b", "");
    }

    // ---- page records ----
    String colours(HashMap<String, String> gs) {
        String bg = "#141a22", fg = "#d9d2c0", lk = "#f2c46b", h1 = "#f2c46b";
        if (gs != null) {
            if (gs.get("dark-back-color") != null) bg = gs.get("dark-back-color");
            if (gs.get("dark-font-color") != null) fg = gs.get("dark-font-color");
            if (gs.get("=>dark-font-color") != null) lk = gs.get("=>dark-font-color");
            if (gs.get("#dark-font-color") != null) h1 = gs.get("#dark-font-color");
        }
        return "C\t" + bg + "\t" + fg + "\t" + lk + "\t" + h1 + "\n";
    }

    String gemRec(String s, String base, boolean spartan, String[] fin, HashMap<String, String> gs) {
        StringBuilder o = new StringBuilder(colours(gs));
        boolean pre = false;
        for (String l : s.replace("\r", "").split("\n", -1)) {
            if (l.startsWith("```")) { pre = !pre; continue; }
            if (pre) { o.append("X\t").append(strip(l).replace("\t", "    ")).append('\n'); continue; }
            if (l.startsWith("=>") || (spartan && l.startsWith("=:"))) {
                String r = l.substring(2).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String url = r.substring(0, sp), lab = r.substring(sp).trim();
                if (url.length() == 0) continue;
                if (lab.length() == 0) lab = url;
                String full = res(base, url);
                if (l.charAt(1) == ':') INP.put(full, lab);
                String g = l.charAt(1) == ':' ? "\u270e" : isImg(full) ? "\u25a3" : full.matches("^(https?|mailto|ftp)s?:.*") ? "\u2197" : "\u2192";
                o.append("L\t").append(cl(full)).append('\t').append(cl(lab)).append('\t').append(g).append('\n');
            } else if (l.startsWith("###")) o.append("3\t").append(cl(l.substring(3).trim())).append('\n');
            else if (l.startsWith("##")) o.append("2\t").append(cl(l.substring(2).trim())).append('\n');
            else if (l.startsWith("#")) {
                String t = cl(l.substring(1).trim());
                if (fin != null && fin[1] == null) fin[1] = t;
                o.append("1\t").append(t).append('\n');
            }
            else if (l.startsWith("* ")) o.append("*\t").append(cl(l.substring(2))).append('\n');
            else if (l.startsWith(">")) o.append("Q\t").append(cl(l.substring(1).trim())).append('\n');
            else if (l.trim().length() == 0) o.append("B\n");
            else o.append("P\t").append(cl(l)).append('\n');
        }
        return o.toString();
    }

    String monoRec(String s) {
        StringBuilder o = new StringBuilder(colours(null));
        for (String l : strip(s).replace("\r", "").split("\n", -1)) o.append("X\t").append(l.replace("\t", "    ")).append('\n');
        return o.toString();
    }

    // ---- Net hooks ----
    protected String text(String s) { return monoRec(s); }
    protected String mono(String s) { return monoRec(s); }
    protected String gem(String s, String base, boolean spartan, String[] fin, HashMap<String, String> gs) { return gemRec(s, base, spartan, fin, gs); }

    protected String body(byte[] b, String mime, String u, boolean spartan, String[] fin, HashMap<String, String> gs) throws Exception {
        String m = mime == null ? "" : mime.toLowerCase();
        if (m.length() == 0) m = "text/gemini";
        String cs = "UTF-8";
        int i = m.indexOf("charset=");
        if (i >= 0) cs = m.substring(i + 8).split(";")[0].trim();
        if (m.startsWith("text/gemini")) return gem(new String(b, cs), u, spartan, fin, gs);
        if (m.startsWith("text/")) return mono(new String(b, cs));
        for (byte x : b) if (x == 0) return colours(null) + "P\t(" + cl(mime) + ", " + b.length + " bytes; the lite window shows text only)\n";
        return mono(new String(b, cs));
    }

    protected String gophermenu(String s) {
        StringBuilder o = new StringBuilder(colours(null));
        for (String l : s.split("\n")) {
            if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
            if (l.equals(".") || l.length() == 0) continue;
            char ty = l.charAt(0);
            String[] f = l.substring(1).split("\t", -1);
            if (ty == 'i' || ty == '3' || f.length < 4) { o.append("X\t").append(ty == '3' ? "\u26a0 " : "").append(strip(f[0]).replace("\t", " ")).append('\n'); continue; }
            String sel = f[1], hst = f[2], prt = f[3].trim();
            String url = sel.startsWith("URL:") ? sel.substring(4) : "gopher://" + hst + (prt.equals("70") ? "" : ":" + prt) + "/" + ty + enc(sel).replace("%2F", "/");
            String g = sel.startsWith("URL:") || ty == 'h' ? "\u2197" : ty == '1' ? "\u25b8" : ty == '0' ? "\u2261" : ty == '7' ? "\u2315" : "gIp".indexOf(ty) >= 0 ? "\u25a3" : "\u2b07";
            o.append("L\t").append(cl(url)).append('\t').append(cl(f[0])).append('\t').append(g).append('\n');
        }
        return o.toString();
    }

    protected String nexdir(String s, String base) {
        StringBuilder o = new StringBuilder(colours(null));
        for (String l : s.replace("\r", "").split("\n", -1)) {
            if (l.startsWith("=>")) {
                String r = l.substring(2).trim();
                int sp = 0;
                while (sp < r.length() && !Character.isWhitespace(r.charAt(sp))) sp++;
                String u = r.substring(0, sp), lab = r.substring(sp).trim();
                o.append("L\t").append(cl(res(base, u))).append('\t').append(cl(lab.length() == 0 ? u : lab)).append("\t\u2192\n");
            } else o.append("X\t").append(strip(l).replace("\t", "    ")).append('\n');
        }
        return o.toString();
    }

    static String res0(String n) {
        try (InputStream in = Lib.class.getResourceAsStream("/" + n)) { return in == null ? "" : new String(readAll(in), "UTF-8"); } catch (Exception e) { return ""; }
    }

    String lst(Map<String, String> m, boolean newest) {
        ArrayList<String> k = new ArrayList<>(m.keySet());
        if (newest) Collections.reverse(k);
        StringBuilder s = new StringBuilder();
        for (String u : k) s.append("=> ").append(u).append(' ').append(m.get(u)).append('\n');
        return s.toString();
    }

    protected String about(String u, String[] fin) {
        if (u.equals("about:bookmarks")) return gem("# Bookmarks\n\n" + (bm.isEmpty() ? "No bookmarks yet. Press \u2606 on a page.\n" : lst(bm, false)), u, false, fin, null);
        if (u.equals("about:history")) return gem("# History\n\n=> about:clearhistory?" + TOKEN + " Clear history\n\n" + lst(hi, true), u, false, fin, null);
        if (u.equals("about:clearhistory?" + TOKEN)) { hi.clear(); saveList("history", hi); return gem("# History\n\nCleared.\n", u, false, fin, null); }
        if (u.equals("about:feeds")) return gem("# Feeds\n\nFeeds are in the full desktop and Android apps.\n", u, false, fin, null);
        fin[1] = "tsubu";
        HashMap<String, String> hs = pst(res0("home.gmi.style"));
        fin[2] = hs.get("dark-back-color");
        return gem(res0("home.gmi") + (bm.isEmpty() ? "" : "\n## bookmarks\n" + lst(bm, false)), u, false, fin, hs);
    }

    protected void ask(String p, String u, boolean secret, boolean spartan) { pend.set("ASK\t" + (secret ? 1 : 0) + "\t" + cl(p) + "\t" + cl(u)); }
    protected void newId(String host, String u, String meta) { pend.set("CERT\t" + cl(host) + "\t" + cl(meta) + "\t" + cl(u)); }
    protected void gform(String blk, String u) { pend.set(colours(null) + "P\tGopher+ forms are in the full desktop and Android apps.\n"); }
    protected void titan(String u) { pend.set("TITAN\t" + cl(u)); }
    protected String misfinMsg(String u) { String m = mail.get(); if (m == null) pend.set("MISFIN\t" + cl(u)); return m; }
    protected void external(String u) {
        if (u.matches("(?i)(https?://|mailto:)[^'\"`$&|;<>^%\\\s]*")) pend.set("EXT\t" + cl(u));
        else pend.set(colours(null) + "P\tNot opened here: " + cl(u) + "\n");
    }

    // ---- IRC: one connection per open channel page; the window polls for new lines ----
    final HashMap<String, t.c.Irc> ircs = new HashMap<>();
    final HashMap<String, StringBuilder> ircq = new HashMap<>();
    int ircn;

    String irc(String[] a) {
        switch (a[1]) {
            case "open": {
                final String id = "" + (++ircn);
                final StringBuilder q = new StringBuilder();
                synchronized (ircq) { ircq.put(id, q); }
                String n = nick();
                t.c.Irc c = new t.c.Irc(this, a[2], n) {
                    protected void line(String who, String msg, int k) {
                        java.util.Calendar t = java.util.Calendar.getInstance();
                        synchronized (q) { q.append("M\t").append(k).append('\t').append(String.format("%02d:%02d", t.get(11), t.get(12))).append('\t').append(who == null ? "" : cl(who)).append('\t').append(cl(msg)).append('\n'); }
                    }
                };
                synchronized (ircs) { ircs.put(id, c); }
                c.start();
                return "OK\t" + id + "\t" + cl(c.chan != null ? c.chan : c.host);
            }
            case "poll": {
                StringBuilder q; synchronized (ircq) { q = ircq.get(a[2]); }
                if (q == null) return "";
                synchronized (q) { String r = q.toString(); q.setLength(0); return r; }
            }
            case "say": { t.c.Irc c; synchronized (ircs) { c = ircs.get(a[2]); } if (c != null) c.say(a[3]); return "OK"; }
            case "close": {
                t.c.Irc c; synchronized (ircs) { c = ircs.remove(a[2]); }
                synchronized (ircq) { ircq.remove(a[2]); }
                if (c != null) c.quit(null);
                return "OK";
            }
        }
        return "ERR\tirc " + a[1];
    }

    String nick() {
        File f = new File(DIR, "nick");
        try { String n = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8").trim(); if (n.length() > 0) return n; } catch (Exception e) { }
        String n = "tsubu" + (100 + new Random().nextInt(900));
        try (OutputStream o = new FileOutputStream(f)) { o.write(n.getBytes("UTF-8")); } catch (Exception e) { }
        return n;
    }

    void savePins() { try (OutputStream o = new FileOutputStream(new File(DIR, "pins"))) { pins.store(o, "tsubu TOFU pins"); } catch (Exception e) { } }
    protected String pin(String k) { return pins.getProperty(k); }
    protected void pin(String k, String fp) { pins.setProperty(k, fp); savePins(); }
    protected javax.net.ssl.KeyManager key(String al) { return t.d.Ids.km(al); }
    protected boolean gsOn() { return true; }
    protected int gsMode() { return 0; }
    protected boolean night() { return true; }
    protected boolean styleNow() { return true; }

    void loadList(String n, Map<String, String> m) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(DIR, n)), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) { int i = l.indexOf(' '); if (i > 0) m.put(l.substring(0, i), l.substring(i + 1)); }
        } catch (Exception e) { }
    }

    synchronized void saveList(String n, Map<String, String> m) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(DIR, n)), "UTF-8")) {
            for (Map.Entry<String, String> e : m.entrySet()) w.write(e.getKey() + " " + e.getValue().replace('\n', ' ') + "\n");
        } catch (Exception e) { }
    }
}
