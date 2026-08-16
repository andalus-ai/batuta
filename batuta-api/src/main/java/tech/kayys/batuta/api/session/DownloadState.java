package tech.kayys.batuta.api.session;

/**
 * Lifecycle state of a single browser download.
 */
public enum DownloadState {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELED
}
