package t.d;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.*;

/** bookmarks of the desktop window: the star, about:bookmarks, the home page and the file on disk (user.home is test/out/home-desktop) */
class BookmarkTest {
    Main app;

    static File file() { return new File(Main.DIR, "bookmarks"); }

    @BeforeEach void start() throws Exception {
        assertTrue(Main.DIR.getPath().contains("home-desktop"), "refusing to touch a real ~/.tsubu");
        Main.DIR.mkdirs();
        file().delete();
        SwingUtilities.invokeAndWait(() -> {
            app = new Main();
            app.set.clear();
            app.bk = new W.Btn("<", null);
            app.fw = new W.Btn(">", null);
            app.star = new W.Btn("\u2606", null);
            app.t = new Main.Tab();
        });
    }

    @AfterEach void stop() { app.f.dispose(); }

    void star(String url, String title) {
        app.cur = url;
        app.t.title = title;
        app.star();
    }

    @Test void starAddsAndRemoves() throws Exception {
        star("gemini://a.example/", "A");
        assertEquals("\u2605", app.star.getText());
        assertEquals(List.of("gemini://a.example/ A"), Files.readAllLines(file().toPath()));
        app.star();
        assertEquals("\u2606", app.star.getText());
        assertTrue(Files.readAllLines(file().toPath()).isEmpty());
    }

    @Test void nothingAndAboutPagesAreNotBookmarked() {
        star(null, "x");
        star("about:home", "x");
        assertTrue(app.bm.isEmpty());
    }

    @Test void sensitiveAnswersAreNotWrittenDown() throws Exception {
        String u = "gemini://a.example/login?hunter2";
        t.c.Net.SECRET.add(u);
        try {
            star(u, "Login");
            assertFalse(new String(Files.readAllBytes(file().toPath()), "UTF-8").contains("hunter2"));
        } finally { t.c.Net.SECRET.remove(u); }
    }

    @Test void surviveARestartInOrderWithUnicodeAndSpaces() {
        star("gemini://b.example/", "日本語 の ページ");
        star("gopher://a.example/1/", "two\nlines");
        Map<String, String> again = new LinkedHashMap<>();
        app.loadList("bookmarks", again);
        assertEquals(List.of("gemini://b.example/", "gopher://a.example/1/"), new ArrayList<>(again.keySet()));
        assertEquals("日本語 の ページ", again.get("gemini://b.example/"));
        assertEquals("two lines", again.get("gopher://a.example/1/"));
    }

    @Test void aMissingFileIsAnEmptyList() {
        Map<String, String> m = new LinkedHashMap<>();
        app.loadList("bookmarks", m);
        assertTrue(m.isEmpty());
    }

    @Test void bookmarksPageAndHomePageListThem() {
        String[] fin = new String[5];
        assertTrue(app.about("about:bookmarks", fin).contains("No bookmarks yet"));
        assertFalse(app.about("about:home", fin).contains("## bookmarks"));
        star("gemini://a.example/", "Capsule A");
        String p = app.about("about:bookmarks", fin);
        assertEquals("Bookmarks", fin[1]);
        assertTrue(p.contains("gemini://a.example/") && p.contains("Capsule A"), p);
        assertTrue(app.about("about:home", fin).contains("Capsule A"));
    }
}
