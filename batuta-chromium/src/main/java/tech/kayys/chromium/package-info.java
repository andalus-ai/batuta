/**
 * BrowserEngineFactory implementation registered under the "chromium-cdp"
 * provider key. Launches Chromium directly (see {@link
 * tech.kayys.batuta.chromium.ChromiumProcess}) and drives it over the
 * Chrome DevTools Protocol (see {@link tech.kayys.batuta.chromium.cdp}) --
 * no subprocess sidecar, no Python, no native/Rust binding, no dependency
 * on any third-party browser-automation library.
 */
package tech.kayys.batuta.chromium;
