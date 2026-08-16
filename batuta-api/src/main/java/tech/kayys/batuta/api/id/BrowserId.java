package tech.kayys.batuta.api.id;

/**
 * Marker for the family of strongly-typed identifier value objects used
 * throughout the Browser Agent API (session, tenant, context, page, tab,
 * action, observation, artifact, download, upload).
 *
 * <p>
 * Using dedicated types instead of raw {@link String}/{@link java.util.UUID}
 * prevents accidentally passing a {@code TenantId} where a {@code SessionId}
 * is expected, which is easy to do when every identifier is "just a string".
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public sealed interface BrowserId permits
        SessionId, TenantId, ContextId, PageId, TabId, ProfileId,
        ActionId, ObservationId, ArtifactId, DownloadId, UploadId {

    String value();
}
