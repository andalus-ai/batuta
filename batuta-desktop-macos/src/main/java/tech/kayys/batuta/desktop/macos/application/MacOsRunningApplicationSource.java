package tech.kayys.batuta.desktop.macos.application;

import java.util.List;

@FunctionalInterface
interface MacOsRunningApplicationSource {
    List<MacOsRunningApplication> listRunningApplications();
}
