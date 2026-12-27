package com.commafeed.backend.feed.parser;

import com.commafeed.backend.feed.parser.FeedParser.FeedParsingException;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;

class FeedParserTest {

    private static final String FEED_URL = "https://example.com/blog/feed.xml";

    private final FeedParser parser = new FeedParser(new EncodingDetector(), new XMLCleaner());

    @Nested
    class WebsiteLink {

        @ParameterizedTest
        @ValueSource(
                strings = {
                    """
                    <link rel="self" type="application/atom+xml" href="https://example.com/blog/feed.xml"/>
                    <link rel="alternate" type="text/html" href="https://example.com/blog/"/>
                    """,
                    """
                    <link rel="alternate" type="text/html" href="https://example.com/blog/"/>
                    <link rel="self" type="application/atom+xml" href="https://example.com/blog/feed.xml"/>
                    """,
                    """
                    <link href="/blog/feed.xml" rel="self"/>
                    <link href="https://example.com/blog/"/>
                    """,
                    """
                    <link href="https://example.com/blog/feed.xml" rel="self"/>
                    <link href="/blog/"/>
                    """,
                    """
                    <link href="/blog/feed.xml" rel="self"/>
                    <link href="/blog/"/>
                    """,
                    """
                    <link href="https://example.com/blog/"/>
                    """
                })
        void atomFeedUsesAlternateLink(String links) throws FeedParsingException {
            Assertions.assertEquals("https://example.com/blog/", parse(atom(links)).link());
        }

        @Test
        void atomFeedWithoutAlternateLinkUsesSelfLink() throws FeedParsingException {
            String links = "<link rel=\"self\" href=\"https://example.com/blog/feed.xml\"/>";
            Assertions.assertEquals("https://example.com/blog/feed.xml", parse(atom(links)).link());
        }

        @Test
        void rssFeedUsesChannelLink() throws FeedParsingException {
            String xml =
                    """
                    <rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom">
                      <channel>
                        <title>title</title>
                        <atom:link href="https://example.com/blog/feed.xml" rel="self" type="application/rss+xml"/>
                        <link>https://example.com/blog/</link>
                        <description>description</description>
                      </channel>
                    </rss>
                    """;
            Assertions.assertEquals("https://example.com/blog/", parse(xml).link());
        }

        private String atom(String links) {
            return """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <id>https://example.com/blog/</id>
              <title>title</title>
              <updated>2026-12-01T00:00:00Z</updated>
              %s
            </feed>
            """
                    .formatted(links);
        }

        private FeedParserResult parse(String xml) throws FeedParsingException {
            return parser.parse(FEED_URL, xml.getBytes(StandardCharsets.UTF_8));
        }
    }
}
