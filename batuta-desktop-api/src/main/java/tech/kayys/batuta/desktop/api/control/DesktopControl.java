package tech.kayys.batuta.desktop.api.control;

/** Semantic interaction with an accessibility control. */
public interface DesktopControl {
    ControlDescriptor descriptor();
    void invoke();
    void focus();

    /** Sets a textual value when supported by the control and provider. */
    void setValue(String value);
}
