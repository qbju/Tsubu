package t.c;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static t.c.Util.*;

/** the old line protocols, read-only: DICT (dict://, RFC 2229) and Usenet (nntp://, news://, nntps://; RFC 3977) as gemtext */
final class Old {
    private Old() { }

    /** one line as bytes, without CR LF; null at end */
    static byte[] ln(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n') o.write(c);
        if (c < 0 && o.size() == 0) return null;
        byte[] b = o.toByteArray();
        return b.length > 0 && b[b.length - 1] == '\r' ? java.util.Arrays.copyOf(b, b.length - 1) : b;
    }

    static String s(byte[] b) throws Exception { return b == null ? null : new String(b, "UTF-8"); }

    static String cmd(OutputStream o, InputStream in, String c) throws Exception {
        if (c.indexOf('\r') >= 0 || c.indexOf('\n') >= 0) throw new Exception("line break in request");
        o.write((c + "\r\n").getBytes("UTF-8"));
        o.flush();
        String r = s(ln(in));
        if (r == null) throw new Exception("connection closed");
        return r;
    }

    /** the lines of a dot-terminated block */
    static ArrayList<byte[]> block(InputStream in, int max) throws Exception {
        ArrayList<byte[]> l = new ArrayList<>();
        byte[] b;
        while ((b = ln(in)) != null) {
            if (b.length == 1 && b[0] == '.') break;
            if (b.length > 1 && b[0] == '.') b = java.util.Arrays.copyOfRange(b, 1, b.length);
            if (l.size() < max) l.add(b);
        }
        return l;
    }

    /** a line that gemtext would read as markup is shown as text */
    static String txt(String l) { return l.startsWith("=>") || l.startsWith("#") || l.startsWith("* ") || l.startsWith("```") ? " " + l : l; }

    // ---- DICT (RFC 2229) ----
    /** a word as a DICT dqstring */
    static String dq(String w) { return "\"" + w.replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }

    /** dict://host/d:word:db:n and /m:word:db:strat:n (omitted db = "!", omitted strat = "."); ?word from the search box looks in every db ("*") */
    static String dict(InputStream in, OutputStream o, String base, String path, String q, String[] fin) throws Exception {
        String p = dec(path.startsWith("/") ? path.substring(1) : path), word, db = "!", strat = ".";
        boolean match = false;
        int nth = 0;
        if (q != null && q.length() > 0) { word = dec(q); db = "*"; }
        else {
            String[] f = p.split(":", -1);
            if (f.length < 2 || !(f[0].equals("d") || f[0].equals("m"))) return null; // ask for a word
            match = f[0].equals("m");
            word = f[1];
            if (f.length > 2 && f[2].length() > 0) db = f[2];
            int k = 3;
            if (match && f.length > 3) { if (f[3].length() > 0) strat = f[3]; k = 4; }
            if (f.length > k && f[k].matches("\\d+")) nth = Integer.parseInt(f[k]);
        }
        word = word.trim();
        if (word.length() == 0) return null;
        if (word.length() > 900) word = word.substring(0, 900); // a command line is at most 1024 bytes
        if (!db.matches("[*!A-Za-z0-9_.\\-]+")) db = "!";
        if (!strat.matches("[.A-Za-z0-9_\\-]+")) strat = ".";
        String r = s(ln(in));
        if (r == null || !r.startsWith("220")) return "# DICT\n\n" + txt(String.valueOf(r)) + "\n";
        cmd(o, in, "CLIENT tsubu");
        StringBuilder g = new StringBuilder("# " + word + "\n");
        fin[1] = word;
        boolean miss = false;
        if (!match) {
            r = cmd(o, in, "DEFINE " + db + " " + dq(word));
            if (r.startsWith("150")) {
                int n = 0;
                while ((r = s(ln(in))) != null && r.startsWith("151")) {
                    Matcher m = Pattern.compile("151 (\"(?:[^\"\\\\]|\\\\.)*\"|\\S+) (\\S+) \"?(.*?)\"?$").matcher(r);
                    ArrayList<byte[]> d = block(in, 4000);
                    if (nth > 0 && ++n != nth) continue;
                    g.append("\n## ").append(m.find() ? m.group(3) : r.substring(4)).append('\n');
                    for (byte[] b : d) g.append(txt(s(b).trim())).append('\n');
                }
            } else if (r.startsWith("552")) { miss = true; match = true; }
            else g.append('\n').append(txt(r)).append('\n');
        }
        if (match) {
            r = cmd(o, in, "MATCH " + db + " " + strat + " " + dq(word));
            if (r.startsWith("152")) {
                g.append(miss ? "\nNo definition. Close words:\n\n" : "\n");
                int n = 0;
                for (byte[] b : block(in, 500)) {
                    if (nth > 0 && ++n != nth) continue;
                    String[] f = s(b).split(" ", 2);
                    if (f.length < 2) continue;
                    String w = f[1].replaceAll("^\"|\"$", "").replace("\\\"", "\"");
                    g.append("=> ").append(base).append("d:").append(enc(w)).append(':').append(f[0]).append(' ').append(w).append("  (").append(f[0]).append(")\n");
                }
                s(ln(in)); // 250 ok
            } else g.append('\n').append(r.startsWith("552") ? "Nothing found for \"" + word + "\"." : txt(r)).append('\n');
        }
        try { o.write("QUIT\r\n".getBytes("UTF-8")); } catch (Exception e) { }
        g.append("\n=> ").append(base).append("? Look up another word\n");
        return g.toString();
    }

