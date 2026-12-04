package com.commafeed.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;

import java.sql.Types;
import java.time.Instant;

/** Favicon of a feed, stored in the database to avoid fetching it on every request */
@Entity
@Table(name = "FEEDFAVICONS")
@SuppressWarnings("serial")
@Getter
@Setter
public class FeedFavicon extends AbstractModel {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feed_id", nullable = false, unique = true)
    private Feed feed;

    /** the favicon bytes, null if no favicon could be found for the feed */
    @Lob
    @Column(length = Integer.MAX_VALUE)
    @JdbcTypeCode(Types.LONGVARBINARY)
    private byte[] icon;

    @Column(length = 255)
    private String mediaType;

    /** last time we tried to fetch the favicon */
    @Column(nullable = false)
    private Instant fetchDate;
}
