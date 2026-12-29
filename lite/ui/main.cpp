// tsubu desktop-lite: an FLTK window over libtsubu (tsubu's Java core compiled by GraalVM native-image).
// No JVM, no AWT. Everything about the network lives in libtsubu; this file only draws and asks.
#include <FL/Fl.H>
#include <FL/Fl_Double_Window.H>
#include <FL/Fl_Input.H>
#include <FL/Fl_Button.H>
#include <FL/Fl_Menu_Button.H>
#include <FL/Fl_Text_Display.H>
#include <FL/Fl_Text_Buffer.H>
#include <FL/Fl_Box.H>
#include <FL/Fl_Native_File_Chooser.H>
#include <FL/fl_ask.H>
#include <FL/fl_draw.H>
#include <string>
#include <vector>
#include <map>
#include <thread>
#include <sstream>
#include <cstring>
#include <cstdlib>
#include <cstdint>
#include "libtsubu.h"

static graal_isolate_t *iso;

// one call into libtsubu from any thread
static std::string call(const std::string &cmd) {
    graal_isolatethread_t *th = nullptr;
    graal_attach_thread(iso, &th);
    char *r = tsubu_call(th, (char *)cmd.c_str());
    std::string s = r ? r : "";
    tsubu_free(th, r);
    graal_detach_thread(th);
    return s;
}

static std::vector<std::string> split(const std::string &s, char d) {
    std::vector<std::string> v; std::string cur;
    for (char c : s) { if (c == d) { v.push_back(cur); cur.clear(); } else cur += c; }
    v.push_back(cur); return v;
}

static Fl_Color hexc(const std::string &h, Fl_Color def) {
    std::string x = h.size() && h[0] == '#' ? h.substr(1) : "";
    if (x.size() == 3) x = std::string() + x[0] + x[0] + x[1] + x[1] + x[2] + x[2];
    if (x.size() < 6) return def;
    unsigned v = strtoul(x.substr(0, 6).c_str(), nullptr, 16);
    return fl_rgb_color(v >> 16, (v >> 8) & 255, v & 255);
}

struct Link { int a, b; std::string url; };

static const Fl_Font SANS = FL_FREE_FONT, SANSB = FL_FREE_FONT + 1, SANSI = FL_FREE_FONT + 2, MONO = FL_FREE_FONT + 3;
static Fl_Color BG = fl_rgb_color(0x14, 0x1a, 0x22), BAR = fl_rgb_color(0x10, 0x15, 0x1c), CHIP = fl_rgb_color(0x1f, 0x27, 0x33),
                FG = fl_rgb_color(0xd9, 0xd2, 0xc0), DIM = fl_rgb_color(0x7d, 0x87, 0x94), AC = fl_rgb_color(0xf2, 0xc4, 0x6b);
static int FS = 16;

class Page;
static void go(const std::string &u, bool push = true);

// the page: a text display whose link ranges navigate when clicked
class Page : public Fl_Text_Display {
public:
    std::vector<Link> links;
    Fl_Text_Display::Style_Table_Entry st[9];
    bool drawn = false;
    Page(int x, int y, int w, int h) : Fl_Text_Display(x, y, w, h) {}
    void draw() override { Fl_Text_Display::draw(); drawn = true; }
    bool atEnd() { return mTopLineNum + mNVisibleLines >= mNBufferLines; }
    void tint(Fl_Color bg) {
        for (Fl_Scrollbar *b : {mVScrollBar, mHScrollBar}) { b->box(FL_FLAT_BOX); b->slider(FL_FLAT_BOX); b->color(bg); b->selection_color(fl_color_average(bg, FG, 0.75f)); b->labelcolor(bg); }
    }
    const Link *at(int ex, int ey) {
        // xy_to_position divides by the line height, which is only known after the first draw
        if (!drawn || links.empty() || !buffer() || buffer()->length() == 0) return nullptr;
        int p = xy_to_position(ex, ey, Fl_Text_Display::CHARACTER_POS);
        for (auto &l : links) if (p >= l.a && p < l.b) return &l;
        return nullptr;
    }
    int handle(int e) override {
        if (e == FL_MOVE || e == FL_ENTER) { window()->cursor(at(Fl::event_x(), Fl::event_y()) ? FL_CURSOR_HAND : FL_CURSOR_DEFAULT); return 1; }
        if (e == FL_LEAVE) { window()->cursor(FL_CURSOR_DEFAULT); return 1; }
        if (e == FL_PUSH && Fl::event_button() == FL_LEFT_MOUSE) { if (at(Fl::event_x(), Fl::event_y())) return 1; }
        if (e == FL_RELEASE && Fl::event_button() == FL_LEFT_MOUSE) {
            const Link *l = at(Fl::event_x(), Fl::event_y());
            if (l) { std::string u = l->url; go(u); return 1; }
        }
        return Fl_Text_Display::handle(e);
    }
};

