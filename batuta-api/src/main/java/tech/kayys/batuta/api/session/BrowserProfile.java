package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.ProfileId;
import tech.kayys.batuta.api.id.TenantId;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * A persisted, reusable browser identity: cookies/storage state and
 * optionally a full user-data directory, scoped to a tenant. Passing a
 * {@code BrowserProfile}'s id in {@code BrowserOptions.profileId()}
 * causes the runtime to restore this identity instead of starting from
 * a blank context.
 *
 * @param id               unique profile identifier
 * @param tenantId         owning tenant, enforced by the security layer
 * @param name             human-readable name, e.g.
 *                         {@code "acme-crm-service-account"}
 * @param persistent       whether this profile is written back to storage after
 *                         each session
 * @param storageStatePath path to a serialized storage-state file (cookies +
 *                         localStorage), if any
 * @param userDataDirPath  path to a full browser user-data directory, if any
 */
public record BrowserProfile(
        ProfileId id,
        TenantId tenantId,
        String name,
        boolean persistent,
        Optional<Path> storageStatePath,
        Optional<Path> userDataDirPath) {

    public BrowserProfile {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(name, "name must not be null");
        storageStatePath = storageStatePath == null ? Optional.empty() : storageStatePath;
        userDataDirPath = userDataDirPath == null ? Optional.empty() : userDataDirPath;
    }
}
