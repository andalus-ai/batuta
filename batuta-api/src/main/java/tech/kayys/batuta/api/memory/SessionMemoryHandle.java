package tech.kayys.batuta.api.memory;

import java.util.Objects;

/**
 * A stable reference from a {@code BrowserSession} to its memory store.
 *
 * <p>
 * This is intentionally a thin placeholder: the full memory contract
 * (visited URLs, known elements, authentication state, extracted data,
 * planner notes, observation history, short-term vs. long-term tiers)
 * is the responsibility of {@code batuta-memory}, which is built
 * after {@code runtime}, {@code tools}, and {@code executor} per the
 * dependency-ordered module sequence. Keeping only an opaque
 * {@code memoryId} here means {@code batuta-api} does not need
 * to change when the memory module's design is finalized.
 *
 * @param memoryId opaque identifier resolvable by the memory module
 */
public record SessionMemoryHandle(String memoryId) {

    public SessionMemoryHandle {
        Objects.requireNonNull(memoryId, "memoryId must not be null");
        if (memoryId.isBlank()) {
            throw new IllegalArgumentException("memoryId must not be blank");
        }
    }
}