    // ---- Usenet ----
    static String news(InputStream in, OutputStream o, String base, String path, String q, String[] fin) throws Exception {
        String r = s(ln(in));
        if (r == null || !(r.startsWith("200") || r.startsWith("201"))) return "# Usenet\n\n" + txt(String.valueOf(r)) + "\n";
        String p = dec(path.startsWith("/") ? path.substring(1) : path);
        cmd(o, in, "MODE READER");
        try {
            if (p.length() == 0 && q != null && q.length() == 0) return null; // ask what to find
            if (p.length() == 0) return groups(in, o, base, q == null ? null : dec(q), fin);
            if (p.indexOf('@') > 0) return article(in, o, base, null, p.startsWith("<") ? p : "<" + p + ">", fin);
            int sl = p.indexOf('/');
            String grp = sl < 0 ? p : p.substring(0, sl);
            if (!grp.matches("[A-Za-z0-9_.+\\-]+")) return "# Usenet\n\nNot a newsgroup name: " + txt(grp) + "\n";
            if (sl >= 0 && p.substring(sl + 1).matches("\\d+")) return article(in, o, base, grp, p.substring(sl + 1), fin);
            return group(in, o, base, grp, q, fin);
        } finally { try { o.write("QUIT\r\n".getBytes("UTF-8")); } catch (Exception e) { } }
    }

    static String groups(InputStream in, OutputStream o, String base, String find, String[] fin) throws Exception {
        fin[1] = "Newsgroups";
        String pat = find == null || find.length() == 0 ? null : "*" + find.replaceAll("[^A-Za-z0-9_.+\\-]", "") + "*";
        String r = cmd(o, in, pat == null ? "LIST ACTIVE" : "LIST ACTIVE " + pat);
        if (!r.startsWith("215")) return "# Newsgroups\n\n" + txt(r) + "\n";
        ArrayList<String> g = new ArrayList<>();
        int n = 0;
        for (byte[] b : block(in, 100000)) { n++; String[] f = s(b).split(" "); if (f.length > 0 && f[0].length() > 0) g.add(f[0]); }
        Collections.sort(g);
        StringBuilder s = new StringBuilder("# Newsgroups").append(pat == null ? "" : " matching " + find).append("\n\n=> ").append(base).append("? Find a group\n\n");
        int shown = 0;
        for (String x : g) { if (shown++ >= 3000) { s.append("\n").append(n - 3000).append(" more. Find a group to narrow it down.\n"); break; } s.append("=> ").append(base).append(x).append(' ').append(x).append('\n'); }
        if (g.isEmpty()) s.append("No groups.\n");
        return s.toString();
    }

