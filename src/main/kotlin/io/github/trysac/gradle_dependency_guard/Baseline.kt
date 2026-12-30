package io.github.trysac.gradle_dependency_guard

private val SECTION = Regex("""\[([^\s:\[\]]+)]""")
private val ENTRY = Regex("""[^\s:]*:[^\s:]+:[^\s:]+""")

/**
 * The reviewed modules of a build.
 *
 * @property modules the modules of each configuration as `group:name:version`
 */
public data class Baseline(
    public val modules: Map<String, Set<String>>,
) {
    /** Writes and reads baselines. */
    public companion object {
        /**
         * Returns the text of a baseline: a `[configuration]` line for each resolvable configuration, and below it one
         * sorted `group:name:version` per line. The lines end with `\n` on every system. Projects, constraints and
         * dependencies without a selected version are not part of it.
         */
        public fun write(report: DependencyReport): String =
            buildString {
                append("# Reviewed dependencies. Written by gradle-dependency-guard.\n")
                of(report).modules.toSortedMap().forEach { (configuration, modules) ->
                    append("\n[").append(configuration).append("]\n")
                    modules.sorted().forEach { append(it).append('\n') }
                }
            }

        /** Returns the baseline that [write] would write for [report]. */
        public fun of(report: DependencyReport): Baseline =
            Baseline(
                report.configurations.filter { it.resolvable }.associate { configuration ->
                    configuration.name to
                        allNodes(configuration)
                            .filter { it.kind == NodeKind.MODULE }
                            .map { it.coordinates }
                            .toSet()
                },
            )

        /**
         * Reads the text of a baseline. Empty lines and lines that start with `#` have no meaning.
         *
         * @throws ReportFormatException when a line is neither a configuration nor a module
         */
        public fun parse(text: String): Baseline {
            val modules = LinkedHashMap<String, MutableSet<String>>()
            var current: MutableSet<String>? = null
            linesOf(text).map { it.trim() }.forEachIndexed { index, line ->
                val section = SECTION.matchEntire(line)?.groupValues?.get(1)
                when {
                    line.isEmpty() || line.startsWith("#") -> Unit
                    section != null -> current = modules.getOrPut(section) { sortedSetOf() }
                    else -> (current?.takeIf { ENTRY.matches(line) } ?: refuse(index + 1, line)) += line
                }
            }
            return Baseline(modules)
        }

        private fun refuse(
            number: Int,
            line: String,
        ): Nothing = throw ReportFormatException(number, "unknown baseline line \"$line\"")
    }
}