// a flat glyph button in the accent colour
class Glyph : public Fl_Button {
public:
    Glyph(int x, int y, int w, int h, const char *l) : Fl_Button(x, y, w, h, l) {
        box(FL_FLAT_BOX); down_box(FL_OVAL_BOX); color(BAR); down_color(CHIP); labelcolor(AC); labelsize(22); clear_visible_focus();
    }
};

// the rounded address field
class Addr : public Fl_Input {
public:
    Addr(int x, int y, int w, int h) : Fl_Input(x, y, w, h) {}
    void draw() override {
        fl_color(BAR); fl_rectf(x(), y(), w(), h());
        fl_color(CHIP); fl_pie(x(), y(), h(), h(), 90, 270); fl_pie(x() + w() - h(), y(), h(), h(), -90, 90); fl_rectf(x() + h() / 2, y(), w() - h(), h());
        int pad = h() / 2;
        Fl_Input_::drawtext(x() + pad, y() + 2, w() - 2 * pad, h() - 4);
    }
};

static Fl_Double_Window *win;
static Fl_Group *top;
static Addr *bar;
static Glyph *bk, *fw, *star;
static Fl_Menu_Button *menu;
static Page *view;
static Fl_Box *load;
static Fl_Text_Buffer *txt, *sty;
static std::vector<std::string> back_, fwd_;
static std::string cur, title_;
static int gen = 0;
// pages already seen come back from memory: back and forward never re-send a request
static std::map<std::string, std::string> pagecache;
// IRC: the page is the channel's log, the box under it sends; libtsubu keeps the connection, we poll it
static std::string ircId;
static Fl_Input *say = nullptr;
static void layout();
static void closeIrc() {
    if (ircId.empty()) return;
    call("irc\tclose\t" + ircId);
    ircId.clear();
    say->hide();
    layout();
}

static void layout() {
    int W = win->w(), H = win->h(), th = 58;
    top->resize(0, 0, W, th);
    bk->resize(8, 10, 38, 38); fw->resize(46, 10, 38, 38);
    bar->resize(92, 12, W - 92 - 96, 34);
    star->resize(W - 92, 10, 40, 38); menu->resize(W - 50, 10, 42, 38);
    load->resize(0, th, W, 2);
    // a readable column (at most ~820 px), centred; the window colour fills the sides
    int col = 820, pad = W > col + 48 ? (W - col) / 2 : 16;
    int sh = ircId.empty() ? 0 : 48;
    view->resize(pad, th + 2 + 14, W - 2 * pad, H - th - 2 - 14 - sh);
    if (say) say->resize(pad, H - 42, W - 2 * pad, 34);
    view->scrollbar_width(10);
    view->wrap_mode(Fl_Text_Display::WRAP_AT_BOUNDS, 0);
}

static void upd() {
    bk->labelcolor(back_.empty() ? DIM : AC); fw->labelcolor(fwd_.empty() ? DIM : AC);
    star->label(cur.size() && call("starred\t" + cur) == "1" ? "\xe2\x98\x85" : "\xe2\x98\x86");
    bk->redraw(); fw->redraw(); star->redraw();
}

