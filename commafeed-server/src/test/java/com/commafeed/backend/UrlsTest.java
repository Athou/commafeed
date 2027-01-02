package com.commafeed.backend;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class UrlsTest {

    @Test
    void testNormalizationMergesEquivalentUrls() {
        String expected = "http://example.com/feed";
        Assertions.assertEquals(expected, Urls.normalize("http://example.com/feed"));
        Assertions.assertEquals(expected, Urls.normalize("https://example.com/feed"));
        Assertions.assertEquals(expected, Urls.normalize("http://www.example.com/feed"));
        Assertions.assertEquals(expected, Urls.normalize("http://EXAmPLe.com/FEed"));
        Assertions.assertEquals(expected, Urls.normalize("http://example.com/feed/"));
        Assertions.assertEquals(expected, Urls.normalize("http://example.com/feed#fragment"));
        Assertions.assertEquals(expected, Urls.normalize("http://example.com:80/feed"));
        Assertions.assertEquals(expected, Urls.normalize("https://example.com:443/feed"));
        Assertions.assertEquals(expected, Urls.normalize("http://example.com/a/..//feed"));

        // root path
        Assertions.assertEquals("http://example.com", Urls.normalize("http://example.com"));
        Assertions.assertEquals("http://example.com", Urls.normalize("http://example.com/"));

        // query parameters
        String expectedWithQuery = "http://example.com/feed?a=1&b=2";
        Assertions.assertEquals(expectedWithQuery, Urls.normalize("http://example.com/feed?a=1&b=2"));
        Assertions.assertEquals(expectedWithQuery, Urls.normalize("http://example.com/feed?b=2&a=1"));
        Assertions.assertEquals(expectedWithQuery, Urls.normalize("http://example.com/feed/?a=1&b=2"));

        // percent-encoding
        String expectedWithUrlInQuery = "http://example.com/feed?max=10&url=http://other.com/feed";
        Assertions.assertEquals(
                expectedWithUrlInQuery,
                Urls.normalize("http://example.com/feed?url=http%3A%2F%2Fother.com%2Ffeed&max=10"));
        Assertions.assertEquals(
                expectedWithUrlInQuery, Urls.normalize("http://example.com/feed?url=http://other.com/feed&max=10"));
    }

    @Test
    void testNormalizationMergesFeedburnerUrls() {
        String expected = "http://feeds.feedburner.com/frandroid";
        Assertions.assertEquals(expected, Urls.normalize("http://feeds.feedburner.com/Frandroid"));
        Assertions.assertEquals(expected, Urls.normalize("http://feeds2.feedburner.com/frandroid"));
        Assertions.assertEquals(expected, Urls.normalize("http://feedproxy.google.com/frandroid"));
        Assertions.assertEquals(expected, Urls.normalize("http://feeds.feedburner.com/Frandroid/"));
        Assertions.assertEquals(expected, Urls.normalize("http://feeds.feedburner.com/Frandroid?format=rss"));
    }

    @Test
    void testNormalizationIgnoresFeedburnerInQuery() {
        Assertions.assertEquals(
                "http://example.com/feed?url=http://feeds.feedburner.com/frandroid",
                Urls.normalize("http://example.com/feed?url=http://feeds.feedburner.com/Frandroid"));
        Assertions.assertEquals(
                "http://example.com/feed?url=http://feeds2.feedburner.com/frandroid",
                Urls.normalize("http://example.com/feed?url=http://feeds2.feedburner.com/Frandroid"));
    }

    @Test
    void testNormalizationKeepsDifferentUrlsDistinct() {
        List<String> urls =
                List.of(
                        "http://example.com/feed",
                        "http://example.com/other",
                        "http://example.com/feed/other",
                        "http://example.org/feed",
                        "http://blog.example.com/feed",
                        "http://example.com:8080/feed",
                        "http://example.com/feed?a=1",
                        "http://example.com/feed?a=2",
                        "http://example.com/feed?a=1&b=2",
                        "http://example.com/feed?token=0123456789abcdef",
                        "http://example.com/feed?token=fedcba9876543210");
        Assertions.assertEquals(urls.size(), urls.stream().map(Urls::normalize).distinct().count());
    }

    @Test
    void testNormalizationOfNull() {
        Assertions.assertNull(Urls.normalize(null));
    }

    @Test
    void testNormalizationKeepsUrlsWithCredentialsDistinct() {
        String noCredentials = "https://private.example/feed.xml";
        String userA = "https://victim:sid@private.example/feed.xml";
        String userACaseChanged = "https://victim:SID@private.example/feed.xml";
        String userAHttp = "http://victim:sid@private.example/feed.xml";
        String userB = "https://other:secret@private.example/feed.xml";
        String usernameOnly = "https://victim@private.example/feed.xml";

        Assertions.assertEquals(userA, Urls.normalize(userA));

        Assertions.assertNotEquals(Urls.normalize(noCredentials), Urls.normalize(userA));
        Assertions.assertNotEquals(Urls.normalize(userA), Urls.normalize(userACaseChanged));
        Assertions.assertNotEquals(Urls.normalize(userA), Urls.normalize(userAHttp));
        Assertions.assertNotEquals(Urls.normalize(userA), Urls.normalize(userB));
        Assertions.assertNotEquals(Urls.normalize(noCredentials), Urls.normalize(usernameOnly));
    }

    @Test
    void testNormalizationKeepsUrlsWithSessionIdsDistinct() {
        String noSession = "https://private.example/feed.xml";
        List<String> urls =
                List.of(
                        noSession,
                        "https://private.example/feed.xml?sid=0123456789abcdef",
                        "https://private.example/feed.xml?sid=fedcba9876543210",
                        "https://private.example/feed.xml?sessionid=0123456789abcdef",
                        "https://private.example/feed.xml?phpsessid=0123456789abcdef",
                        "https://private.example/feed.xml?jsessionid=0123456789abcdef",
                        "https://private.example/feed.xml?aspsessionidabcdefgh=0123456789abcdef",
                        "https://private.example/feed.xml?cfid=12&cftoken=0123-abcd",
                        "https://private.example/feed.xml;jsessionid=0123456789abcdef0123456789abcdef");
        Assertions.assertEquals(urls.size(), urls.stream().map(Urls::normalize).distinct().count());

        Assertions.assertNotEquals(
                Urls.normalize("https://private.example/feed.aspx"),
                Urls.normalize("https://private.example/(S(0123456789abcdefghijklmn))/feed.aspx"));
    }

    @Test
    void testToAbsoluteUrl() {
        String expected = "http://a.com/blog/entry/1";

        // usual cases
        Assertions.assertEquals(
                expected, Urls.toAbsolute("http://a.com/blog/entry/1", "http://a.com/feed/", "http://a.com/feed/"));
        Assertions.assertEquals(
                expected, Urls.toAbsolute("http://a.com/blog/entry/1", "http://a.com/feed", "http://a.com/feed"));

        // relative links
        Assertions.assertEquals(
                expected, Urls.toAbsolute("../blog/entry/1", "http://a.com/feed/", "http://a.com/feed/"));
        Assertions.assertEquals(expected, Urls.toAbsolute("../blog/entry/1", "feed.xml", "http://a.com/feed/feed.xml"));

        // root-relative links
        Assertions.assertEquals(expected, Urls.toAbsolute("/blog/entry/1", "/feed", "http://a.com/feed"));

        // real cases
        Assertions.assertEquals(
                "https://github.com/erusev/parsedown/releases/tag/1.3.0",
                Urls.toAbsolute(
                        "/erusev/parsedown/releases/tag/1.3.0",
                        "/erusev/parsedown/releases",
                        "https://github.com/erusev/parsedown/tags.atom"));
        Assertions.assertEquals(
                "http://ergoemacs.org/emacs/elisp_all_about_lines.html",
                Urls.toAbsolute("elisp_all_about_lines.html", "blog.xml", "http://ergoemacs.org/emacs/blog.xml"));

        // invalid relative urls
        Assertions.assertEquals(
                "title:10001280",
                Urls.toAbsolute(
                        "title:10001280",
                        "https://www.berliner-zeitung.de",
                        "https://www.berliner-zeitung.de/feed.xml"));
    }

    @Test
    void testSanitize() {
        // valid http/https urls are kept as is
        Assertions.assertEquals("http://example.com/foo", Urls.sanitize("http://example.com/foo"));
        Assertions.assertEquals("https://example.com/foo", Urls.sanitize("https://example.com/foo"));

        // scheme matching is case-insensitive
        Assertions.assertEquals("HTTP://example.com/foo", Urls.sanitize("HTTP://example.com/foo"));
        Assertions.assertEquals("HTTPS://example.com/foo", Urls.sanitize("HTTPS://example.com/foo"));

        // surrounding whitespace is trimmed
        Assertions.assertEquals("https://example.com/foo", Urls.sanitize("https://example.com/foo "));
        Assertions.assertEquals("https://example.com/foo", Urls.sanitize("\n  https://example.com/foo\n"));

        // malicious or disallowed schemes are stripped
        Assertions.assertNull(Urls.sanitize("javascript:alert(1)"));
        Assertions.assertNull(Urls.sanitize("JavaScript:alert(1)"));
        Assertions.assertNull(Urls.sanitize("data:text/html,<script>alert(1)</script>"));
        Assertions.assertNull(Urls.sanitize("mailto:foo@example.com"));
        Assertions.assertNull(Urls.sanitize("ftp://example.com/foo"));

        // relative and protocol-relative urls are not considered valid
        Assertions.assertNull(Urls.sanitize("/blog/entry/1"));
        Assertions.assertNull(Urls.sanitize("//example.com/foo"));

        // null and blank input
        Assertions.assertNull(Urls.sanitize(null));
        Assertions.assertNull(Urls.sanitize(""));
        Assertions.assertNull(Urls.sanitize("   "));
    }

    @Test
    void testRemoveTrailingSlash() {
        final String url = "http://localhost/";
        final String result = Urls.removeTrailingSlash(url);
        Assertions.assertEquals("http://localhost", result);
    }

    @Test
    void testRemoveTrailingSlashLastSlashOnly() {
        final String url = "http://localhost//";
        final String result = Urls.removeTrailingSlash(url);
        Assertions.assertEquals("http://localhost/", result);
    }
}
