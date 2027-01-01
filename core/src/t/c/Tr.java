package t.c;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/**
 * Template-based HTTP translator (tsubu+ and desktop).
 * Supports GET (empty body) and POST (non-empty body), custom headers,
 * {{text}} / {{text_json}} / {{text_raw}} / {{lang}} placeholders, and regex response parsing.
 */
public final class Tr {
    private Tr() { }

    public static final class Cfg {
        public String url, headers, body, regex, lang;
        public boolean jsonUnescape;

        public Cfg(String url, String headers, String body, String regex, String lang, boolean jsonUnescape) {
            this.url = url == null ? "" : url;
            this.headers = headers == null ? "" : headers;
            this.body = body == null ? "" : body;
            this.regex = regex == null ? "" : regex;
            this.lang = lang == null || lang.isEmpty() ? "ja" : lang;
            this.jsonUnescape = jsonUnescape;
        }
    }

    /** Built-in starter presets: "google", "deepl", "libre". */
    public static Cfg preset(String name, String lang) {
        String l = lang == null || lang.isEmpty() ? "ja" : lang;
        if ("deepl".equalsIgnoreCase(name))
            return new Cfg(
                "https://api-free.deepl.com/v2/translate",
                "Authorization: DeepL-Auth-Key \nContent-Type: application/json",
                "{\"text\":[\"{{text_json}}\"],\"target_lang\":\"{{lang}}\"}",
                "\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"",
                l.toUpperCase(Locale.ROOT),
                true);
        if ("libre".equalsIgnoreCase(name))
            return new Cfg(
                "http://127.0.0.1:5000/translate",
                "Content-Type: application/json",
                "{\"q\":\"{{text_json}}\",\"source\":\"auto\",\"target\":\"{{lang}}\"}",
                "\"translatedText\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"",
                l,
                true);
        return new Cfg(
            // dj=1: {"sentences":[{"trans":...}]}; the array form also holds hashes and language codes in ["..."]
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl={{lang}}&dt=t&dj=1&q={{text}}",
            "",
            "",
            "\"trans\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"",
            l,
            true);
    }

