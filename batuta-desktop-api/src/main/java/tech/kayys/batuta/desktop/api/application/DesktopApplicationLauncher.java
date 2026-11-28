package tech.kayys.batuta.desktop.api.application;

/** Optional capability for launching an application within a desktop session's policy scope. */
public interface DesktopApplicationLauncher {
    DesktopApplication launch(String applicationId);
}
