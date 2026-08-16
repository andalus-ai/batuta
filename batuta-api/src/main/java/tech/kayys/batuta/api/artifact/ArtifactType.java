package tech.kayys.batuta.api.artifact;

/**
 * Kinds of artifacts the Browser Agent can produce and persist to
 * Wayang Artifact Storage. The full artifact generation/storage
 * pipeline lives in {@code batuta-artifact}; this module only
 * defines the reference contract ({@link ArtifactRef}) other modules
 * depend on.
 */
public enum ArtifactType {
    SCREENSHOT,
    DOM_SNAPSHOT,
    ACCESSIBILITY_TREE,
    MARKDOWN_EXPORT,
    PDF_EXPORT,
    DOWNLOADED_FILE,
    HAR_FILE,
    NETWORK_LOG,
    VIDEO
}
