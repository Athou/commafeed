package com.commafeed.frontend.model.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import lombok.Data;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.io.Serializable;
import java.util.List;

@SuppressWarnings("serial")
@Schema(description = "Mark Request")
@Data
public class MarkRequest implements Serializable {

    @Schema(description = "entry id, category id, 'all' or 'starred'", required = true)
    @NotEmpty
    @Size(max = 128)
    private String id;

    @Schema(description = "mark as read or unread", required = true)
    private boolean read;

    @Schema(description = "mark only entries older than this")
    private Long olderThan;

    @Schema(description = "only mark entries published at or after this Unix timestamp in milliseconds")
    private Long publishedFrom;

    @Schema(description = "only mark entries published strictly before this Unix timestamp in milliseconds")
    private Long publishedBefore;

    @Schema(
            description =
                    "pass the timestamp you got from the entry list to avoid marking entries that may have been fetched"
                            + " in the mean time and never displayed")
    private Long insertedBefore;

    @Schema(description = "only mark read if a feed has these keywords in the title or rss content")
    @Size(max = 128)
    private String keywords;

    @Schema(description = "if marking a category or 'all', exclude those subscriptions from the marking")
    private List<Long> excludedSubscriptions;

    @Schema(description = "if marking a category or 'all', only mark entries tagged with this tag")
    @Size(max = 40)
    private String tag;
}
