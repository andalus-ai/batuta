/**
 * Public contract for the Wayang Browser Agent subsystem: interfaces,
 * DTOs (records), enums, and the exception hierarchy that every other
 * browser module (runtime, playwright, tools, executor, planner,
 * memory, observation, artifact, recorder, plugin) depends on.
 *
 * <p>
 * This module has zero third-party dependencies and zero
 * implementation classes by design (see SOLID / "everything
 * interface-driven" in the platform's design principles), so that
 * every concrete piece -- the browser provider, the action
 * implementations, the planner strategy -- stays fully replaceable
 * without ever changing this module.
 */
package tech.kayys.batuta.api;
