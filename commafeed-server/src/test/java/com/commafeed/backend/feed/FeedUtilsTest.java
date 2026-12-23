package com.commafeed.backend.feed;

import com.commafeed.frontend.model.Entry;
import com.rometools.rome.feed.synd.SyndEntry;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;

class FeedUtilsTest {

    @Test
    void asRss() {
        Entry entry = new Entry();
        entry.setId("1");
        entry.setGuid("guid-1");
        entry.setTitle("Test Entry");
        entry.setContent("This is a test entry content.");
        entry.setCategories("test,example");
        entry.setRtl(false);
        entry.setAuthor("Author Name");
        entry.setEnclosureUrl("http://example.com/enclosure.mp3");
        entry.setEnclosureType("audio/mpeg");
        entry.setDate(Instant.ofEpochSecond(1));
        entry.setUrl("http://example.com/test-entry");

        SyndEntry syndEntry = FeedUtils.asRss(entry);
        Assertions.assertEquals("guid-1", syndEntry.getUri());
        Assertions.assertEquals("Test Entry", syndEntry.getTitle());
        Assertions.assertEquals("Author Name", syndEntry.getAuthor());
        Assertions.assertEquals(1, syndEntry.getContents().size());
        Assertions.assertEquals("This is a test entry content.", syndEntry.getContents().getFirst().getValue());
        Assertions.assertEquals(1, syndEntry.getEnclosures().size());
        Assertions.assertEquals("http://example.com/enclosure.mp3", syndEntry.getEnclosures().getFirst().getUrl());
        Assertions.assertEquals("audio/mpeg", syndEntry.getEnclosures().getFirst().getType());
        Assertions.assertEquals("http://example.com/test-entry", syndEntry.getLink());
        Assertions.assertEquals(Date.from(Instant.ofEpochSecond(1)), syndEntry.getPublishedDate());
    }

    @Test
    void isRTL() {
        String hebrew = "\u05d0\u05d9\u05df \u05de\u05de\u05e9 \u05de\u05d4 \u05dc\u05e8\u05d0\u05d5\u05ea";

        Assertions.assertFalse(FeedUtils.isRTL("title", "<p>Pure ascii <b>content</b> &amp; entities</p>"));
        Assertions.assertFalse(FeedUtils.isRTL("title", null));
        Assertions.assertFalse(FeedUtils.isRTL(null, null));
        Assertions.assertTrue(FeedUtils.isRTL("title", "<p>" + hebrew + "</p>"));
        Assertions.assertTrue(FeedUtils.isRTL(hebrew, ""));
    }

    @Test
    void isRTLDecodesEntities() {
        Assertions.assertTrue(FeedUtils.isRTL("title", "<p>&#1488;&#1497;&#1503; &#x5de;&#x5de;&#x5e9;</p>"));
    }

    @Test
    void isRTLIgnoresRightToLeftCharactersInMarkup() {
        Assertions.assertFalse(
                FeedUtils.isRTL(
                        "title", "<p><a href=\"https://example.com/\u05d0\u05d9\u05df\">English text only</a></p>"));
    }
}
