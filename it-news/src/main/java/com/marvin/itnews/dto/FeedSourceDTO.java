package com.marvin.itnews.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "RSS feed source configuration")
public record FeedSourceDTO(
        @Schema(description = "Feed config ID")
        Integer id,

        @NotBlank
        @Schema(description = "Feed source name", example = "Baeldung")
        String name,

        @NotBlank
        @Schema(description = "Feed URL")
        String url,

        @NotBlank
        @Schema(description = "Feed category", example = "Java")
        String category,

        @Schema(description = "Whether the feed is active")
        boolean active,

        @Min(1)
        @Max(365)
        @Schema(description = "Days articles of this feed are kept; if omitted, 7 on create and unchanged on update",
                example = "7")
        Integer retentionDays
) {

    /** Canonical constructor, used for JSON deserialization. */
    @JsonCreator
    public FeedSourceDTO {
    }

    /**
     * Creates a feed source without an explicit retention.
     *
     * @param id       feed config ID
     * @param name     feed source name
     * @param url      feed URL
     * @param category feed category
     * @param active   whether the feed is active
     */
    public FeedSourceDTO(Integer id, String name, String url, String category, boolean active) {
        this(id, name, url, category, active, null);
    }

}
