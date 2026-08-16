/**
 * A minimal Chrome DevTools Protocol (CDP) client: one WebSocket connection
 * per launched browser ({@link tech.kayys.batuta.chromium.cdp.CdpSession}),
 * multiplexing every attached target/page over it via CDP's flattened
 * session mode. Built on {@link java.net.http.WebSocket} -- no external
 * dependency, no native code.
 */
package tech.kayys.batuta.chromium.cdp;