    static String group(InputStream in, OutputStream o, String base, String grp, String q, String[] fin) throws Exception {
        fin[1] = grp;
        String r = cmd(o, in, "GROUP " + grp);
        if (!r.startsWith("211")) return "# " + grp + "\n\n" + txt(r) + "\n";
        String[] f = r.split(" ");
        long first = Long.parseLong(f[2]), last = Long.parseLong(f[3]);
        if (q != null && q.matches("\\d+")) last = Math.min(last, Long.parseLong(q));
        long from = Math.max(first, last - 49);
        StringBuilder s = new StringBuilder("# " + grp + "\n\n");
        if (last < first || f[1].equals("0")) return s.append("No articles.\n").toString();
        r = cmd(o, in, "OVER " + from + "-" + last);
        if (!r.startsWith("224")) r = cmd(o, in, "XOVER " + from + "-" + last);
        ArrayList<String> rows = new ArrayList<>();
        if (r.startsWith("224")) {
            for (byte[] b : block(in, 200)) {
                String[] v = s(b).split("\t", -1);
                if (v.length < 4) continue;
                String who = ew(v[2]).replaceAll("\\s*<[^>]*>", "").replace("\"", "").trim();
                String d = v[3].replaceAll("^\\w{3}, ", "").replaceAll(":\\d\\d [+-]\\d{4}.*| \\(.*", "");
                rows.add("=> " + base + grp + "/" + v[0] + " " + ew(v[1]).replace('\n', ' ') + " — " + who + ", " + d);
            }
        } else s.append(txt(r)).append('\n');
        Collections.reverse(rows);
        for (String x : rows) s.append(x).append('\n');
        if (from > first) s.append("\n=> ").append(base).append(grp).append('?').append(from - 1).append(" Older\n");
        return s.toString();
    }

    static String article(InputStream in, OutputStream o, String base, String grp, String id, String[] fin) throws Exception {
        if (grp != null) { String r = cmd(o, in, "GROUP " + grp); if (!r.startsWith("211")) return "# " + grp + "\n\n" + txt(r) + "\n"; }
        String r = cmd(o, in, "ARTICLE " + id);
        if (!r.startsWith("220")) return "# Article\n\n" + txt(r) + "\n";
        ArrayList<byte[]> l = block(in, 20000);
        java.util.LinkedHashMap<String, String> h = new java.util.LinkedHashMap<>();
        int i = 0;
        String key = null;
        for (; i < l.size(); i++) {
            String x = new String(l.get(i), "ISO-8859-1");
            if (x.length() == 0) { i++; break; }
            if ((x.startsWith(" ") || x.startsWith("\t")) && key != null) { h.put(key, h.get(key) + " " + x.trim()); continue; }
            int c = x.indexOf(':');
            if (c > 0) { key = x.substring(0, c).toLowerCase(); h.put(key, x.substring(c + 1).trim()); }
        }
        String ct = h.containsKey("content-type") ? h.get("content-type") : "";
        String cs = prm(ct, "charset");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        for (int k = i; k < l.size(); k++) { bo.write(l.get(k)); bo.write('\n'); }
        String text = part(ct, h.get("content-transfer-encoding"), new String(bo.toByteArray(), "ISO-8859-1"), 0);
        String subj = hd(h, "subject", cs);
        fin[1] = subj.length() > 0 ? subj : "Article";
        StringBuilder s = new StringBuilder("# ").append(fin[1].replace('\n', ' ')).append("\n\n");
        for (String k : new String[]{"from", "date", "newsgroups"}) if (h.containsKey(k)) s.append(Character.toUpperCase(k.charAt(0))).append(k.substring(1)).append(": ").append(hd(h, k, cs)).append('\n');
        s.append('\n');
        boolean pre = false;
        for (String x : text.split("\n", -1)) {
            if (x.startsWith("```")) pre = !pre;
            s.append(pre ? x : txt(x)).append('\n');
        }
        if (pre) s.append("```\n");
        String g0 = grp != null ? grp : h.containsKey("newsgroups") ? h.get("newsgroups").split(",")[0].trim() : null;
        if (g0 != null && g0.matches("[A-Za-z0-9_.+\\-]+")) s.append("\n=> ").append(base).append(g0).append(' ').append(g0).append('\n');
        return s.toString();
    }

    static String prm(String ct, String k) {
        Matcher m = Pattern.compile("(?i)" + k + "=\"?([^\";]+)").matcher(ct == null ? "" : ct);
        return m.find() ? m.group(1).trim() : null;
    }

