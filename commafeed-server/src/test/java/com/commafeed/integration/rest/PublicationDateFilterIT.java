package com.commafeed.integration.rest;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.Entries;
import com.commafeed.frontend.model.Entry;
import com.commafeed.frontend.model.request.MarkRequest;
import com.commafeed.integration.BaseIT;
import com.rometools.rome.io.SyndFeedInput;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringReader;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@QuarkusTest
class PublicationDateFilterIT extends BaseIT {
    private static final long FIRST = Instant.parse("2023-12-27T21:24:00Z").toEpochMilli();
    private static final long LAST = Instant.parse("2023-12-29T14:02:00Z").toEpochMilli();
    private long subscriptionId;

    @BeforeEach
    void setup() {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
        authenticateAs(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
        subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
    }

    @AfterEach
    void cleanup() {
        RestAssured.reset();
    }

    @ParameterizedTest
    @ValueSource(strings = {"feed", "all", "starred", "category", "tag"})
    void filtersBeforePagination(String source) {
        String id = prepareSource(source);
        String endpoint = "feed".equals(source) ? "rest/feed/entries" : "rest/category/entries";
        RequestSpecification request = RestAssured.given().queryParam("id", id).queryParam("readType", "all");
        if ("tag".equals(source)) {
            request.queryParam("tag", "test");
        }
        Entries page =
                request.queryParam("publishedFrom", FIRST)
                        .queryParam("publishedBefore", LAST)
                        .queryParam("limit", 1)
                        .get(endpoint)
                        .then()
                        .statusCode(200)
                        .extract()
                        .as(Entries.class);
        Assertions.assertEquals(List.of("Item 1"), titles(page));
        Assertions.assertFalse(page.isHasMore());
    }

    @Test
    void supportsOpenBoundsKeywordsAndBothOrders() {
        Assertions.assertEquals(List.of("Item 2"), titles(entries(Map.of("publishedFrom", LAST))));
        Assertions.assertEquals(List.of("Item 1"), titles(entries(Map.of("publishedBefore", LAST))));
        Assertions.assertEquals(
                List.of("Item 1", "Item 2"), titles(entries(Map.of("publishedFrom", FIRST, "order", "asc"))));
        Assertions.assertEquals(
                List.of("Item 2", "Item 1"), titles(entries(Map.of("publishedFrom", FIRST, "order", "desc"))));
        Assertions.assertEquals(
                List.of("Item 1"), titles(entries(Map.of("publishedFrom", FIRST, "keywords", "Item 1"))));
        Assertions.assertTrue(entries(Map.of("publishedFrom", LAST + 1)).getEntries().isEmpty());
    }

    @Test
    void pagesWithinTheRange() {
        Entries first = entries(Map.of("publishedFrom", FIRST, "order", "asc", "limit", 1));
        Assertions.assertEquals(List.of("Item 1"), titles(first));
        Assertions.assertTrue(first.isHasMore());
        Entries second = entries(Map.of("publishedFrom", FIRST, "order", "asc", "limit", 1, "offset", 1));
        Assertions.assertEquals(List.of("Item 2"), titles(second));
        Assertions.assertFalse(second.isHasMore());
    }

    @ParameterizedTest
    @ValueSource(strings = {"feed", "all", "starred"})
    void markingOnlyAffectsMatchingPublicationDates(String source) {
        String id = prepareSource(source);
        MarkRequest req = new MarkRequest();
        req.setId(id);
        req.setRead(true);
        req.setPublishedFrom(FIRST);
        req.setPublishedBefore(LAST);
        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(req)
                .post("feed".equals(source) ? "rest/feed/mark" : "rest/category/mark")
                .then()
                .statusCode(200);
        List<Entry> list = entries(Map.of()).getEntries();
        Assertions.assertFalse(list.getFirst().isRead());
        Assertions.assertTrue(list.getLast().isRead());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "rest/feed/entries",
                "rest/category/entries",
                "rest/feed/entriesAsFeed",
                "rest/category/entriesAsFeed"
            })
    void rejectsInvalidRanges(String endpoint) {
        assertInvalidRange(endpoint, FIRST);
        assertInvalidRange(endpoint, LAST);
    }

    private void assertInvalidRange(String endpoint, long before) {
        RestAssured.given()
                .queryParam("id", endpoint.contains("/feed/") ? String.valueOf(subscriptionId) : "all")
                .queryParam("publishedFrom", LAST)
                .queryParam("publishedBefore", before)
                .get(endpoint)
                .then()
                .statusCode(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"rest/feed/entriesAsFeed", "rest/category/entriesAsFeed"})
    void filtersRssExports(String endpoint) throws Exception {
        String body =
                RestAssured.given()
                        .queryParam("id", endpoint.contains("/feed/") ? String.valueOf(subscriptionId) : "all")
                        .queryParam("readType", "all")
                        .queryParam("publishedFrom", FIRST)
                        .queryParam("publishedBefore", LAST)
                        .get(endpoint)
                        .then()
                        .statusCode(200)
                        .extract()
                        .asString();
        var feed = new SyndFeedInput().build(new StringReader(body));
        Assertions.assertEquals(List.of("Item 1"), feed.getEntries().stream().map(e -> e.getTitle()).toList());
    }

    @Test
    void rejectsInvalidMarkWithoutChangingEntries() {
        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(Map.of("id", "all", "read", true, "publishedFrom", LAST, "publishedBefore", FIRST))
                .post("rest/category/mark")
                .then()
                .statusCode(400);
        Assertions.assertTrue(entries(Map.of()).getEntries().stream().noneMatch(Entry::isRead));
    }

    private String prepareSource(String source) {
        return switch (source) {
            case "feed" -> String.valueOf(subscriptionId);
            case "category" -> {
                String category = createCategory("Dates");
                RestAssured.given()
                        .contentType(ContentType.JSON)
                        .body(Map.of("id", subscriptionId, "categoryId", category))
                        .post("rest/feed/modify")
                        .then()
                        .statusCode(200);
                yield category;
            }
            case "starred", "tag" -> {
                for (Entry entry : entries(Map.of()).getEntries()) {
                    RestAssured.given()
                            .contentType(ContentType.JSON)
                            .body(
                                    "starred".equals(source)
                                            ? Map.of("id", entry.getId(), "starred", true)
                                            : Map.of("entryId", entry.getId(), "tags", List.of("test")))
                            .post("starred".equals(source) ? "rest/entry/star" : "rest/entry/tag")
                            .then()
                            .statusCode(200);
                }
                yield "starred".equals(source) ? "starred" : "all";
            }
            default -> "all";
        };
    }

    private Entries entries(Map<String, Object> params) {
        return RestAssured.given()
                .queryParam("id", subscriptionId)
                .queryParam("readType", "all")
                .queryParams(params)
                .get("rest/feed/entries")
                .then()
                .statusCode(200)
                .extract()
                .as(Entries.class);
    }

    private List<String> titles(Entries entries) {
        return entries.getEntries().stream().map(Entry::getTitle).toList();
    }
}
