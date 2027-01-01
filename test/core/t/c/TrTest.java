package t.c;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

/** template-driven HTTP translator (Tr.java) */
@Timeout(30)
class TrTest {
    @Test void placeholdersAndJsonEscaping() {
        assertEquals("a\\\"b\\\\c\\nd\\u0001", Tr.jsonEsc("a\"b\\c\nd\u0001"));
        assertEquals("a\"b\\c\nあ", Tr.jsonUnesc("a\\\"b\\\\c\\n\\u3042"));
        assertEquals(
            "https://x/t?tl=ja&q=hello%20world",
            Tr.apply("https://x/t?tl={{lang}}&q={{text}}", "hello world", "ja", true));
        assertEquals(
            "{\"q\":\"a\\\"b\\nc\",\"raw\":\"a\"b\nc\",\"to\":\"ja\"}",
            Tr.apply("{\"q\":\"{{text_json}}\",\"raw\":\"{{text_raw}}\",\"to\":\"{{lang}}\"}", "a\"b\nc", "ja", false));
    }

    @Test void regexExtractionAndErrors() throws Exception {
        String gtx = "[[[\"こん\",\"Hi\",null,null],[\"にちは\",\"there\"]],null,\"en\"]";
        assertEquals("こんにちは", Tr.extract(gtx, "\\[\"((?:\\\\.|[^\"\\\\])*)\"", true));
        assertEquals("a\\nb", Tr.extract("val=a\\nb", "val=(\\S+)", false));
        assertEquals("123", Tr.extract("id:123", "\\d+", false));
        assertEquals("hi\nthere", Tr.extract("hi\\nthere", "", true));
        assertThrows(IOException.class, () -> Tr.extract("{}", "\"text\":\"(.*?)\"", true));
    }

    @Test void presetsArePopulated() throws Exception {
        Tr.Cfg g = Tr.preset("google", "ja");
        String dj = "{\"sentences\":[{\"trans\":\"こんにちは\\n\",\"orig\":\"Hello\\n\"},{\"trans\":\"世界\",\"orig\":\"world\"}],\"src\":\"en\"}";
        assertEquals("こんにちは\n世界", Tr.extract(dj, g.regex, g.jsonUnescape), "only the translations, no hashes or language codes");
        assertTrue(g.url.contains("{{text}}") && g.body.isEmpty());
        Tr.Cfg d = Tr.preset("deepl", "ja");
        assertTrue(d.headers.contains("Authorization:") && d.body.contains("{{text_json}}") && "JA".equals(d.lang));
        Tr.Cfg l = Tr.preset("libre", "ja");
        assertTrue(l.body.contains("{{text_json}}") && !l.regex.isEmpty());
    }

