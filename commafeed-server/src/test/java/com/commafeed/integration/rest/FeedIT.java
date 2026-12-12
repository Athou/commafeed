package com.commafeed.integration.rest;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.Entries;
import com.commafeed.frontend.model.Entry;
import com.commafeed.frontend.model.FeedInfo;
import com.commafeed.frontend.model.Subscription;
import com.commafeed.frontend.model.request.FeedInfoRequest;
import com.commafeed.frontend.model.request.FeedModificationRequest;
import com.commafeed.frontend.model.request.IDRequest;
import com.commafeed.frontend.model.request.MarkRequest;
import com.commafeed.frontend.model.request.SubscribeRequest;
import com.commafeed.frontend.resource.CategoryREST;
import com.commafeed.integration.BaseIT;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;

import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;

import org.apache.commons.io.IOUtils;
import org.apache.hc.core5.http.HttpStatus;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockserver.verify.VerificationTimes;
import org.xml.sax.InputSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;

@QuarkusTest
class FeedIT extends BaseIT {

    @BeforeEach
    void setup() {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
        RestAssured.authentication =
                RestAssured.preemptive().basic(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
    }

    @AfterEach
    void cleanup() {
        RestAssured.reset();
    }

    @Nested
    class CategoryOwnedByAnotherUser {
        private static final String VICTIM = "victim";
        private static final String ATTACKER = "attacker";
        private static final String PASSWORD = "MyPassword123!";

        private String victimCategoryId;

        @BeforeEach
        void attemptToSubscribeInVictimCategory() {
            registerUser(VICTIM, PASSWORD);
            registerUser(ATTACKER, PASSWORD);

            authenticateAs(VICTIM, PASSWORD);
            victimCategoryId = createCategory("victim-category");

            authenticateAs(ATTACKER, PASSWORD);
            SubscribeRequest request = new SubscribeRequest();
            request.setUrl(getFeedUrl());
            request.setTitle("my title for this feed");
            request.setCategoryId(victimCategoryId);
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/subscribe")
                    .then()
                    .statusCode(HttpStatus.SC_NOT_FOUND);
        }

        @Test
        void victimCanDeleteCategory() {
            authenticateAs(VICTIM, PASSWORD);

            IDRequest request = new IDRequest();
            request.setId(Long.valueOf(victimCategoryId));
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/category/delete")
                    .then()
                    .statusCode(HttpStatus.SC_OK);
        }

        @Test
        void victimCanDeleteAccount() {
            authenticateAs(VICTIM, PASSWORD);
            RestAssured.given()
                    .contentType(ContentType.JSON)
                    .post("rest/user/profile/deleteAccount")
                    .then()
                    .statusCode(HttpStatus.SC_OK);
        }

        @Test
        void subscriptionIsNotCreated() {
            Assertions.assertEquals(0, getCategoryEntries(CategoryREST.ALL).getEntries().size());
        }
    }

    @Nested
    class Fetch {
        @Test
        void fetchFeed() {
            FeedInfoRequest req = new FeedInfoRequest();
            req.setUrl(getFeedUrl());

            FeedInfo feedInfo =
                    RestAssured.given()
                            .body(req)
                            .contentType(ContentType.JSON)
                            .post("rest/feed/fetch")
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .extract()
                            .as(FeedInfo.class);
            Assertions.assertEquals("CommaFeed test feed", feedInfo.getTitle());
            Assertions.assertEquals(getFeedUrl(), feedInfo.getUrl());
        }
    }

    @Nested
    class Subscribe {
        @Test
        void subscribeAndReadEntries() {
            long subscriptionId = subscribe(getFeedUrl());
            Awaitility.await()
                    .atMost(Duration.ofSeconds(15))
                    .until(() -> getFeedEntries(subscriptionId), e -> e.getEntries().size() == 2);
        }

        @Test
        void subscribeFromUrl() {
            RestAssured.given()
                    .queryParam("url", getFeedUrl())
                    .redirects()
                    .follow(false)
                    .get("rest/feed/subscribe")
                    .then()
                    .statusCode(HttpStatus.SC_TEMPORARY_REDIRECT);
        }

        @Test
        void unsubscribeFromUnknownFeed() {
            Assertions.assertEquals(HttpStatus.SC_NOT_FOUND, unsubsribe(1L));
        }

        @Test
        void unsubscribeFromKnownFeed() {
            long subscriptionId = subscribe(getFeedUrl());
            Assertions.assertEquals(HttpStatus.SC_OK, unsubsribe(subscriptionId));
        }

        private int unsubsribe(long subscriptionId) {
            IDRequest request = new IDRequest();
            request.setId(subscriptionId);

            return RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/unsubscribe")
                    .then()
                    .extract()
                    .statusCode();
        }
    }

    @Nested
    class Mark {
        @Test
        void markWithoutDates() {
            long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            markFeedEntries(subscriptionId, null, null);
            Assertions.assertTrue(getFeedEntries(subscriptionId).getEntries().stream().allMatch(Entry::isRead));
        }

        @Test
        void markOlderThan() {
            long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            markFeedEntries(subscriptionId, LocalDate.of(2023, 12, 28).atStartOfDay().toInstant(ZoneOffset.UTC), null);
            Assertions.assertEquals(
                    1, getFeedEntries(subscriptionId).getEntries().stream().filter(Entry::isRead).count());
        }

        @Test
        void markInsertedBeforeBeforeSubscription() {
            // mariadb/mysql timestamp precision is 1 second
            Instant threshold = Instant.now().minus(Duration.ofSeconds(1));

            long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            markFeedEntries(subscriptionId, null, threshold);
            Assertions.assertTrue(getFeedEntries(subscriptionId).getEntries().stream().noneMatch(Entry::isRead));
        }

        @Test
        void markInsertedBeforeAfterSubscription() {
            long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());

            // mariadb/mysql timestamp precision is 1 second
            Instant threshold = Instant.now().plus(Duration.ofSeconds(1));

            markFeedEntries(subscriptionId, null, threshold);
            Assertions.assertTrue(getFeedEntries(subscriptionId).getEntries().stream().allMatch(Entry::isRead));
        }

        private void markFeedEntries(long subscriptionId, Instant olderThan, Instant insertedBefore) {
            MarkRequest request = new MarkRequest();
            request.setId(String.valueOf(subscriptionId));
            request.setOlderThan(olderThan == null ? null : olderThan.toEpochMilli());
            request.setInsertedBefore(insertedBefore == null ? null : insertedBefore.toEpochMilli());

            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/mark")
                    .then()
                    .statusCode(HttpStatus.SC_OK);
        }
    }

