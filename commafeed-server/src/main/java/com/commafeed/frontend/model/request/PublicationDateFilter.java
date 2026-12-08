package com.commafeed.frontend.model.request;

import com.commafeed.backend.feed.PublicationDateRange;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.QueryParam;

import lombok.Getter;
import lombok.Setter;

import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;

import java.time.Instant;

@Getter
@Setter
public class PublicationDateFilter {
    @QueryParam("publishedFrom")
    @Parameter(description = "include entries published at or after this Unix timestamp in milliseconds")
    private Long publishedFrom;

    @QueryParam("publishedBefore")
    @Parameter(description = "include entries published strictly before this Unix timestamp in milliseconds")
    private Long publishedBefore;

    public PublicationDateRange toRange() {
        return toRange(publishedFrom, publishedBefore);
    }

    public static PublicationDateRange toRange(Long from, Long before) {
        if (from != null && before != null && from >= before) {
            throw new BadRequestException("publishedFrom must be earlier than publishedBefore");
        }
        return new PublicationDateRange(
                from == null ? null : Instant.ofEpochMilli(from), before == null ? null : Instant.ofEpochMilli(before));
    }
}