    @Test void getPostHeadersAndHttpError() throws Exception {
        AtomicReference<String> seenMethod = new AtomicReference<>();
        AtomicReference<String> seenQuery = new AtomicReference<>();
        AtomicReference<String> seenAuth = new AtomicReference<>();
        AtomicReference<String> seenBody = new AtomicReference<>();

        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = srv.getAddress().getPort();
        srv.createContext("/get", ex -> {
            seenMethod.set(ex.getRequestMethod());
            seenQuery.set(ex.getRequestURI().getRawQuery());
            byte[] resp = "[[[\"\\u3053\\u3093\\u306b\\u3061\\u306f\",\"hello\"]]]".getBytes("UTF-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.createContext("/post", ex -> {
            seenMethod.set(ex.getRequestMethod());
            seenAuth.set(ex.getRequestHeaders().getFirst("Authorization"));
            seenBody.set(new String(ex.getRequestBody().readAllBytes(), "UTF-8"));
            byte[] resp = "{\"translations\":[{\"text\":\"やあ\\n世界\"}]}".getBytes("UTF-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.createContext("/err", ex -> {
            byte[] resp = "bad key".getBytes("UTF-8");
            ex.sendResponseHeaders(403, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.start();
        try {
            Tr.Cfg getCfg = new Tr.Cfg(
                "http://127.0.0.1:" + port + "/get?tl={{lang}}&q={{text}}",
                "", "", "\\[\"((?:\\\\.|[^\"\\\\])*)\"", "ja", true);
            assertEquals("こんにちは", Tr.translate("hello world", getCfg));
            assertEquals("GET", seenMethod.get());
            assertEquals("tl=ja&q=hello%20world", seenQuery.get());

            Tr.Cfg postCfg = new Tr.Cfg(
                "http://127.0.0.1:" + port + "/post",
                "Authorization: DeepL-Auth-Key abc\nContent-Type: application/json",
                "{\"text\":[\"{{text_json}}\"],\"target_lang\":\"{{lang}}\"}",
                "\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"",
                "JA", true);
            assertEquals("やあ\n世界", Tr.translate("hi\n\"world\"", postCfg));
            assertEquals("POST", seenMethod.get());
            assertEquals("DeepL-Auth-Key abc", seenAuth.get());
            assertEquals("{\"text\":[\"hi\\n\\\"world\\\"\"],\"target_lang\":\"JA\"}", seenBody.get());

            Tr.Cfg errCfg = new Tr.Cfg("http://127.0.0.1:" + port + "/err", "", "", "(.*)", "ja", false);
            IOException e = assertThrows(IOException.class, () -> Tr.translate("hi", errCfg));
            assertTrue(e.getMessage().contains("403") && e.getMessage().contains("bad key"), e.getMessage());
        } finally {
            srv.stop(0);
        }
    }

    @Test void translateGemPreservesStructureAndCodeBlocks() throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = srv.getAddress().getPort();
        srv.createContext("/t", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), "UTF-8");
            // Prefix every line with "[JA] "
            StringBuilder out = new StringBuilder();
            String[] lines = body.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) out.append('\n');
                out.append("[JA] ").append(lines[i]);
            }
            byte[] resp = out.toString().getBytes("UTF-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.start();
        try {
            Tr.Cfg cfg = new Tr.Cfg("http://127.0.0.1:" + port + "/t", "", "{{text_raw}}", "", "ja", false);
            String src = String.join("\n",
                "# Title",
                "Hello world",
                "=> gemini://example.org/a Link label",
                "=> gemini://example.org/bare",
                "> Quote",
                "* Item",
                "```sh",
                "echo # untouched",
                "```");
            String expected = String.join("\n",
                "# [JA] Title",
                "[JA] Hello world",
                "=> gemini://example.org/a [JA] Link label",
                "=> gemini://example.org/bare",
                "> [JA] Quote",
                "* [JA] Item",
                "```sh",
                "echo # untouched",
                "```");
            assertEquals(expected, Tr.translateGem(src, cfg));
        } finally {
            srv.stop(0);
        }
    }

    @Test void translateGopherOnlyTouchesDisplayText() throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/t", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), "UTF-8");
            StringBuilder out = new StringBuilder();
            String[] lines = body.split("\n", -1);
            for (int i = 0; i < lines.length; i++) { if (i > 0) out.append('\n'); out.append("[JA] ").append(lines[i]); }
            byte[] resp = out.toString().getBytes("UTF-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.start();
        try {
            Tr.Cfg cfg = new Tr.Cfg("http://127.0.0.1:" + srv.getAddress().getPort() + "/t", "", "{{text_raw}}", "", "ja", false);
            String src = "i  Welcome \tfake\t(NULL)\t0\r\n1Docs\t/docs\texample.org\t70\r\ni\t\terror.host\t1\r\n.\r\n";
            String exp = "i  [JA] Welcome \tfake\t(NULL)\t0\n1[JA] Docs\t/docs\texample.org\t70\ni\t\terror.host\t1\r\n.\r\n";
            assertEquals(exp, Tr.translateGopher(src, cfg));
        } finally {
            srv.stop(0);
        }
    }

    @Test void translateGemReportsProgressPerBatch() throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/t", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), "UTF-8");
            byte[] resp = body.toUpperCase().getBytes("UTF-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.start();
        try {
            Tr.Cfg cfg = new Tr.Cfg("http://127.0.0.1:" + srv.getAddress().getPort() + "/t", "", "{{text_raw}}", "", "ja", false);
            StringBuilder src = new StringBuilder();
            for (int i = 0; i < 60; i++) src.append(i > 0 ? "\n" : "").append("line number ").append(i).append(" with some words in it ok");
            java.util.List<String> seen = new java.util.ArrayList<>();
            String out = Tr.translateGem(src.toString(), cfg, seen::add);
            assertTrue(seen.size() >= 1);
            assertTrue(seen.get(0).startsWith("LINE NUMBER 0"));
            assertTrue(seen.get(0).endsWith("line number 59 with some words in it ok"));
            assertEquals(src.toString().toUpperCase(), out);
            assertEquals(src.toString().toUpperCase(), Tr.translateLines(src.toString(), cfg, null));
        } finally {
            srv.stop(0);
        }
    }

    @Test void busyServerIsRetriedThenReported() throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final int[] n = {0};
        srv.createContext("/once", ex -> {
            boolean busy = n[0]++ == 0;
            byte[] resp = (busy ? "slow down" : "val=ok").getBytes("UTF-8");
            if (busy) ex.getResponseHeaders().add("Retry-After", "1");
            ex.sendResponseHeaders(busy ? 429 : 200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });
        srv.createContext("/always", ex -> {
            ex.getResponseHeaders().add("Retry-After", "1");
            ex.sendResponseHeaders(429, -1);
            ex.close();
        });
        srv.start();
        try {
            String base = "http://127.0.0.1:" + srv.getAddress().getPort();
            assertEquals("ok", Tr.translate("x", new Tr.Cfg(base + "/once?q={{text}}", "", "", "val=(\\S+)", "ja", false)));
            assertEquals(2, n[0]);
            IOException e = assertThrows(IOException.class, () -> Tr.translate("x", new Tr.Cfg(base + "/always?q={{text}}", "", "", "", "ja", false)));
            assertTrue(e.getMessage().contains("429"));
        } finally { srv.stop(0); }
    }
}