    @Nested
    class Refresh {

        @Test
        void refreshAll() {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertEquals(2, getCategoryEntries(CategoryREST.ALL).getEntries().size());

            // mariadb/mysql timestamp precision is 1 second
            Instant threshold = Instant.now().minus(Duration.ofSeconds(1));
            Assertions.assertEquals(HttpStatus.SC_OK, forceRefreshAllFeeds());

            Awaitility.await()
                    .atMost(Duration.ofSeconds(15))
                    .until(() -> getSubscription(subscriptionId), f -> f.getLastRefresh().isAfter(threshold));
            Assertions.assertEquals(2, getCategoryEntries(CategoryREST.ALL).getEntries().size());

            Assertions.assertEquals(HttpStatus.SC_TOO_MANY_REQUESTS, forceRefreshAllFeeds());
        }
    }

    @Nested
    class RSS {
        @Test
        void allAsFeed() throws FeedException {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            String xml =
                    RestAssured.given()
                            .get("rest/feed/entriesAsFeed?id={id}", subscriptionId)
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .contentType(ContentType.XML)
                            .extract()
                            .asString();

            InputSource source = new InputSource(new StringReader(xml));
            SyndFeed feed = new SyndFeedInput().build(source);
            Assertions.assertEquals(2, feed.getEntries().size());
        }
    }

    @Nested
    class Modify {
        @Test
        void modify() {
            Long subscriptionId = subscribe(getFeedUrl());

            Subscription subscription = getSubscription(subscriptionId);

            FeedModificationRequest req = new FeedModificationRequest();
            req.setId(subscriptionId);
            req.setName("new name");
            req.setCategoryId(subscription.getCategoryId());
            req.setPosition(1);
            req.setFilter("url.endsWith('commafeed')");
            RestAssured.given()
                    .body(req)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/modify")
                    .then()
                    .statusCode(HttpStatus.SC_OK);

            subscription = getSubscription(subscriptionId);
            Assertions.assertEquals("new name", subscription.getName());
            Assertions.assertEquals("url.endsWith('commafeed')", subscription.getFilter());
        }
    }

