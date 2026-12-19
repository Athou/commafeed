package com.commafeed.backend.urlprovider;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

class TensorustFeedURLProviderTest {

    private static final String PREFIX = "https://tools.tensorust.com/research-feeds/";
    private final TensorustFeedURLProvider provider = new TensorustFeedURLProvider();

    @Test
    void convertsPublicProfileSample() {
        Assertions.assertEquals(
                List.of(PREFIX + "instagram-posts?target=nasa&channel=commafeed"),
                provider.get(PREFIX + "instagram-posts?format=json&channel=workflow&target=nasa", null));
    }

    @Test
    void keepsEncodedSearchFieldsSeparate() {
        Assertions.assertEquals(
                List.of(PREFIX + "linkedin-jobs?keywords=C%2B%2B+%26+Java&location=New+York&channel=commafeed"),
                provider.get(PREFIX + "linkedin-jobs?location=New%20York&format=json&keywords=C%2B%2B+%26+Java", null));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://tools.tensorust.com.example.org/research-feeds/instagram-posts?format=json&target=nasa",
                "https://tools.tensorust.com/instagram-posts#target=nasa",
                PREFIX + "instagram-posts?target=nasa",
                PREFIX + "instagram-posts?format=json&target=nasa#token",
                PREFIX + "instagram-posts?format=json&target=nasa&target=other",
                PREFIX + "instagram-posts?format=json&target=%zz",
                PREFIX + "instagram-posts?format=json&target=https%3A%2F%2Fexample.org",
                PREFIX + "instagram-posts?format=json&target=nasa&key=secret",
                PREFIX + "linkedin-jobs?format=json&keywords=java",
                PREFIX + "linkedin-jobs?format=json&keywords=java&location=%0a"
            })
    void leavesOtherLinksAlone(String url) {
        Assertions.assertTrue(provider.get(url, null).isEmpty());
    }
}
