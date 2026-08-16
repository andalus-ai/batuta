/**
 * batuta-runtime SPI implementations backed by
 * {@link tech.kayys.batuta.chromium.cdp.CdpSession}: one {@link
 * tech.kayys.batuta.chromium.engine.ChromiumRuntimeEngine} per launched
 * Chromium process, one
 * {@link tech.kayys.batuta.chromium.engine.ChromiumContextEngine}
 * per real, isolated CDP browser context, one {@link
 * tech.kayys.batuta.chromium.engine.ChromiumPageEngine} per attached
 * page target.
 */
package tech.kayys.batuta.chromium.engine;
