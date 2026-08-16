package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.DownloadId;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Tracks a single browser download from initiation through completion.
 *
 * @param id                unique identifier of this download
 * @param url               source URL of the download
 * @param suggestedFilename filename suggested by the server/browser
 * @param path              local path once persisted to Wayang Artifact
 *                          Storage, empty until completed
 * @param state             current lifecycle state
 * @param startedAt         when the download began
 * @param completedAt       when the download finished, empty while in progress
 * @param sizeBytes         total size in bytes, -1 if unknown
 */
public record DownloadInfo(
        DownloadId id,
        String url,
        String suggestedFilename,
        Optional<Path> path,
        DownloadState state,
        Instant startedAt,
        Optional<Instant> completedAt,
        long sizeBytes) {

    public DownloadInfo {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(url, "url must not be null");
        suggestedFilename = suggestedFilename == null ? "" : suggestedFilename;
        path = path == null ? Optional.empty() : path;
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        completedAt = completedAt == null ? Optional.empty() : completedAt;
    }
}
