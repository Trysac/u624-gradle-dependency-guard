package io.github.trysac.gradle_dependency_guard

/**
 * One configuration of a build with its dependency tree.
 *
 * @property name the name of the configuration, such as `runtimeClasspath`
 * @property dependencies the direct dependencies
 * @property resolvable `false` when Gradle marks the configuration with `(n)`: it only declares dependencies
 */
public data class DependencyConfiguration(
    public val name: String,
    public val dependencies: List<ModuleNode>,
    public val resolvable: Boolean = true,
)

/**
 * The dependencies of one Gradle project.
 *
 * @property configurations the configurations, in the order of the report
 */
public data class DependencyReport(
    public val configurations: List<DependencyConfiguration>,
) {
    /** Returns the configuration called [name], or `null` when the report does not have it. */
    public fun configuration(name: String): DependencyConfiguration? = configurations.find { it.name == name }

    /**
     * The dependencies that Gradle could not resolve, each one as `configuration: group:name:version`. A report with
     * failures does not say which modules the build uses.
     */
    public fun failures(): List<String> =
        configurations.flatMap { configuration ->
            allNodes(configuration)
                .filter { it.kind == NodeKind.FAILED }
                .map { "${configuration.name}: ${it.coordinates}" }
                .distinct()
        }

    /** Reads reports. */
    public companion object {
        /**
         * Reads the output of `gradle dependencies` for one project.
         *
         * @throws ReportFormatException when a line is not part of such a report
         */
        public fun parse(text: String): DependencyReport = ReportParser().parse(text)
    }
}

/** Every node of [configuration]. */
internal fun allNodes(configuration: DependencyConfiguration): List<ModuleNode> {
    val found = mutableListOf<ModuleNode>()
    val waiting = ArrayDeque(configuration.dependencies)
    while (waiting.isNotEmpty()) {
        val node = waiting.removeFirst()
        found += node
        waiting += node.children
    }
    return found
}

/** The lines of [text] without a byte order mark; `\n`, `\r\n` and `\r` end a line. */
internal fun linesOf(text: String): List<String> = text.removePrefix("\uFEFF").lines()
