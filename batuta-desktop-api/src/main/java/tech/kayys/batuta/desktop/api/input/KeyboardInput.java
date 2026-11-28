package tech.kayys.batuta.desktop.api.input;

import java.util.Set;

/** Explicit keyboard input capability. */
public interface KeyboardInput {
    void typeText(String text);
    void press(Key key);
    void pressChord(Set<Key> keys);
}