// lay records out into the text buffer, with one style letter per byte
static void render(const std::string &r, bool keep = true) {
    closeIrc();
    std::string t, s;
    view->links.clear();
    Fl_Color bg = BG, fg = FG, lk = AC, h1 = AC;
    bool any = false;
    int col = 0;
    auto add = [&](const std::string &x, char c) { t += x; s.append(x.size(), c); };
    for (auto &line : split(r, '\n')) {
        if (line.empty()) continue;
        auto f = split(line, '\t');
        const std::string &k = f[0];
        std::string a = f.size() > 1 ? f[1] : "";
        if (k == "U") { cur = a; bar->value(a.c_str()); continue; }
        if (k == "T") { title_ = a; win->copy_label((a + " - tsubu").c_str()); continue; }
        if (k == "C") { bg = hexc(a, BG); fg = hexc(f.size() > 2 ? f[2] : "", FG); lk = hexc(f.size() > 3 ? f[3] : "", AC); h1 = hexc(f.size() > 4 ? f[4] : "", AC); continue; }
        if (any && (k == "1" || k == "2" || k == "3")) add("\n", 'A');
        any = true;
        if (k == "1") add(a + "\n", 'B');
        else if (k == "2") add(a + "\n", 'C');
        else if (k == "3") add(a + "\n", 'D');
        else if (k == "P") add(a + "\n", 'A');
        else if (k == "Q") add("  " + a + "\n", 'F');
        else if (k == "*") add("\xe2\x80\xa2 " + a + "\n", 'A');
        else if (k == "X") add(a + "\n", 'G');
        else if (k == "B") add("\n", 'A');
        else if (k == "L") {
            std::string g = f.size() > 3 && f[3].size() ? f[3] : "\xe2\x86\x92";
            add(g + " ", 'H');
            int st = t.size();
            add(f.size() > 2 ? f[2] : a, 'E');
            view->links.push_back({st, (int)t.size(), a});
            add("\n", 'A');
        }
        (void)col;
    }
    Fl_Text_Display::Style_Table_Entry e[9] = {
        // Fl_Text_Display gives every line the tallest style's height, so headings stay close to the body size
        {fg, SANS, FS}, {h1, SANSB, FS + 5}, {fg, SANSB, FS + 2}, {fg, SANSB, FS},
        {lk, SANS, FS}, {fg, SANSI, FS}, {fg, MONO, FS - 3}, {DIM, SANS, FS}, {fg, SANS, FS}};
    if (keep && r.rfind("U\t", 0) == 0) pagecache[cur] = r;
    memcpy(view->st, e, sizeof e);
    view->highlight_data(sty, view->st, 9, 'A', nullptr, nullptr);
    txt->text(t.c_str()); sty->text(s.c_str());
    view->color(bg); view->textcolor(fg); view->tint(bg);
    win->color(bg); win->redraw();
    view->scroll(0, 0);
    view->redraw();
    upd();
}

struct Res { int g; std::string url, r; bool push; };

static void done(void *p);

static void poll(void *) {
    if (ircId.empty()) return;
    std::string r = call("irc\tpoll\t" + ircId);
    if (r.size()) {
        bool end = view->atEnd() || txt->length() == 0;
        for (auto &line : split(r, '\n')) {
            auto f = split(line, '\t');
            if (f.size() < 5 || f[0] != "M") continue;
            int k = atoi(f[1].c_str());
            std::string t, s;
            auto add = [&](const std::string &x, char c) { t += x; s.append(x.size(), c); };
            add(f[2] + "  ", 'H');
            if (f[3].empty()) add(f[4], 'F');
            else {
                add(k == 3 ? "* " + f[3] + " " : f[3] + "  ", k == 2 ? 'D' : 'E');
                add(f[4], k == 4 ? 'D' : 'A');
            }
            add("\n", 'A');
            txt->append(t.c_str()); sty->append(s.c_str());
        }
        if (end) { view->insert_position(txt->length()); view->show_insert_position(); }
        view->redraw();
    }
    Fl::repeat_timeout(0.3, poll);
}

static void irc(const std::string &u) {
    ++gen;
    load->color(BAR); load->redraw();
    render("C\n", false);
    std::string r = call("irc\topen\t" + u);
    auto f = split(r, '\t');
    if (f[0] != "OK" || f.size() < 3) { render("C\n1\tError\nP\t" + r, false); return; }
    cur = u; bar->value(u.c_str());
    title_ = f[2]; win->copy_label((title_ + " - tsubu").c_str());
    ircId = f[1];
    say->show(); layout(); say->take_focus();
    Fl::remove_timeout(poll);
    Fl::add_timeout(0.3, poll);
    upd();
}