    @Nested
    class Favicon {
        private static final long EXPIRATION_SECONDS = Duration.ofDays(30).toSeconds();
        private static final long RETRY_INTERVAL_SECONDS = Duration.ofDays(1).toSeconds();

        @Test
        void faviconIsFetchedOnceAndStored() throws IOException {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());

            // first call fetches the favicon and stores it, second call reads it from the database
            for (int i = 0; i < 2; i++) {
                io.restassured.response.Response response = fetchFavicon(subscriptionId);
                Assertions.assertArrayEquals(getFavicon(), response.asByteArray());
                Assertions.assertEquals("image/png", response.contentType());
                Assertions.assertEquals(
                        "nosniff", response.header(com.google.common.net.HttpHeaders.X_CONTENT_TYPE_OPTIONS));
                Assertions.assertTrue(
                        response.header(com.google.common.net.HttpHeaders.CONTENT_SECURITY_POLICY).contains("sandbox"));
                assertMaxAge(response, EXPIRATION_SECONDS);
            }

            getMockServerClient().verify(FAVICON_REQUEST, VerificationTimes.once());
        }

        @Test
        void storedFaviconIsServedWhenRemoteIsNoLongerAvailable() throws IOException {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertArrayEquals(getFavicon(), fetchFavicon(subscriptionId).asByteArray());

            getMockServerClient().clear(FAVICON_REQUEST);

            Assertions.assertArrayEquals(getFavicon(), fetchFavicon(subscriptionId).asByteArray());
        }

        @Test
        void defaultFaviconIsReturnedAndNotRetriedWhenFaviconIsMissing() throws IOException {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            getMockServerClient().clear(FAVICON_REQUEST);

            byte[] defaultFavicon =
                    IOUtils.toByteArray(Objects.requireNonNull(getClass().getResource("/images/default_favicon.gif")));

            io.restassured.response.Response response = fetchFavicon(subscriptionId);
            Assertions.assertArrayEquals(defaultFavicon, response.asByteArray());
            assertMaxAge(response, RETRY_INTERVAL_SECONDS);

            // the favicon is now available but we don't try again until the retry interval has elapsed
            getMockServerClient()
                    .when(FAVICON_REQUEST)
                    .respond(
                            org.mockserver.model.HttpResponse.response()
                                    .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")
                                    .withBody(getFavicon()));

            response = fetchFavicon(subscriptionId);
            Assertions.assertArrayEquals(defaultFavicon, response.asByteArray());
            assertMaxAge(response, RETRY_INTERVAL_SECONDS);
            // only the initial attempt reached the server
            getMockServerClient().verify(FAVICON_REQUEST, VerificationTimes.once());
        }

        private io.restassured.response.Response fetchFavicon(Long subscriptionId) {
            return RestAssured.given()
                    .get("rest/feed/favicon/{id}", subscriptionId)
                    .then()
                    .statusCode(HttpStatus.SC_OK)
                    .extract()
                    .response();
        }

