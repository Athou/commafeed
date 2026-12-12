package com.commafeed.backend.service;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.dao.FeedFaviconDAO;
import com.commafeed.backend.dao.UnitOfWork;
import com.commafeed.backend.favicon.Favicon;
import com.commafeed.backend.favicon.FaviconFetcher;
import com.commafeed.backend.model.Feed;
import com.commafeed.backend.model.FeedFavicon;
import com.commafeed.backend.service.FeedFaviconService.FaviconResult;

import jakarta.ws.rs.core.MediaType;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

@ExtendWith(MockitoExtension.class)
class FeedFaviconServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Duration EXPIRATION = Duration.ofDays(30);
    private static final Duration RETRY_INTERVAL = Duration.ofDays(1);

    @Mock private FaviconFetcher fetcher1;

    @Mock private FaviconFetcher fetcher2;

    @Mock private FeedFaviconDAO feedFaviconDAO;

    @Mock private UnitOfWork unitOfWork;

    @Mock private CommaFeedConfiguration config;

    @Mock private CommaFeedConfiguration.Favicon faviconConfig;

    private FeedFaviconService service;
    private Feed feed;

    @BeforeEach
    void init() throws IOException {
        Mockito.lenient().when(config.favicon()).thenReturn(faviconConfig);
        Mockito.lenient().when(faviconConfig.expiration()).thenReturn(EXPIRATION);
        Mockito.lenient().when(faviconConfig.retryInterval()).thenReturn(RETRY_INTERVAL);

        Mockito.lenient()
                .when(unitOfWork.call(Mockito.any()))
                .thenAnswer(invocation -> ((Callable<?>) invocation.getArgument(0)).call());
        Mockito.lenient()
                .doAnswer(invocation -> {
                    ((Runnable) invocation.getArgument(0)).run();
                    return null;
                })
                .when(unitOfWork)
                .run(Mockito.any());

        service = newService(List.of(fetcher1, fetcher2));
        feed = new Feed();
        feed.setId(1L);
        feed.setUrl("https://example.com/feed");
    }

    private FeedFaviconService newService(List<FaviconFetcher> fetchers) throws IOException {
        return new FeedFaviconService(fetchers, feedFaviconDAO, unitOfWork, config, InstantSource.fixed(NOW));
    }

    @Test
    void testReturnsFirstValidFavicon() {
        byte[] iconBytes = new byte[1000];
        Favicon validFavicon = new Favicon(iconBytes, "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(validFavicon);

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertEquals(validFavicon, result.favicon());
        Assertions.assertEquals(NOW.plus(EXPIRATION), result.expiresAt());
        Mockito.verify(fetcher1).fetch(feed);
        Mockito.verifyNoInteractions(fetcher2);
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsNull() {
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(null);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsTooSmallIcon() {
        Favicon tinyFavicon = new Favicon(new byte[50], "image/png");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(tinyFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsTooLargeIcon() {
        Favicon hugeFavicon = new Favicon(new byte[100001], "image/png");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(hugeFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsBlacklistedContentType() {
        Favicon xmlFavicon = new Favicon(new byte[1000], "application/xml");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(xmlFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsHtmlContentType() {
        Favicon htmlFavicon = new Favicon(new byte[1000], "text/html");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(htmlFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsTextXmlContentType() {
        Favicon xmlFavicon = new Favicon(new byte[1000], "text/xml");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(xmlFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testFallsBackToNextFetcherWhenFirstReturnsXhtmlContentType() {
        Favicon xhtmlFavicon = new Favicon(new byte[1000], "application/xhtml+xml");
        Favicon validFavicon = new Favicon(new byte[1000], "image/png");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(xhtmlFavicon);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(validFavicon);

        Assertions.assertEquals(validFavicon, service.getFavicon(feed).favicon());
    }

    @Test
    void testAcceptsOctetStreamContentType() {
        Favicon octetStreamFavicon = new Favicon(new byte[1000], "application/octet-stream");

        Mockito.when(fetcher1.fetch(feed)).thenReturn(octetStreamFavicon);

        Assertions.assertEquals(octetStreamFavicon, service.getFavicon(feed).favicon());
        Mockito.verifyNoInteractions(fetcher2);
    }

    @Test
    void testReturnsDefaultFaviconWhenNoFetchersRegistered() throws IOException {
        FaviconResult result = newService(List.of()).getFavicon(feed);

        Assertions.assertTrue(result.favicon().mediaType().isCompatible(MediaType.valueOf("image/gif")));
    }

    @Test
    void testStoresFetchedFavicon() {
        byte[] iconBytes = new byte[1000];
        Mockito.when(fetcher1.fetch(feed)).thenReturn(new Favicon(iconBytes, "image/png"));

        service.getFavicon(feed);

        ArgumentCaptor<FeedFavicon> captor = ArgumentCaptor.forClass(FeedFavicon.class);
        Mockito.verify(feedFaviconDAO).persist(captor.capture());
        Assertions.assertSame(feed, captor.getValue().getFeed());
        Assertions.assertArrayEquals(iconBytes, captor.getValue().getIcon());
        Assertions.assertEquals("image/png", captor.getValue().getMediaType());
        Assertions.assertEquals(NOW, captor.getValue().getFetchDate());
    }

    @Test
    void testStoresMissingFaviconAndReturnsDefaultWhenAllFetchersFail() {
        Mockito.when(fetcher1.fetch(feed)).thenReturn(null);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(null);

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertTrue(result.favicon().mediaType().isCompatible(MediaType.valueOf("image/gif")));
        Assertions.assertTrue(result.favicon().icon().length > 0);
        Assertions.assertEquals(NOW.plus(RETRY_INTERVAL), result.expiresAt());

        ArgumentCaptor<FeedFavicon> captor = ArgumentCaptor.forClass(FeedFavicon.class);
        Mockito.verify(feedFaviconDAO).persist(captor.capture());
        Assertions.assertNull(captor.getValue().getIcon());
        Assertions.assertNull(captor.getValue().getMediaType());
        Assertions.assertEquals(NOW, captor.getValue().getFetchDate());
    }

    @Test
    void testReturnsStoredFaviconWithoutFetching() {
        byte[] iconBytes = new byte[1000];
        Instant fetchDate = NOW.minus(Duration.ofDays(10));
        Mockito.when(feedFaviconDAO.findByFeed(feed)).thenReturn(stored(iconBytes, "image/png", fetchDate));

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertArrayEquals(iconBytes, result.favicon().icon());
        Assertions.assertEquals(fetchDate.plus(EXPIRATION), result.expiresAt());
        Mockito.verifyNoInteractions(fetcher1, fetcher2);
        Mockito.verify(feedFaviconDAO, Mockito.never()).persist(Mockito.any());
    }

    @Test
    void testFetchesAgainWhenStoredFaviconExpired() {
        FeedFavicon stored = stored(new byte[1000], "image/png", NOW.minus(EXPIRATION).minusSeconds(1));
        Mockito.when(feedFaviconDAO.findByFeed(feed)).thenReturn(stored);

        byte[] newIcon = new byte[2000];
        Mockito.when(fetcher1.fetch(feed)).thenReturn(new Favicon(newIcon, "image/png"));

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertArrayEquals(newIcon, result.favicon().icon());
        Assertions.assertArrayEquals(newIcon, stored.getIcon());
        Assertions.assertEquals(NOW, stored.getFetchDate());
        // existing row is updated, not inserted again
        Mockito.verify(feedFaviconDAO, Mockito.never()).persist(Mockito.any());
    }

    @Test
    void testKeepsStoredFaviconAndRetriesLaterWhenRefetchFails() {
        byte[] iconBytes = new byte[1000];
        FeedFavicon stored = stored(iconBytes, "image/png", NOW.minus(EXPIRATION).minusSeconds(1));
        Mockito.when(feedFaviconDAO.findByFeed(feed)).thenReturn(stored);
        Mockito.when(fetcher1.fetch(feed)).thenReturn(null);
        Mockito.when(fetcher2.fetch(feed)).thenReturn(null);

        FaviconResult result = service.getFavicon(feed);

        // the previous favicon is still served, and fetched again after the retry interval
        Assertions.assertArrayEquals(iconBytes, result.favicon().icon());
        Assertions.assertEquals("image/png", result.favicon().mediaType().toString());
        Assertions.assertEquals(NOW.plus(RETRY_INTERVAL), result.expiresAt());

        Assertions.assertArrayEquals(iconBytes, stored.getIcon());
        Assertions.assertEquals("image/png", stored.getMediaType());
        Assertions.assertEquals(NOW.minus(EXPIRATION).plus(RETRY_INTERVAL), stored.getFetchDate());
        Mockito.verify(feedFaviconDAO, Mockito.never()).persist(Mockito.any());
    }

    @Test
    void testKeptFaviconIsServedWithoutFetchingWithinRetryInterval() {
        byte[] iconBytes = new byte[1000];
        Instant fetchDate = NOW.minus(EXPIRATION).plus(RETRY_INTERVAL).minusSeconds(1);
        Mockito.when(feedFaviconDAO.findByFeed(feed)).thenReturn(stored(iconBytes, "image/png", fetchDate));

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertArrayEquals(iconBytes, result.favicon().icon());
        Assertions.assertEquals(NOW.minusSeconds(1).plus(RETRY_INTERVAL), result.expiresAt());
        Mockito.verifyNoInteractions(fetcher1, fetcher2);
    }

    @Test
    void testReturnsDefaultWithoutFetchingWhenMissingFaviconWithinRetryInterval() {
        Instant fetchDate = NOW.minus(RETRY_INTERVAL).plusSeconds(1);
        Mockito.when(feedFaviconDAO.findByFeed(feed)).thenReturn(stored(null, null, fetchDate));

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertTrue(result.favicon().mediaType().isCompatible(MediaType.valueOf("image/gif")));
        Assertions.assertEquals(fetchDate.plus(RETRY_INTERVAL), result.expiresAt());
        Mockito.verifyNoInteractions(fetcher1, fetcher2);
    }

    @Test
    void testFetchesAgainWhenMissingFaviconRetryIntervalElapsed() {
        Mockito.when(feedFaviconDAO.findByFeed(feed))
                .thenReturn(stored(null, null, NOW.minus(RETRY_INTERVAL).minusSeconds(1)));

        Favicon validFavicon = new Favicon(new byte[1000], "image/png");
        Mockito.when(fetcher1.fetch(feed)).thenReturn(validFavicon);

        FaviconResult result = service.getFavicon(feed);

        Assertions.assertEquals(validFavicon, result.favicon());
        Assertions.assertEquals(NOW.plus(EXPIRATION), result.expiresAt());
    }

    @Test
    void testGetStoredFaviconsReturnsStoredIconsWithoutFetching() {
        Feed feedWithoutIcon = new Feed();
        feedWithoutIcon.setId(2L);
        FeedFavicon missing = new FeedFavicon();
        missing.setFeed(feedWithoutIcon);
        missing.setFetchDate(NOW);

        byte[] iconBytes = new byte[1000];
        // expired favicons are still returned
        FeedFavicon expired = stored(iconBytes, "image/png", NOW.minus(EXPIRATION).minusSeconds(1));

        Mockito.when(feedFaviconDAO.findByFeeds(List.of(feed, feedWithoutIcon))).thenReturn(List.of(expired, missing));

        Map<Long, Favicon> result = service.getStoredFavicons(List.of(feed, feedWithoutIcon));

        Assertions.assertEquals(Set.of(1L), result.keySet());
        Assertions.assertArrayEquals(iconBytes, result.get(1L).icon());
        Assertions.assertEquals(MediaType.valueOf("image/png"), result.get(1L).mediaType());
        Mockito.verifyNoInteractions(fetcher1, fetcher2);
    }

    private FeedFavicon stored(byte[] icon, String mediaType, Instant fetchDate) {
        FeedFavicon favicon = new FeedFavicon();
        favicon.setId(10L);
        favicon.setFeed(feed);
        favicon.setIcon(icon);
        favicon.setMediaType(mediaType);
        favicon.setFetchDate(fetchDate);
        return favicon;
    }
}
