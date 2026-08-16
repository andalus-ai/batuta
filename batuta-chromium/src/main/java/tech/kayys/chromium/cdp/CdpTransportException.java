package tech.kayys.batuta.chromium.cdp;

/**
 * Raised when the DevTools WebSocket connection itself fails: it never
 * connected, it dropped mid-session, or Chromium's process exited. Distinct
 * from {@link CdpException} (a command Chromium actively rejected) because
 * a transport failure means every other in-flight command on this session
 * failed too, and the underlying {@link tech.kayys.batuta.chromium.engine.ChromiumRuntimeEngine}
 * should be treated as dead rather than retried.
 */
public final class CdpTransportException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CdpTransportException(String message) {
        super(message);
    }

    public CdpTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