        private void assertMaxAge(io.restassured.response.Response response, long expectedMaxSeconds) {
            String cacheControl = response.header(HttpHeaders.CACHE_CONTROL);
            Assertions.assertTrue(cacheControl.matches("max-age=\\d+"), cacheControl);
            long maxAge = Long.parseLong(cacheControl.substring("max-age=".length()));
            Assertions.assertTrue(maxAge > expectedMaxSeconds - 300 && maxAge <= expectedMaxSeconds, cacheControl);
        }
    }

    @Nested
    class Opml {
        @Test
        void importExportOpml() {
            importOpml();
            String opml =
                    RestAssured.given()
                            .get("rest/feed/export")
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .extract()
                            .asString();
            Assertions.assertTrue(opml.contains("<title>admin subscriptions in CommaFeed</title>"));
        }

        @Test
        void exportAndRestoreCommaFeedSettings() {
            Long subscriptionId = subscribe(getFeedUrl());
            modifySettings(subscriptionId, "url.endsWith('commafeed')", 7, true);

            String opml =
                    RestAssured.given()
                            .get("rest/feed/export")
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .extract()
                            .asString();
            Assertions.assertTrue(opml.contains("xmlns:commafeed=\"https://www.commafeed.com/opml\""));
            Assertions.assertTrue(opml.contains("commafeed:filter=\"url.endsWith('commafeed')\""));
            Assertions.assertTrue(opml.contains("commafeed:autoMarkAsReadAfterDays=\"7\""));
            Assertions.assertTrue(opml.contains("commafeed:pushNotificationsEnabled=\"true\""));

            // clear settings, then restore them by importing the export
            modifySettings(subscriptionId, null, null, false);
            RestAssured.given()
                    .multiPart(
                            "file", "export.opml", opml.getBytes(StandardCharsets.UTF_8), MediaType.MULTIPART_FORM_DATA)
                    .post("rest/feed/import")
                    .then()
                    .statusCode(HttpStatus.SC_OK);

            Subscription subscription = getSubscription(subscriptionId);
            Assertions.assertEquals("url.endsWith('commafeed')", subscription.getFilter());
            Assertions.assertEquals(7, subscription.getAutoMarkAsReadAfterDays());
            Assertions.assertTrue(subscription.isPushNotificationsEnabled());
        }

        private void modifySettings(
                Long subscriptionId, String filter, Integer autoMarkAsReadAfterDays, boolean pushNotificationsEnabled) {
            Subscription subscription = getSubscription(subscriptionId);
            FeedModificationRequest req = new FeedModificationRequest();
            req.setId(subscriptionId);
            req.setCategoryId(subscription.getCategoryId());
            req.setFilter(filter);
            req.setAutoMarkAsReadAfterDays(autoMarkAsReadAfterDays);
            req.setPushNotificationsEnabled(pushNotificationsEnabled);
            RestAssured.given()
                    .body(req)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/modify")
                    .then()
                    .statusCode(HttpStatus.SC_OK);
        }

        void importOpml() {
            InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream("/opml/opml_v2.0.xml"));

            RestAssured.given()
                    .multiPart("file", "opml_v2.0.xml", stream, MediaType.MULTIPART_FORM_DATA)
                    .post("rest/feed/import")
                    .then()
                    .statusCode(HttpStatus.SC_OK);
        }
    }

    @Nested
    class Filter {
        @Test
        void filterEntriesOnNewFeedItems() throws IOException {
            // subscribe and wait for initial 2 entries
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            Entries initialEntries = getFeedEntries(subscriptionId);
            Assertions.assertEquals(2, initialEntries.getEntries().size());

            // set up a filter that excludes entries with "item 4" in the title
            Subscription subscription = getSubscription(subscriptionId);
            FeedModificationRequest req = new FeedModificationRequest();
            req.setId(subscriptionId);
            req.setName(subscription.getName());
            req.setCategoryId(subscription.getCategoryId());
            req.setPosition(subscription.getPosition());
            req.setFilter("!titleLower.contains('item 4')");
            RestAssured.given()
                    .body(req)
                    .contentType(ContentType.JSON)
                    .post("rest/feed/modify")
                    .then()
                    .statusCode(HttpStatus.SC_OK);

            // verify filter is set
            subscription = getSubscription(subscriptionId);
            Assertions.assertEquals("!titleLower.contains('item 4')", subscription.getFilter());

            // feed now returns 2 more entries (Item 3 and Item 4)
            feedNowReturnsMoreEntries();
            forceRefreshAllFeeds();

            // wait for new entries to be fetched
            Awaitility.await()
                    .atMost(Duration.ofSeconds(15))
                    .until(() -> getCategoryEntries("all"), e -> e.getEntries().size() == 4);

            // verify that Item 4 was marked as read because it matches the filter
            Entries unreadEntries =
                    RestAssured.given()
                            .get("rest/feed/entries?id={id}&readType=unread", subscriptionId)
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .extract()
                            .as(Entries.class);
            Assertions.assertEquals(3, unreadEntries.getEntries().size());
            Assertions.assertTrue(
                    unreadEntries.getEntries().stream().noneMatch(e -> e.getTitle().toLowerCase().contains("item 4")),
                    "Item 4 should be filtered out (marked as read)");
        }
    }
}
