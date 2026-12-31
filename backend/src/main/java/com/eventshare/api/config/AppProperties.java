package com.eventshare.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly-typed view of the {@code eventshare.*} configuration tree.
 * Bound once at startup; injected wherever configuration is needed instead of
 * scattering {@code @Value} lookups across the codebase.
 */
@ConfigurationProperties(prefix = "eventshare")
public record AppProperties(
        String appBaseUrl,
        Cors cors,
        Auth auth,
        R2 r2,
        Media media,
        Processing processing,
        RateLimit ratelimit
) {
    public record Cors(String allowedOrigins) {}

    public record Auth(String clerkIssuer, String clerkAudience) {}

    public record R2(
            String endpoint,
            String region,
            String accessKeyId,
            String secretAccessKey,
            String bucket,
            long presignUploadTtlSeconds,
            long presignDownloadTtlSeconds
    ) {}

    public record Media(long maxUploadBytes, String allowedContentTypes) {}

    /**
     * In-process media-processing pipeline (thumbnails, video posters). Replaces the
     * former standalone worker; a scheduler polls the media table every
     * {@code poll-interval-ms} (read directly by {@code @Scheduled}).
     */
    public record Processing(
            boolean enabled,
            int thumbnailMaxDimension,
            String videoFrameTimestamp,
            int batchSize,
            long staleAfterSeconds
    ) {}

    /**
     * @param uploadRequestsPerMinute           for each guest (or each address without a membership)
     * @param uploadRequestsPerMinutePerAddress for everyone behind one address, such as a venue's Wi-Fi
     * @param joinRequestsPerMinute             for each address, because a guest has no identity before joining
     */
    public record RateLimit(
            int uploadRequestsPerMinute,
            int uploadRequestsPerMinutePerAddress,
            int joinRequestsPerMinute
    ) {}
}