static void go(const std::string &u0, bool push) {
    std::string u = u0;
    if (u.find("://") == std::string::npos && u.rfind("about:", 0) != 0 && u.rfind("mailto:", 0) != 0) u = "gemini://" + u;
    if (push && cur.size() && cur != u) { back_.push_back(cur); fwd_.clear(); }
    closeIrc();
    if (u.rfind("irc://", 0) == 0 || u.rfind("ircs://", 0) == 0) { irc(u); return; }
    bar->value(u.c_str());
    load->color(AC); load->redraw();
    int g = ++gen;
    std::thread([g, u, push] {
        Res *r = new Res{g, u, call("fetch\t" + u), push};
        Fl::awake(done, r);
    }).detach();
    // nothing after 1 s: blank page; nothing after 5 s: give up and show the timeout page
    Fl::add_timeout(1.0, [](void *v) { if ((intptr_t)v == gen) { txt->text(""); sty->text(""); view->links.clear(); view->redraw(); } }, (void *)(intptr_t)g);
    static std::string pendingUrl;
    pendingUrl = u;
    Fl::add_timeout(5.0, [](void *v) {
        if ((intptr_t)v != gen) return;
        // no ++gen: an answer that turns up later still replaces this page
        load->color(BAR); load->redraw();
        render(call("timedout\t" + pendingUrl), false);
    }, (void *)(intptr_t)g);
}

static void raw(const std::string &cmd, const std::string &u) {
    load->color(AC); load->redraw();
    int g = ++gen;
    std::thread([g, cmd, u] { Res *r = new Res{g, u, call(cmd), false}; Fl::awake(done, r); }).detach();
}

static std::string enc(const std::string &s) {
    static const char *hx = "0123456789ABCDEF"; std::string o;
    for (unsigned char c : s) { if (isalnum(c) || strchr("-_.~", c)) o += c; else { o += '%'; o += hx[c >> 4]; o += hx[c & 15]; } }
    return o;
}

static void done(void *p) {
    Res *r = (Res *)p;
    if (r->g != gen) { delete r; return; }
    load->color(BAR); load->redraw();
    ++gen; // the answer is in: the 1 s and 5 s timers for this load stand down
    auto f = split(r->r.substr(0, r->r.find('\n')), '\t');
    const std::string &k = f[0];
    if (k == "ASK") {
        const char *a = f[1] == "1" ? fl_password("%s", "", f[2].c_str()) : fl_input("%s", "", f[2].c_str());
        if (a) { std::string u = f[3]; size_t q = u.find('?'); if (q != std::string::npos) u = u.substr(0, q);
                 std::string to = u.rfind("gopher:", 0) == 0 ? u + "%09" + enc(a) : u + "?" + enc(a);
                 if (f[1] == "1") call("secret\t" + to);
                 go(to, false); }
        else bar->value(cur.c_str());
    } else if (k == "CERT") {
        const char *cn = fl_input("%s\n\nCreate an identity for %s? Name (CN):", "tsubu", f[2].c_str(), f[1].c_str());
        if (cn) { call("newid\t" + f[1] + "\t" + cn); go(f[3], false); } else bar->value(cur.c_str());
    } else if (k == "PIN") {
        if (fl_choice("The certificate of %s has changed.\n\nPinned: %s\nNow:    %s\n\nTrust the new one?", "Keep old", "Trust new", nullptr, f[1].c_str(), f[2].c_str(), f[3].c_str()) == 1) { call("trust\t" + f[1] + "\t" + f[3]); go(f[4], false); }
        else bar->value(cur.c_str());
    } else if (k == "EXT") {
        std::string u = f[1];
#ifdef _WIN32
        std::string c = "start \"\" \"" + u + "\"";
#elif __APPLE__
        std::string c = "open '" + u + "'";
#else
        std::string c = "xdg-open '" + u + "' >/dev/null 2>&1 &";
#endif
        if (u.find('\'') == std::string::npos) (void)!system(c.c_str());
        bar->value(cur.c_str());
    } else if (k == "MISFIN") {
        std::string to = f[1].size() > 9 ? f[1].substr(9) : "";
        const char *t = fl_input("Send Misfin mail to (user@host):", to.c_str());
        const char *m = t ? fl_input("Message (one line):", "") : nullptr;
        if (t && m) raw("misfin\tmisfin://" + std::string(t) + "\t" + m, cur); else bar->value(cur.c_str());
    } else if (k == "TITAN") {
        int c = fl_choice("Upload to %s", "Cancel", "Text", "File", f[1].c_str());
        if (c == 1) { const char *t = fl_input("Text to upload (one line):", ""); if (t) raw("titan\t" + f[1] + "\ttext\t" + t, cur); }
        else if (c == 2) { Fl_Native_File_Chooser fc; fc.type(Fl_Native_File_Chooser::BROWSE_FILE); if (fc.show() == 0) raw("titan\t" + f[1] + "\tfile\t" + fc.filename(), cur); }
        bar->value(cur.c_str());
    } else if (k == "ERR") {
        render("C\n1\tError\nP\t" + (f.size() > 1 ? f[1] : std::string()));
    } else render(r->r);
    delete r;
}

