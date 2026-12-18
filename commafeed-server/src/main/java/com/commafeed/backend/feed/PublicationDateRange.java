package com.commafeed.backend.feed;

import java.time.Instant;

/** Publication dates in the half-open interval [from, before). Either bound may be absent. */
public record PublicationDateRange(Instant from, Instant before) {
    public static final PublicationDateRange ALL = new PublicationDateRange(null, null);
}
