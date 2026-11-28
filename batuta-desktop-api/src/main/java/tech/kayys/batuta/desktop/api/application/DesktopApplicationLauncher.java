package tech.kayys.batuta.desktop.api.application;

import tech.kayys.batuta.desktop.api.id.ApplicationId;

/** Optional capability for launching an application within a desktop session's policy scope. */
public interface DesktopApplicationLauncher {
    DesktopApplication launch(ApplicationId applicationId);
}
