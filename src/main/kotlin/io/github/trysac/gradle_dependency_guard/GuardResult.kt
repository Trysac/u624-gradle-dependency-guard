package io.github.trysac.gradle_dependency_guard

/** One difference between a report and its baseline. */
public sealed interface DependencyChange {
    /** The configuration with the difference. */
    public val configuration: String

    /** The module as `group:name`. */
    public val module: String

    /**
     * The shortest chain from the configuration to the module, both ends included. A lockfile and a baseline keep no
     * chains, so the path then has only the module.
     */
    public val path: List<String>
}

/**
 * A module that is not in the baseline.
 *
 * @property version the selected version
 */
public data class Added(
    override val configuration: String,
    override val module: String,
    public val version: String,
    override val path: List<String>,
) : DependencyChange

/**
 * A module that is only in the baseline. Its path has only the module.
 *
 * @property version the version in the baseline
 */
public data class Removed(
    override val configuration: String,
    override val module: String,
    public val version: String,
    override val path: List<String>,
) : DependencyChange

/**
 * A module with a higher version than in the baseline.
 *
 * @property from the version in the baseline
 * @property to the selected version
 */
public data class Upgraded(
    override val configuration: String,
    override val module: String,
    public val from: String,
    public val to: String,
    override val path: List<String>,
) : DependencyChange

/**
 * A module with a lower version than in the baseline.
 *
 * @property from the version in the baseline
 * @property to the selected version
 */
public data class Downgraded(
    override val configuration: String,
    override val module: String,
    public val from: String,
    public val to: String,
    override val path: List<String>,
) : DependencyChange

/**
 * Something that a rule forbids.
 *
 * @property rule the name of the rule as in `guard.properties`: `deny`, `allow-snapshots` or `max-modules`
 * @property configuration the configuration that breaks the rule
 * @property detail the denied module or snapshot, or the number of modules
 * @property path the shortest chain that brings the module; empty for `max-modules`
 */
public data class GuardViolation(
    public val rule: String,
    public val configuration: String,
    public val detail: String,
    public val path: List<String>,
)

/**
 * The result of [guard].
 *
 * @property changes the differences, by configuration and module
 * @property violations the broken rules, by configuration
 */
public data class GuardResult(
    public val changes: List<DependencyChange>,
    public val violations: List<GuardViolation>,
) {
    /** Whether there is neither a change nor a violation. */
    public val isClean: Boolean get() = changes.isEmpty() && violations.isEmpty()
}
