package com.commafeed.backend.service;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.dao.FeedFaviconDAO;
import com.commafeed.backend.dao.UnitOfWork;
import com.commafeed.backend.favicon.Favicon;
import com.commafeed.backend.favicon.FaviconFetcher;
import com.commafeed.backend.model.Feed;
import com.commafeed.backend.model.FeedFavicon;
import com.google.common.collect.Lists;
import com.google.common.io.Resources;
import com.google.common.util.concurrent.Striped;

import io.quarkus.arc.All;

import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MediaType;

import lombok.extern.slf4j.Slf4j;

import org.apache.commons.lang3.ArrayUtils;

import java.io.IOException;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.Lock;

@Singleton
@Slf4j
public class FeedFaviconService {

    // only accept image types, and octet-stream because some servers use it for .ico files
    private static final Set<MediaType> ICON_MIMETYPE_WHITELIST =
            Set.of(new MediaType("image", MediaType.MEDIA_TYPE_WILDCARD), MediaType.APPLICATION_OCTET_STREAM_TYPE);
    private static final long MIN_ICON_LENGTH = 100;
    private static final long MAX_ICON_LENGTH = 100000;
    private static final int STORED_FAVICONS_BATCH_SIZE = 500;

    private final List<FaviconFetcher> faviconFetchers;
    private final FeedFaviconDAO feedFaviconDAO;
    private final UnitOfWork unitOfWork;
    private final CommaFeedConfiguration config;
    private final InstantSource instantSource;
    private final Striped<Lock> locks = Striped.lazyWeakLock(100000);
    private final Favicon defaultFavicon;

    public FeedFaviconService(
            @All List<FaviconFetcher> faviconFetchers,
            FeedFaviconDAO feedFaviconDAO,
            UnitOfWork unitOfWork,
            CommaFeedConfiguration config,
            InstantSource instantSource)
            throws IOException {
        this.faviconFetchers = faviconFetchers;
        this.feedFaviconDAO = feedFaviconDAO;
        this.unitOfWork = unitOfWork;
        this.config = config;
        this.instantSource = instantSource;
        this.defaultFavicon =
                new Favicon(
                        Resources.toByteArray(
                                Objects.requireNonNull(getClass().getResource("/images/default_favicon.gif"))),
                        "image/gif");
    }

    /**
     * Get the favicon of a feed. The favicon is read from the database if it has not expired yet, otherwise it is
     * fetched and stored in the database.
     *
     * @return the favicon of the feed, or the default favicon if none could be found, and the date after which the
     *     favicon should be fetched again
     */
    public FaviconResult getFavicon(Feed feed) {
        FaviconResult stored = toValidResult(findStored(feed));
        if (stored != null) {
            return stored;
        }

        Lock lock = locks.get(feed.getId());
        lock.lock();
        try {
            // another thread may have fetched the favicon while we were waiting for the lock
            FeedFavicon previous = findStored(feed);
            stored = toValidResult(previous);
            if (stored != null) {
                return stored;
            }

            // fetch outside of a transaction to avoid holding a database connection during http calls
            Favicon fetched = fetchFromRemote(feed);
            Instant now = instantSource.instant();

            if (fetched == null && previous != null && previous.getIcon() != null) {
                // the favicon could not be fetched again, keep serving the previous favicon and try again after the
                // retry interval instead of replacing it with the default one
                Favicon previousFavicon = new Favicon(previous.getIcon(), previous.getMediaType());
                Instant fetchDate = now.minus(config.favicon().expiration()).plus(config.favicon().retryInterval());
                save(feed, previousFavicon, fetchDate);
                return toResult(previousFavicon, fetchDate);
            }

            save(feed, fetched, now);
            return toResult(fetched, now);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Get the favicons already stored in the database for the given feeds, without fetching anything. Expired favicons
     * are returned as well. Feeds without a stored favicon, or for which no favicon could be found, are not included.
     */
    public Map<Long, Favicon> getStoredFavicons(Collection<Feed> feeds) {
        Map<Long, Favicon> favicons = new HashMap<>();
        for (List<Feed> partition : Lists.partition(List.copyOf(feeds), STORED_FAVICONS_BATCH_SIZE)) {
            unitOfWork.call(() -> feedFaviconDAO.findByFeeds(partition)).stream()
                    .filter(f -> f.getIcon() != null)
                    .forEach(f -> favicons.put(f.getFeed().getId(), new Favicon(f.getIcon(), f.getMediaType())));
        }
        return favicons;
    }

    private FeedFavicon findStored(Feed feed) {
        return unitOfWork.call(() -> feedFaviconDAO.findByFeed(feed));
    }

    /**
     * @return the result for the stored favicon, or null if there is none or if it has expired
     */
    private FaviconResult toValidResult(FeedFavicon stored) {
        if (stored == null) {
            return null;
        }

        Favicon favicon = stored.getIcon() == null ? null : new Favicon(stored.getIcon(), stored.getMediaType());
        FaviconResult result = toResult(favicon, stored.getFetchDate());
        return result.expiresAt().isAfter(instantSource.instant()) ? result : null;
    }

    private void save(Feed feed, Favicon favicon, Instant fetchDate) {
        unitOfWork.run(() -> {
            FeedFavicon entity = feedFaviconDAO.findByFeed(feed);
            if (entity == null) {
                entity = new FeedFavicon();
                entity.setFeed(feed);
            }
            entity.setIcon(favicon == null ? null : favicon.icon());
            entity.setMediaType(favicon == null ? null : favicon.mediaType().toString());
            entity.setFetchDate(fetchDate);
            if (entity.getId() == null) {
                feedFaviconDAO.persist(entity);
            }
        });
    }

    private FaviconResult toResult(Favicon favicon, Instant fetchDate) {
        if (favicon == null) {
            return new FaviconResult(defaultFavicon, fetchDate.plus(config.favicon().retryInterval()));
        }
        return new FaviconResult(favicon, fetchDate.plus(config.favicon().expiration()));
    }

    private Favicon fetchFromRemote(Feed feed) {
        for (FaviconFetcher faviconFetcher : faviconFetchers) {
            Favicon icon = faviconFetcher.fetch(feed);
            if (isFaviconValid(icon)) {
                return icon;
            }
        }
        return null;
    }

    private static boolean isFaviconValid(Favicon favicon) {
        if (favicon == null || ArrayUtils.isEmpty(favicon.icon())) {
            return false;
        }

        long length = favicon.icon().length;
        if (length < MIN_ICON_LENGTH) {
            log.debug("Length {} below MIN_ICON_LENGTH {}", length, MIN_ICON_LENGTH);
            return false;
        }

        if (length > MAX_ICON_LENGTH) {
            log.debug("Length {} greater than MAX_ICON_LENGTH {}", length, MAX_ICON_LENGTH);
            return false;
        }

        if (ICON_MIMETYPE_WHITELIST.stream().noneMatch(wl -> wl.isCompatible(favicon.mediaType()))) {
            log.debug("Content-Type {} is not allowed", favicon.mediaType());
            return false;
        }

        return true;
    }

    /**
     * @param favicon the favicon to return
     * @param expiresAt the date after which the favicon will be fetched again
     */
    public record FaviconResult(Favicon favicon, Instant expiresAt) {}
}
