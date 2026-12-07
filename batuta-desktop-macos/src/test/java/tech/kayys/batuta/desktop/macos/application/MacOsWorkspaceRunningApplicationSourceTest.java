package tech.kayys.batuta.desktop.macos.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.jna.Pointer;
import org.junit.jupiter.api.Test;

class MacOsWorkspaceRunningApplicationSourceTest {
    @Test
    void treatsJavaNullAndZeroAddressAsNullPointers() {
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(null)).isTrue();
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.NULL)).isTrue();
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.createConstant(0))).isTrue();
    }

    @Test
    void recognizesNonZeroNativePointers() {
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.createConstant(1))).isFalse();
    }
}