    public static String jsonEsc(String s) {
        StringBuilder o = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': o.append("\\\\"); break;
                case '"':  o.append("\\\""); break;
                case '\n': o.append("\\n");  break;
                case '\r': o.append("\\r");  break;
                case '\t': o.append("\\t");  break;
                case '\b': o.append("\\b");  break;
                case '\f': o.append("\\f");  break;
                default:
                    if (c < 0x20) o.append(String.format("\\u%04x", (int) c));
                    else o.append(c);
            }
        }
        return o.toString();
    }

    public static String jsonUnesc(String s) {
        StringBuilder o = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { o.append(c); continue; }
            char n = s.charAt(++i);
            switch (n) {
                case '"':  o.append('"');  break;
                case '\\': o.append('\\'); break;
                case '/':  o.append('/');  break;
                case 'b':  o.append('\b'); break;
                case 'f':  o.append('\f'); break;
                case 'n':  o.append('\n'); break;
                case 'r':  o.append('\r'); break;
                case 't':  o.append('\t'); break;
                case 'u':
                    if (i + 4 < s.length()) {
                        try {
                            o.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                            break;
                        } catch (NumberFormatException ignored) { }
                    }
                    o.append("\\u");
                    break;
                default:
                    o.append('\\').append(n);
            }
        }
        return o.toString();
    }

    public static String apply(String tpl, String text, String lang, boolean inUrl) {
        String t = text == null ? "" : text;
        String l = lang == null ? "" : lang;
        return tpl
            .replace("{{text_json}}", jsonEsc(t))
            .replace("{{text_raw}}", t)
            .replace("{{text}}", inUrl ? Util.enc(t) : t)
            .replace("{{lang}}", inUrl ? Util.enc(l) : l);
    }

    public static String extract(String raw, String regex, boolean jsonUnesc) throws Exception {
        if (regex == null || regex.isEmpty()) return jsonUnesc ? jsonUnesc(raw) : raw;
        Matcher m = Pattern.compile(regex).matcher(raw);
        StringBuilder o = new StringBuilder();
        int count = 0;
        while (m.find()) {
            String part = m.groupCount() >= 1 ? m.group(1) : m.group(0);
            if (part != null) {
                o.append(jsonUnesc ? jsonUnesc(part) : part);
                count++;
            }
        }
        if (count == 0) throw new IOException("No regex match in response");
        return o.toString();
    }

    /** one request; a 429 waits for Retry-After (1 to 10 s) and tries twice more */
    public static String translate(String text, Cfg cfg) throws Exception {
        for (int a = 0; ; a++) {
            try { return once(text, cfg); }
            catch (Busy b) {
                if (a >= 2) throw new IOException("The translation service is rate limiting (HTTP 429). Try again in a minute.");
                Thread.sleep(b.wait * 1000L);
            }
        }
    }

    static final class Busy extends IOException { final int wait; Busy(int w) { wait = Math.max(1, Math.min(10, w)); } }

    static String once(String text, Cfg cfg) throws Exception {
        if (text == null || text.isEmpty()) return "";
        if (cfg.url.isEmpty()) throw new IOException("Translation URL is empty");
        String urlStr = apply(cfg.url, text, cfg.lang, true);
        HttpURLConnection con = (HttpURLConnection) new URL(urlStr).openConnection();
        con.setConnectTimeout(10000);
        con.setReadTimeout(20000);
        boolean post = !cfg.body.isEmpty();
        con.setRequestMethod(post ? "POST" : "GET");
        if (!cfg.headers.isEmpty()) {
            for (String line : cfg.headers.split("\n")) {
                String h = line.replace("\r", "").trim();
                int c = h.indexOf(':');
                if (c > 0) con.setRequestProperty(h.substring(0, c).trim(), h.substring(c + 1).trim());
            }
        }
        if (post) {
            con.setDoOutput(true);
            byte[] payload = apply(cfg.body, text, cfg.lang, false).getBytes("UTF-8");
            try (OutputStream os = con.getOutputStream()) { os.write(payload); }
        }
        int code = con.getResponseCode();
        if (code == 429) {
            int w = 3;
            try { w = Integer.parseInt(con.getHeaderField("Retry-After").trim()); } catch (Exception x) { }
            con.disconnect();
            throw new Busy(w);
        }
        InputStream in = code >= 200 && code < 300 ? con.getInputStream() : con.getErrorStream();
        String resp = in == null ? "" : new String(Util.readAll(in), "UTF-8");
        con.disconnect();
        if (code < 200 || code >= 300) {
            String snippet = resp.length() > 160 ? resp.substring(0, 160) : resp;
            throw new IOException("HTTP " + code + (snippet.isEmpty() ? "" : ": " + snippet));
        }
        return extract(resp, cfg.regex, cfg.jsonUnescape);
    }

    static void batch(String[] texts, List<Integer> idx, int s, int e, Cfg cfg) throws Exception {
        StringBuilder b = new StringBuilder();
        for (int k = s; k < e; k++) b.append(k > s ? "\n" : "").append(texts[idx.get(k)]);
        String[] parts = translate(b.toString(), cfg).split("\n", -1);
        if (parts.length == e - s) { for (int k = s; k < e; k++) texts[idx.get(k)] = parts[k - s]; return; }
        if (e - s == 1) { texts[idx.get(s)] = String.join(" ", parts).trim(); return; }
        int m = (s + e) / 2;
        batch(texts, idx, s, m, cfg);
        batch(texts, idx, m, e, cfg);
    }

    /** Translate gemtext while leaving ``` code blocks and => link targets untouched. */
    public static String translateGem(String gmi, Cfg cfg, P p) throws Exception {
        String[] lines = gmi.split("\n", -1);
        String[] prefixes = new String[lines.length];
        String[] texts = new String[lines.length];
        ArrayList<Integer> idx = new ArrayList<>();
        boolean code = false;
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            if (l.startsWith("```")) { code = !code; prefixes[i] = l; continue; }
            if (code || l.trim().isEmpty()) { prefixes[i] = l; continue; }
            if (l.startsWith("=>")) {
                String r = l.substring(2).trim();
                int sp = -1;
                for (int k = 0; k < r.length(); k++) if (Character.isWhitespace(r.charAt(k))) { sp = k; break; }
                if (sp < 0) { prefixes[i] = l; continue; }
                prefixes[i] = "=> " + r.substring(0, sp) + " ";
                texts[i] = r.substring(sp).trim();
            } else if (l.startsWith("###")) {
                prefixes[i] = "### "; texts[i] = l.substring(3).trim();
            } else if (l.startsWith("##")) {
                prefixes[i] = "## "; texts[i] = l.substring(2).trim();
            } else if (l.startsWith("#")) {
                prefixes[i] = "# "; texts[i] = l.substring(1).trim();
            } else if (l.startsWith(">")) {
                prefixes[i] = "> "; texts[i] = l.substring(1).trim();
            } else if (l.startsWith("* ")) {
                prefixes[i] = "* "; texts[i] = l.substring(2).trim();
            } else {
                prefixes[i] = ""; texts[i] = l;
            }
            if (!texts[i].isEmpty()) idx.add(i);
        }
        // lines go out joined by '\n' in batches of up to ~4000 chars; a batch that comes back with another
        // number of lines is split in half and sent again (not line by line, which runs into rate limits)
        return run(lines, prefixes, null, texts, idx, cfg, p);
    }

    /** Plain text, line by line (blank lines kept), so it can show progress like gemtext */
    public static String translateLines(String txt, Cfg cfg, P p) throws Exception {
        String[] lines = txt.split("\n", -1), pre = new String[lines.length], texts = new String[lines.length];
        ArrayList<Integer> idx = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            pre[i] = "";
            if (lines[i].trim().isEmpty()) pre[i] = lines[i]; else { texts[i] = lines[i]; idx.add(i); }
        }
        return run(lines, pre, null, texts, idx, cfg, p);
    }

    /** Called after each batch with the whole page: lines done so far translated, the rest as they were. */
    public interface P { void on(String page) throws Exception; }

    public static String translateGem(String gmi, Cfg cfg) throws Exception { return translateGem(gmi, cfg, null); }

    public static String translateGopher(String menu, Cfg cfg) throws Exception { return translateGopher(menu, cfg, null); }

    /** the first batch is small (~600 chars) so the top of the page comes back fast; later ones up to ~4000 */
    static String run(String[] lines, String[] pre, String[] rest, String[] texts, List<Integer> idx, Cfg cfg, P p) throws Exception {
        for (int st = 0; st < idx.size(); ) {
            int e = st, len = 0, max = st == 0 ? 600 : 4000;
            while (e < idx.size() && (e == st || len + 1 + texts[idx.get(e)].length() <= max)) len += 1 + texts[idx.get(e++)].length();
            batch(texts, idx, st, e, cfg);
            st = e;
            if (p != null && st < idx.size()) p.on(join(lines, pre, rest, texts));
        }
        return join(lines, pre, rest, texts);
    }

    static String join(String[] lines, String[] pre, String[] rest, String[] texts) {
        StringBuilder res = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) res.append('\n');
            if (rest != null) res.append(rest[i] == null ? lines[i] : rest[i].replace("\u0000", texts[i].replace("\t", " ").replace("\n", " ")));
            else { res.append(pre[i]); if (texts[i] != null) res.append(texts[i]); }
        }
        return res.toString();
    }

    /** Gopher menu: only the display text of each line goes out; type, selector, host and port stay as they are */
    public static String translateGopher(String menu, Cfg cfg, P p) throws Exception {
        String[] lines = menu.split("\n", -1);
        String[] texts = new String[lines.length], rest = new String[lines.length];
        ArrayList<Integer> idx = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].endsWith("\r") ? lines[i].substring(0, lines[i].length() - 1) : lines[i];
            if (l.length() < 2 || l.equals(".")) continue;
            int tab = l.indexOf('\t');
            String d = tab < 0 ? l.substring(1) : l.substring(1, tab);
            int a = 0, z = d.length();
            while (a < z && d.charAt(a) == ' ') a++;
            while (z > a && d.charAt(z - 1) == ' ') z--;
            if (a == z) continue;
            rest[i] = l.charAt(0) + d.substring(0, a) + "\u0000" + d.substring(z) + (tab < 0 ? "" : l.substring(tab));
            texts[i] = d.substring(a, z);
            idx.add(i);
        }
        return run(lines, null, rest, texts, idx, cfg, p);
    }
}
