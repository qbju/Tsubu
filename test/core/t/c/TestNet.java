package t.c;

import java.util.*;
import javax.net.ssl.KeyManager;

/** a host without a screen: pages become tagged strings, prompts are recorded */
class TestNet extends Net<String> {
    final Map<String, String> pins = new HashMap<>();
    final Map<String, KeyManager> keys = new HashMap<>();
    final List<String> events = new ArrayList<>();
    final String[] fin = new String[5];
    String lastBase, misfin;
    boolean lastSpartan, gsEnabled, dark = true, styleNow;
    int mode;
    HashMap<String, String> lastStyle;

    String get(String u) throws Exception { Arrays.fill(fin, null); return fetch(u, 0, fin); }

    protected String text(String s) { return "TEXT:" + s; }
    protected String gem(String s, String base, boolean spartan, String[] f, HashMap<String, String> gs) {
        lastBase = base; lastSpartan = spartan; lastStyle = gs;
        return "GEM:" + s;
    }
    protected String body(byte[] b, String mime, String u, boolean spartan, String[] f, HashMap<String, String> gs) throws Exception {
        lastSpartan = spartan; lastStyle = gs;
        return "BODY[" + mime + "]:" + new String(b, "UTF-8");
    }
    protected String mono(String s) { return "MONO:" + s; }
    protected String gophermenu(String s) { return "MENU:" + s; }
    protected String nexdir(String s, String base) { lastBase = base; return "DIR:" + s; }
    protected String about(String u, String[] f) { return "ABOUT:" + u; }
    protected void ask(String p, String u, boolean secret, boolean spartan) { events.add("ask|" + p + "|" + u + "|" + secret + "|" + spartan); }
    protected void newId(String host, String u, String meta) { events.add("newId|" + host + "|" + u + "|" + meta); }
    protected void gform(String blk, String u) { events.add("gform|" + blk); }
    protected void titan(String u) { events.add("titan|" + u); }
    protected String misfinMsg(String u) { return misfin; }
    protected void external(String u) { events.add("external|" + u); }
    protected String pin(String k) { return pins.get(k); }
    protected void pin(String k, String fp) { pins.put(k, fp); }
    protected KeyManager key(String al) { return keys.get(al); }
    protected boolean gsOn() { return gsEnabled; }
    protected int gsMode() { return mode; }
    protected boolean night() { return dark; }
    protected boolean styleNow() { return styleNow; }
}
