/**
 * The provider extension point (a Port in the Clean Architecture sense): BrowserEngineFactory, RuntimeEngine, ContextEngine, PageEngine. A provider module (e.g. a future Rustwright-backed module, talking to a sidecar process) implements these to supply real browser I/O; everything generic lives once in this module instead of being reimplemented per provider.
 */
package tech.kayys.batuta.runtime.spi;
