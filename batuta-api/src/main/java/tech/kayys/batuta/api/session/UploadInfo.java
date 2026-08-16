package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.UploadId;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/**
 * Records a single file having been supplied to a browser upload input.
 *
 * @param id             unique identifier of this upload
 * @param filePath       local path of the file that was uploaded
 * @param targetSelector selector of the file input the upload was applied to
 * @param uploadedAt     when the upload was performed
 */
public record UploadInfo(UploadId id, Path filePath, String targetSelector, Instant uploadedAt) {

    public UploadInfo {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(targetSelector, "targetSelector must not be null");
        Objects.requireNonNull(uploadedAt, "uploadedAt must not be null");
    }
}
