package com.commafeed.backend.dao;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.model.Feed;
import com.commafeed.backend.model.FeedFavicon;
import com.commafeed.backend.model.FeedFavicon_;

import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaDelete;

import org.hibernate.query.criteria.CriteriaDefinition;

import java.util.Collection;
import java.util.List;

@Singleton
public class FeedFaviconDAO extends GenericDAO<FeedFavicon> {

    public FeedFaviconDAO(EntityManager entityManager, CommaFeedConfiguration config) {
        super(entityManager, FeedFavicon.class, config);
    }

    public FeedFavicon findByFeed(Feed feed) {
        return query(
                        new CriteriaDefinition<>(getEntityManager(), FeedFavicon.class) {
                            {
                                var favicon = from(FeedFavicon.class);
                                where(equal(favicon.get(FeedFavicon_.feed), feed));
                            }
                        })
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null);
    }

    public List<FeedFavicon> findByFeeds(Collection<Feed> feeds) {
        if (feeds.isEmpty()) {
            return List.of();
        }

        return query(
                        new CriteriaDefinition<>(getEntityManager(), FeedFavicon.class) {
                            {
                                var favicon = from(FeedFavicon.class);
                                where(favicon.get(FeedFavicon_.feed).in(feeds));
                            }
                        })
                .getResultList();
    }

    public int deleteByFeeds(Collection<Feed> feeds) {
        if (feeds.isEmpty()) {
            return 0;
        }

        CriteriaDelete<FeedFavicon> delete =
                getEntityManager().getCriteriaBuilder().createCriteriaDelete(FeedFavicon.class);
        delete.where(delete.from(FeedFavicon.class).get(FeedFavicon_.feed).in(feeds));
        return getEntityManager().createStatement(delete).execute();
    }
}
