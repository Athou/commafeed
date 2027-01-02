package com.commafeed.integration.rest;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.Category;
import com.commafeed.frontend.model.Entries;
import com.commafeed.frontend.model.Entry;
import com.commafeed.frontend.model.UnreadCount;
import com.commafeed.frontend.model.request.AddCategoryRequest;
import com.commafeed.frontend.model.request.CategoryModificationRequest;
import com.commafeed.frontend.model.request.CollapseRequest;
import com.commafeed.frontend.model.request.IDRequest;
import com.commafeed.frontend.model.request.MarkRequest;
import com.commafeed.frontend.model.request.StarRequest;
import com.commafeed.frontend.model.request.TagRequest;
import com.commafeed.frontend.resource.CategoryREST;
import com.commafeed.integration.BaseIT;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;

import org.apache.hc.core5.http.HttpStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xml.sax.InputSource;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

@QuarkusTest
class CategoryIT extends BaseIT {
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

    @Test
    void modifyCategory() {
        String category1Id = createCategory("test-category-1");
        String category2Id = createCategory("test-category-2");
        String category3Id = createCategory("test-category-3");

        CategoryModificationRequest request = new CategoryModificationRequest();
        request.setId(Long.valueOf(category2Id));
        request.setName("modified-category-2");
        request.setParentId(category1Id);
        request.setPosition(2);
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/modify")
                .then()
                .statusCode(200);

        Category root = getRootCategory();
        Assertions.assertEquals(2, root.getChildren().size());
        Assertions.assertEquals("test-category-1", root.getChildren().getFirst().getName());
        Assertions.assertEquals(1, root.getChildren().getFirst().getChildren().size());
        Assertions.assertEquals(
                "modified-category-2", root.getChildren().getFirst().getChildren().getFirst().getName());

        request = new CategoryModificationRequest();
        request.setId(Long.valueOf(category3Id));
        request.setPosition(0);
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/modify")
                .then()
                .statusCode(200);

        root = getRootCategory();
        Assertions.assertEquals(2, root.getChildren().size());
        Assertions.assertEquals("test-category-3", root.getChildren().get(0).getName());
        Assertions.assertEquals("test-category-1", root.getChildren().get(1).getName());
    }

    @Test
    void addCategoryWithParent() {
        String parentId = createCategory("parent");

        AddCategoryRequest request = new AddCategoryRequest();
        request.setName("child");
        request.setParentId(parentId);
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/add")
                .then()
                .statusCode(HttpStatus.SC_OK);

        Category parent = getRootCategory().getChildren().getFirst();
        Assertions.assertEquals("parent", parent.getName());
        Assertions.assertEquals("child", parent.getChildren().getFirst().getName());
    }

    @Test
    void addCategoryWithUnknownParent() {
        AddCategoryRequest request = new AddCategoryRequest();
        request.setName("child");
        request.setParentId("999999");
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/add")
                .then()
                .statusCode(HttpStatus.SC_NOT_FOUND);
    }

    @Test
    void collapseCategory() {
        String categoryId = createCategory("test-category");

        Category root = getRootCategory();
        Assertions.assertEquals(1, root.getChildren().size());
        Assertions.assertTrue(root.getChildren().getFirst().isExpanded());

        CollapseRequest request = new CollapseRequest();
        request.setId(Long.valueOf(categoryId));
        request.setCollapse(true);
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/collapse")
                .then()
                .statusCode(200);

        root = getRootCategory();
        Assertions.assertEquals(1, root.getChildren().size());
        Assertions.assertFalse(root.getChildren().getFirst().isExpanded());
    }

    @Test
    void deleteCategory() {
        String categoryId = createCategory("test-category");
        Assertions.assertEquals(1, getRootCategory().getChildren().size());

        IDRequest request = new IDRequest();
        request.setId(Long.valueOf(categoryId));
        RestAssured.given()
                .body(request)
                .contentType(ContentType.JSON)
                .post("rest/category/delete")
                .then()
                .statusCode(200);
        Assertions.assertEquals(0, getRootCategory().getChildren().size());
    }

    @Test
    void unreadCount() {
        String categoryId = createCategory("test-category");
        Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl(), categoryId);
        Assertions.assertEquals(2, getCategoryEntries(categoryId).getEntries().size());

