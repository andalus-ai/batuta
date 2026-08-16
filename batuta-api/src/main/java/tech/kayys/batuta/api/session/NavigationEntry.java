package tech.kayys.batuta.api.session;

import java.time.Instant;
import java.util.Objects;

/**
 * A single entry in a page's navigation history.
 *
 * @param url       the URL navigated to
 * @param title     the document title at the time of navigation, may be empty
 * @param timestamp when the navigation completed
 */
public record NavigationEntry(String url, String title, Instant timestamp) {

    public NavigationEntry {
        Objects.requireNonNull(url, "url must not be null");
        title = title == null ? "" : title;
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }
}