static void menu_cb(Fl_Widget *, void *v) {
    std::string a = (const char *)v;
    if (a == "home") go("about:home");
    else if (a == "bm") go("about:bookmarks");
    else if (a == "hist") go("about:history");
    else if (a == "reload") { if (cur.size()) go(cur, false); }
    else if (a == "copy") Fl::copy(cur.c_str(), cur.size(), 1);
    else if (a == "misfin") go("misfin://");
    else if (a == "titan") { std::string u = cur.rfind("gemini://", 0) == 0 ? "titan://" + cur.substr(9) : cur; const char *t = fl_input("Titan URL to upload to:", u.c_str()); if (t) go(t); }
    else if (a == "pem") {
        Fl_Native_File_Chooser fc; fc.title("Identity PEM (certificate + key)"); fc.type(Fl_Native_File_Chooser::BROWSE_FILE);
        if (fc.show() == 0) { const char *h = fl_input("Use it for which host? (\"misfin\" = Misfin sender)", "misfin"); if (h) { std::string r = call("importpem\t" + std::string(fc.filename()) + "\t" + h); fl_message("%s", r.c_str()); } }
    }
    else if (a == "bigger") { FS = FS < 30 ? FS + 1 : FS; if (cur.size()) go(cur, false); }
    else if (a == "smaller") { FS = FS > 10 ? FS - 1 : FS; if (cur.size()) go(cur, false); }
    else if (a == "quit") win->hide();
}

static int keys(int e) {
    if (e != FL_SHORTCUT) return 0;
    int k = Fl::event_key(); bool c = Fl::event_state(FL_CTRL | FL_COMMAND);
    if (c && k == 'l') { bar->take_focus(); bar->insert_position(0, bar->size()); return 1; }
    if (c && k == 'r') { if (cur.size()) go(cur, false); return 1; }
    if (c && k == 'd') { star->do_callback(); return 1; }
    if (Fl::event_state(FL_ALT) && k == FL_Left) { bk->do_callback(); return 1; }
    if (Fl::event_state(FL_ALT) && k == FL_Right) { fw->do_callback(); return 1; }
    return 0;
}

class Win : public Fl_Double_Window {
public:
    Win(int w, int h, const char *l) : Fl_Double_Window(w, h, l) {}
    void resize(int x, int y, int w, int h) override { Fl_Double_Window::resize(x, y, w, h); layout(); }
};

