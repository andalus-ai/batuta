package tech.kayys.batuta.desktop.api.clipboard;

/** Optional clipboard capability. Access is session-policy controlled. */
public interface DesktopClipboard {
    String readText();
    void writeText(String text);
}
