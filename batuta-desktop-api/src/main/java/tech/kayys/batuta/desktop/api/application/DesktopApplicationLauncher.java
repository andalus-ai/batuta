package tech.kayys.batuta.desktop.api.application;

import tech.kayys.batuta.desktop.api.id.ApplicationId;
import java.util.List;

/** Optional capability for discovering and launching applications within session policy scope. */
public interface DesktopApplicationLauncher {
    List<ApplicationDescriptor> availableApplications();
    DesktopApplication launch(ApplicationId applicationId);
}
