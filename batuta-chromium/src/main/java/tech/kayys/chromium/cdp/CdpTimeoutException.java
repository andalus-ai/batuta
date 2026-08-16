package tech.kayys.batuta.chromium.cdp;

import java.time.Duration;

/**
 * Raised when a CDP command or awaited event did not complete within the
 * caller-supplied timeout. Unlike {@link CdpException}, this is never
 * something Chromium itself reported -- CDP commands have no built-in
 * timeout concept; the client (this class) is the one declaring defeat.
 * That distinction matters to callers: on a real {@link CdpException} the
 * command is known to have failed, but on a timeout the command may still
 * complete later (the response is simply discarded when it arrives).
 */
public final class CdpTimeoutException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CdpTimeoutException(String what, Duration timeout) {
        super(what + " timed out after " + timeout);
    }
}