int main(int argc, char **argv) {
    if (graal_create_isolate(nullptr, &iso, nullptr) != 0) { fprintf(stderr, "libtsubu: could not start\n"); return 1; }
    Fl::lock();
#ifdef _WIN32
    Fl::set_font(SANS, " Yu Gothic UI"); Fl::set_font(SANSB, "BYu Gothic UI"); Fl::set_font(SANSI, "IYu Gothic UI"); Fl::set_font(MONO, " Consolas");
#elif __APPLE__
    Fl::set_font(SANS, " Hiragino Sans W3"); Fl::set_font(SANSB, " Hiragino Sans W6"); Fl::set_font(SANSI, " Hiragino Sans W3"); Fl::set_font(MONO, " Menlo-Regular");
#else
    Fl::set_font(SANS, " sans"); Fl::set_font(SANSB, "Bsans"); Fl::set_font(SANSI, "Isans"); Fl::set_font(MONO, " monospace");
#endif
    Fl::scheme("none");
    Fl::background(0x10, 0x15, 0x1c); Fl::foreground(0xd9, 0xd2, 0xc0); Fl::background2(0x1f, 0x27, 0x33);
    Fl::set_color(FL_SELECTION_COLOR, 0x3a, 0x46, 0x56);
    fl_message_font(SANS, 15);
    win = new Win(940, 900, "tsubu");
    win->color(BG);
    top = new Fl_Group(0, 0, 940, 58); top->box(FL_FLAT_BOX); top->color(BAR);
    bk = new Glyph(8, 10, 38, 38, "\xe2\x80\xb9");
    bk->callback([](Fl_Widget *, void *) { if (!back_.empty()) { fwd_.push_back(cur); std::string u = back_.back(); back_.pop_back(); auto c = pagecache.find(u); if (c != pagecache.end()) { ++gen; load->color(BAR); render(c->second); } else go(u, false); } });
    fw = new Glyph(46, 10, 38, 38, "\xe2\x80\xba");
    fw->callback([](Fl_Widget *, void *) { if (!fwd_.empty()) { back_.push_back(cur); std::string u = fwd_.back(); fwd_.pop_back(); auto c = pagecache.find(u); if (c != pagecache.end()) { ++gen; load->color(BAR); render(c->second); } else go(u, false); } });
    bar = new Addr(92, 12, 760, 34);
    bar->box(FL_FLAT_BOX); bar->color(CHIP); bar->textcolor(FG); bar->cursor_color(AC); bar->textfont(SANS); bar->textsize(15);
    bar->when(FL_WHEN_ENTER_KEY_ALWAYS);
    bar->callback([](Fl_Widget *, void *) { view->take_focus(); go(bar->value()); });
    star = new Glyph(848, 10, 40, 38, "\xe2\x98\x86"); star->labelsize(20);
    star->callback([](Fl_Widget *, void *) { if (cur.size() && cur.rfind("about:", 0) != 0) { call("star\t" + cur + "\t" + title_); upd(); } });
    menu = new Fl_Menu_Button(890, 10, 42, 38, "\xe2\x8b\xaf");
    menu->box(FL_FLAT_BOX); menu->down_box(FL_FLAT_BOX); menu->color(BAR); menu->labelcolor(AC); menu->labelsize(20); menu->clear_visible_focus();
    menu->textcolor(FG); menu->textfont(SANS); menu->textsize(14);
    menu->add("Home", 0, menu_cb, (void *)"home");
    menu->add("Bookmarks", 0, menu_cb, (void *)"bm");
    menu->add("History", 0, menu_cb, (void *)"hist", FL_MENU_DIVIDER);
    menu->add("Reload", 0, menu_cb, (void *)"reload");
    menu->add("Copy link", 0, menu_cb, (void *)"copy");
    menu->add("Text bigger", 0, menu_cb, (void *)"bigger");
    menu->add("Text smaller", 0, menu_cb, (void *)"smaller", FL_MENU_DIVIDER);
    menu->add("Upload here (Titan)", 0, menu_cb, (void *)"titan");
    menu->add("Send Misfin mail", 0, menu_cb, (void *)"misfin");
    menu->add("Import identity (PEM)", 0, menu_cb, (void *)"pem", FL_MENU_DIVIDER);
    menu->add("Quit", 0, menu_cb, (void *)"quit");
    top->end();
    load = new Fl_Box(0, 58, 940, 2); load->box(FL_FLAT_BOX); load->color(BAR);
    view = new Page(0, 60, 940, 840);
    txt = new Fl_Text_Buffer(); sty = new Fl_Text_Buffer();
    view->buffer(txt);
    view->box(FL_FLAT_BOX); view->color(BG); view->textfont(SANS); view->textsize(FS); view->textcolor(FG);
    view->selection_color(fl_rgb_color(0x3a, 0x46, 0x56));
    view->scrollbar_align(FL_ALIGN_RIGHT);
    view->linenumber_width(0);
    view->cursor_style(Fl_Text_Display::CARET_CURSOR); view->hide_cursor();
    say = new Fl_Input(0, 860, 940, 34);
    say->box(FL_FLAT_BOX); say->color(CHIP); say->textcolor(FG); say->cursor_color(AC); say->textfont(SANS); say->textsize(15);
    say->when(FL_WHEN_ENTER_KEY_ALWAYS);
    say->callback([](Fl_Widget *, void *) {
        std::string m = say->value();
        for (auto &c : m) if (c == '\t') c = ' ';
        if (!ircId.empty() && m.size()) call("irc\tsay\t" + ircId + "\t" + m);
        say->value("");
    });
    say->hide();
    win->end();
    win->resizable(view);
    Fl::add_handler(keys);
    layout();
    win->show(1, argv);
    go(argc > 1 ? argv[1] : "about:home", false);
    return Fl::run();
}