    /** one MIME part as text: text parts decoded, multiparts opened (alternative: the plain one), others named */
    static String part(String ct, String te, String raw, int depth) {
        String t = ct == null || ct.length() == 0 ? "text/plain" : ct.toLowerCase();
        String b = prm(ct, "boundary");
        if (t.startsWith("multipart/") && b != null && depth < 5) {
            String[] ps = raw.split("(?m)^--" + Pattern.quote(b) + "(--)?[ \t]*$");
            StringBuilder o = new StringBuilder();
            String alt = null;
            for (int i = 1; i < ps.length; i++) {
                String x = ps[i].startsWith("\n") ? ps[i].substring(1) : ps[i];
                int e = x.indexOf("\n\n");
                if (e < 0) continue;
                String hs = x.substring(0, e).replaceAll("\n[ \t]+", " "), pct = "", pte = null, name = null;
                for (String hl : hs.split("\n")) {
                    String lo = hl.toLowerCase();
                    if (lo.startsWith("content-type:")) pct = hl.substring(13).trim();
                    else if (lo.startsWith("content-transfer-encoding:")) pte = hl.substring(26).trim();
                    else if (lo.startsWith("content-disposition:")) name = prm(hl, "filename");
                }
                String pl = pct.toLowerCase();
                if (pl.startsWith("application/pgp-signature")) continue;
                if (pl.length() == 0 || pl.startsWith("text/plain") || pl.startsWith("multipart/")) {
                    String s = part(pct, pte, x.substring(e + 2), depth + 1);
                    if (t.startsWith("multipart/alternative")) { if (alt == null || pl.startsWith("text/plain")) alt = s; if (pl.startsWith("text/plain")) break; }
                    else o.append(o.length() > 0 ? "\n" : "").append(s);
                } else if (t.startsWith("multipart/alternative")) { if (alt == null) alt = "[" + pct.split(";")[0] + "]"; }
                else o.append("\n[").append(name != null ? name + ", " : prm(pct, "name") != null ? prm(pct, "name") + ", " : "").append(pct.split(";")[0]).append("]\n");
            }
            return alt != null ? alt : o.toString();
        }
        String e = te == null ? "" : te.toLowerCase();
        byte[] by;
        try { by = e.startsWith("base64") ? b64(raw) : e.startsWith("quoted-printable") ? qp(raw, false) : raw.getBytes("ISO-8859-1"); } catch (Exception x) { return raw; }
        if (!t.startsWith("text/")) return "[" + ct.split(";")[0] + ", " + by.length + " bytes]";
        return str(by, prm(ct, "charset"));
    }

    /** a header as text: raw 8-bit bytes in the article's charset, then MIME encoded-words */
    static String hd(java.util.Map<String, String> h, String k, String cs) throws Exception {
        String v = h.get(k);
        if (v == null) return "";
        return ew(str(v.getBytes("ISO-8859-1"), cs));
    }

    static String str(byte[] b, String cs) {
        if (cs != null) try { return new String(b, cs); } catch (Exception e) { }
        // no charset said: ISO-2022-JP (old fj.*) shows by its escapes, else UTF-8
        for (int i = 0; i + 2 < b.length; i++) if (b[i] == 27 && b[i + 1] == '$' && (b[i + 2] == 'B' || b[i + 2] == '@')) try { return new String(b, "ISO-2022-JP"); } catch (Exception e) { break; }
        try { return new String(b, "UTF-8"); } catch (Exception e) { return ""; }
    }

    static final Pattern EW = Pattern.compile("=\\?([^?]+)\\?([BbQq])\\?([^?]*)\\?=");

    static String ew(String s) {
        if (s.indexOf("=?") < 0) return s;
        Matcher m = EW.matcher(s.replaceAll("\\?=\\s+=\\?", "?==?"));
        StringBuffer o = new StringBuffer();
        while (m.find()) {
            String t;
            try {
                byte[] b = m.group(2).equalsIgnoreCase("B") ? b64(m.group(3)) : qp(m.group(3), true);
                t = new String(b, m.group(1).replaceAll("\\*.*", ""));
            } catch (Exception e) { t = m.group(); }
            m.appendReplacement(o, Matcher.quoteReplacement(t));
        }
        m.appendTail(o);
        return o.toString();
    }

    static byte[] b64(String s) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int acc = 0, n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v = c >= 'A' && c <= 'Z' ? c - 'A' : c >= 'a' && c <= 'z' ? c - 'a' + 26 : c >= '0' && c <= '9' ? c - '0' + 52 : c == '+' ? 62 : c == '/' ? 63 : -1;
            if (v < 0) continue;
            acc = acc << 6 | v;
            if ((n += 6) >= 8) { n -= 8; o.write(acc >> n & 255); }
        }
        return o.toByteArray();
    }

    static byte[] qp(String s, boolean word) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' && i + 1 < s.length() && s.charAt(i + 1) == '\n') { i++; continue; }
            if (c == '=' && i + 2 < s.length()) { try { o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16)); i += 2; continue; } catch (Exception e) { } }
            o.write(word && c == '_' ? ' ' : c);
        }
        return o.toByteArray();
    }
}
