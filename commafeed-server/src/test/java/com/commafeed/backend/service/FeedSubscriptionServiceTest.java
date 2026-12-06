package com.commafeed.backend.service;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.dao.FeedEntryStatusDAO;
import com.commafeed.backend.dao.FeedSubscriptionDAO;
import com.commafeed.backend.feed.FeedRefreshEngine;
import com.commafeed.backend.model.Feed;
import com.commafeed.backend.model.FeedSubscription;
import com.commafeed.backend.model.User;
import com.commafeed.backend.service.FeedSubscriptionService.FeedSubscriptionException;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

class FeedSubscriptionServiceTest {

    private final FeedSubscriptionDAO feedSubscriptionDAO = Mockito.mock(FeedSubscriptionDAO.class);
    private final FeedService feedService = Mockito.mock(FeedService.class);
    private final CommaFeedConfiguration config =
            Mockito.mock(CommaFeedConfiguration.class, Mockito.RETURNS_DEEP_STUBS);
    private final FeedSubscriptionService service =
            new FeedSubscriptionService(
                    Mockito.mock(FeedEntryStatusDAO.class),
                    feedSubscriptionDAO,
                    feedService,
                    Mockito.mock(FeedRefreshEngine.class),
                    config);
    private final User user = new User();

    @BeforeEach
    void init() {
        Mockito.when(config.database().cleanup().maxFeedsPerUser()).thenReturn(0);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"javascript:void(0)", "data:text/html,<script>alert(1)</script>", "file:///etc/passwd", "  "})
    void subscribeRejectsNonHttpUrls(String url) {
        Assertions.assertThrows(FeedSubscriptionException.class, () -> service.subscribe(user, url, "title", null, 0));
        Mockito.verifyNoInteractions(feedService);
        Mockito.verify(feedSubscriptionDAO, Mockito.never()).merge(Mockito.any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://www.commafeed.com/feed", "http://www.commafeed.com/feed"})
    void subscribeAcceptsHttpUrls(String url) {
        Feed feed = new Feed();
        feed.setUrl(url);
        Mockito.when(feedService.findOrCreate(url)).thenReturn(feed);
        Mockito.when(feedSubscriptionDAO.merge(Mockito.any()))
                .thenAnswer(inv -> {
                    FeedSubscription sub = inv.getArgument(0);
                    sub.setId(1L);
                    return sub;
                });

        Assertions.assertEquals(1L, service.subscribe(user, url, "title", null, 0));
        Mockito.verify(feedService).findOrCreate(url);
    }
}
