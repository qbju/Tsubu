package t.c;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.*;

/** MIME and Japanese encodings in articles */
@Timeout(40)
class UsenetTest {
    String article(String headers, String body) throws Exception {
        Map<String, String> a = new HashMap<>();
        a.put("MODE READER", "200 ok\r\n");
        a.put("ARTICLE <1@x>", "220 1 <1@x>\r\n" + headers + "\r\n" + body + ".\r\n");
        try (Fake f = ProtocolTest.session("200 news\r\n", a)) {
            return new TestNet().get("nntp://127.0.0.1:" + f.port + "/1@x");
        }
    }

    @Test void multipartAlternativePrefersPlainText() throws Exception {
        String p = article("Content-Type: multipart/alternative; boundary=\"B\"\r\n",
            "--B\r\nContent-Type: text/html\r\n\r\n<b>html</b>\r\n--B\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n5pel5pys6Kqe\r\n--B--\r\n");
        assertTrue(p.contains("日本語"), p);
        assertFalse(p.contains("<b>"), p);
    }

    @Test void attachmentsAreNamedNotShown() throws Exception {
        String p = article("Content-Type: multipart/mixed; boundary=B\r\n",
            "--B\r\nContent-Type: text/plain\r\n\r\nsee attached\r\n--B\r\nContent-Type: application/zip\r\nContent-Disposition: attachment; filename=\"a.zip\"\r\n\r\nUEsDBA\r\n--B--\r\n");
        assertTrue(p.contains("see attached") && p.contains("[a.zip, application/zip]"), p);
        assertFalse(p.contains("UEsDBA"), p);
    }

    @Test void aPartWithoutHeadersIsPlainText() throws Exception {
        String p = article("Content-Type: multipart/mixed; boundary=B\r\n", "--B\r\n\r\nno headers here\r\n--B--\r\n");
        assertTrue(p.contains("no headers here"), p);
    }

    @Test void iso2022jpWithAndWithoutACharset() throws Exception {
        String jp = new String("日本語".getBytes("ISO-2022-JP"), "ISO-8859-1");
        String subject = "Subject: =?ISO-2022-JP?B?" + Base64.getEncoder().encodeToString("件名".getBytes("ISO-2022-JP")) + "?=\r\n";
        for (String type : new String[]{"Content-Type: text/plain; charset=ISO-2022-JP\r\n", ""}) {
            String p = article(subject + type, jp + "\r\n");
            assertTrue(p.contains("# 件名") && p.contains("日本語"), p);
        }
    }
}