        UnreadCount[] counts =
                RestAssured.given()
                        .get("rest/category/unreadCount")
                        .then()
                        .statusCode(200)
                        .extract()
                        .as(UnreadCount[].class);

        Assertions.assertEquals(1, counts.length);
        Assertions.assertEquals(subscriptionId, counts[0].getFeedId());
        Assertions.assertEquals(2, counts[0].getUnreadCount());
    }

    @Nested
    class ParentOwnedByAnotherUser {
        private static final String VICTIM = "victim";
        private static final String ATTACKER = "attacker";
        private static final String PASSWORD = "MyPassword123!";

        private String victimCategoryId;

        @BeforeEach
        void attemptToAddChildToVictimCategory() {
            registerUser(VICTIM, PASSWORD);
            registerUser(ATTACKER, PASSWORD);

            authenticateAs(VICTIM, PASSWORD);
            victimCategoryId = createCategory("victim-category");

            authenticateAs(ATTACKER, PASSWORD);
            AddCategoryRequest request = new AddCategoryRequest();
            request.setName("attacker-category");
            request.setParentId(victimCategoryId);
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/category/add")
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
            Assertions.assertEquals(0, getRootCategory().getChildren().size());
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
    }

    @Nested
    class MarkEntriesAsRead {
        @Test
        void all() {
            subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertTrue(getCategoryEntries(CategoryREST.ALL).getEntries().stream().noneMatch(Entry::isRead));

            MarkRequest request = new MarkRequest();
            request.setId(CategoryREST.ALL);
            request.setRead(true);
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/category/mark")
                    .then()
                    .statusCode(200);
            Assertions.assertTrue(getCategoryEntries(CategoryREST.ALL).getEntries().stream().allMatch(Entry::isRead));
        }

        @Test
        void specificCategory() {
            String categoryId = createCategory("test-category");
            subscribeAndWaitForEntries(getFeedUrl(), categoryId);
            Assertions.assertTrue(getCategoryEntries(categoryId).getEntries().stream().noneMatch(Entry::isRead));

            MarkRequest request = new MarkRequest();
            request.setId(categoryId);
            request.setRead(true);
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/category/mark")
                    .then()
                    .statusCode(200);
            Assertions.assertTrue(getCategoryEntries(categoryId).getEntries().stream().allMatch(Entry::isRead));
        }

        @RepeatedTest(5)
        void concurrentRequests() throws Exception {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());

            MarkRequest markAllRequest = new MarkRequest();
            markAllRequest.setId(CategoryREST.ALL);
            markAllRequest.setRead(true);

            MarkRequest markEntryRequest = new MarkRequest();
            markEntryRequest.setId(getFeedEntries(subscriptionId).getEntries().getFirst().getId());
            markEntryRequest.setRead(true);

            int threads = 8;
            CyclicBarrier barrier = new CyclicBarrier(threads);
            List<Future<Integer>> statusCodes = new ArrayList<>();
            try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
                for (int i = 0; i < threads; i++) {
                    boolean markAll = i % 2 == 0;
                    statusCodes.add(
                            executor.submit(() -> {
                                barrier.await();
                                return RestAssured.given()
                                        .body(markAll ? markAllRequest : markEntryRequest)
                                        .contentType(ContentType.JSON)
                                        .post(markAll ? "rest/category/mark" : "rest/entry/mark")
                                        .statusCode();
                            }));
                }
            }

            for (Future<Integer> statusCode : statusCodes) {
                Assertions.assertEquals(HttpStatus.SC_OK, statusCode.get());
            }
            Assertions.assertTrue(getCategoryEntries(CategoryREST.ALL).getEntries().stream().allMatch(Entry::isRead));
        }

        @ParameterizedTest
        @ValueSource(strings = {"my-tag", "1"})
        void tagged(String tag) {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            List<Entry> entries = getFeedEntries(subscriptionId).getEntries();
            Entry taggedEntry = entries.getFirst();
            Entry untaggedEntry = entries.getLast();

            TagRequest tagRequest = new TagRequest();
            tagRequest.setEntryId(Long.valueOf(taggedEntry.getId()));
            tagRequest.setTags(List.of(tag));
            RestAssured.given().body(tagRequest).contentType(ContentType.JSON).post("rest/entry/tag");

            MarkRequest request = new MarkRequest();
            request.setId(CategoryREST.ALL);
            request.setTag(tag);
            request.setRead(true);
            RestAssured.given()
                    .body(request)
                    .contentType(ContentType.JSON)
                    .post("rest/category/mark")
                    .then()
                    .statusCode(200);

            Map<String, Boolean> readById =
                    getCategoryEntries(CategoryREST.ALL).getEntries().stream()
                            .collect(Collectors.toMap(Entry::getId, Entry::isRead));
            Assertions.assertTrue(readById.get(taggedEntry.getId()));
            Assertions.assertFalse(readById.get(untaggedEntry.getId()));
        }
    }

    @Nested
    class GetEntries {
        @Test
        void all() {
            subscribeAndWaitForEntries(getFeedUrl());
            Entries entries = getCategoryEntries(CategoryREST.ALL);
            Assertions.assertEquals(2, entries.getEntries().size());
        }

        @Test
        void pagination() {
            subscribeAndWaitForEntries(getFeedUrl());

            Entries firstPage = getCategoryEntries(CategoryREST.ALL, 0, 1);
            Assertions.assertEquals(1, firstPage.getEntries().size());
            Assertions.assertTrue(firstPage.isHasMore());

            Entries lastPage = getCategoryEntries(CategoryREST.ALL, 1, 10);
            Assertions.assertEquals(1, lastPage.getEntries().size());
            Assertions.assertFalse(lastPage.isHasMore());
        }

        @Test
        void allAsFeed() throws FeedException {
            subscribeAndWaitForEntries(getFeedUrl());
            String xml =
                    RestAssured.given()
                            .get("rest/category/entriesAsFeed?id=all")
                            .then()
                            .statusCode(HttpStatus.SC_OK)
                            .contentType(ContentType.XML)
                            .extract()
                            .asString();

            InputSource source = new InputSource(new StringReader(xml));
            SyndFeed feed = new SyndFeedInput().build(source);
            Assertions.assertEquals(2, feed.getEntries().size());
        }

        @Test
        void starred() {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertEquals(0, getCategoryEntries(CategoryREST.STARRED).getEntries().size());

            Entry entry = getFeedEntries(subscriptionId).getEntries().getFirst();

            StarRequest starRequest = new StarRequest();
            starRequest.setId(entry.getId());
            starRequest.setStarred(true);
            RestAssured.given().body(starRequest).contentType(ContentType.JSON).post("rest/entry/star");

            Entries starredEntries = getCategoryEntries(CategoryREST.STARRED);
            Assertions.assertEquals(1, starredEntries.getEntries().size());
            Assertions.assertEquals(entry.getId(), starredEntries.getEntries().getFirst().getId());
        }

        @Test
        void tagged() {
            Long subscriptionId = subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertEquals(0, getTaggedEntries("my-tag").getEntries().size());

            Entry entry = getFeedEntries(subscriptionId).getEntries().getFirst();

            TagRequest tagRequest = new TagRequest();
            tagRequest.setEntryId(Long.valueOf(entry.getId()));
            tagRequest.setTags(List.of("my-tag"));
            RestAssured.given().body(tagRequest).contentType(ContentType.JSON).post("rest/entry/tag");

            Entries taggedEntries = getTaggedEntries("my-tag");
            Assertions.assertEquals(1, taggedEntries.getEntries().size());
            Assertions.assertEquals(entry.getId(), taggedEntries.getEntries().getFirst().getId());
        }

        @Test
        void keywords() {
            subscribeAndWaitForEntries(getFeedUrl());
            Assertions.assertEquals(1, getCategoryEntries(CategoryREST.ALL, "Item 2 description").getEntries().size());
        }

        @Test
        void specificCategory() {
            String categoryId = createCategory("test-category");
            subscribeAndWaitForEntries(getFeedUrl(), categoryId);
            Entries entries = getCategoryEntries(categoryId);
            Assertions.assertEquals(2, entries.getEntries().size());
        }
    }
}
