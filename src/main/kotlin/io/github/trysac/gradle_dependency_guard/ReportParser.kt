package io.github.trysac.gradle_dependency_guard

private const val INDENT = 5
private const val NOT_RESOLVED_MARK = " (n)"
private const val NO_DEPENDENCIES = "No dependencies"
private val RULER = Regex("-{20,}")
private val HEADER = Regex("""([^\s:]+)(?: - .*)?""")
private val TREE_LINE = Regex("""((?:\| {4}| {5})*)(?:\+---|\\---) (.+)""")

/** The lines that Gradle prints around the trees: progress, legend and result. */
private val SURROUNDINGS =
    listOf(
        """\([*cn]\) - .+""",
        """A web-based, searchable dependency report is available by adding the --scan option\.""",
        """> (?:Task|Configure project) :.*""",
        """BUILD SUCCESSFUL in .+""",
        """\d+ actionable tasks?: .+""",
        """Starting a Gradle Daemon.*""",
        """To honour the JVM settings for this build a single-use Daemon process will be forked\..*""",
        """Daemon will be stopped at the end of the build ?""",
        """Persisted dependency lock state for .+""",
        """Consider enabling configuration cache to speed up this build: .+""",
        """Calculating task graph as .+""",
        """Reusing configuration cache\.""",
        """Configuration cache entry .+""",
    ).map(::Regex)

/** Reads one report. The state is the configuration that is open and the branch that leads to the last node. */
internal class ReportParser {
    private class Draft(
        val node: ModuleNode,
    ) {
        val children = mutableListOf<Draft>()

        fun build(): ModuleNode = node.copy(children = children.map { it.build() })
    }

    private class Open(
        val name: String,
        val resolvable: Boolean,
        val line: Int,
    ) {
        val roots = mutableListOf<Draft>()
        val branch = mutableListOf<Draft>()
        var saysEmpty = false
        val hasContent get() = saysEmpty || roots.isNotEmpty()
    }

    private val finished = LinkedHashMap<String, DependencyConfiguration>()
    private var open: Open? = null
    private var insideTitle = false

    fun parse(text: String): DependencyReport {
        val lines = linesOf(text)
        lines.forEachIndexed { index, line -> read(line, index + 1) }
        close()
        if (insideTitle || finished.isEmpty()) {
            throw ReportFormatException(lines.size, "the report ends without a configuration")
        }
        return DependencyReport(finished.values.toList())
    }

    private fun read(
        line: String,
        number: Int,
    ) {
        val tree = TREE_LINE.matchEntire(line)
        when {
            RULER.matches(line) -> {
                close()
                insideTitle = !insideTitle
            }

            insideTitle -> {}

            line.isBlank() -> {
                close()
            }

            tree != null -> {
                addNode(tree, number)
            }

            line == NO_DEPENDENCIES -> {
                markEmpty(number)
            }

            SURROUNDINGS.any { it.matches(line) } -> {
                close()
            }

            else -> {
                openConfiguration(line, number)
            }
        }
    }

    private fun addNode(
        tree: MatchResult,
        number: Int,
    ) {
        val current = open?.takeIf { !it.saysEmpty } ?: throw ReportFormatException(number, "a tree without a header")
        val depth = tree.groupValues[1].length / INDENT
        if (depth > current.branch.size) throw ReportFormatException(number, "a node without its parent")
        val draft = Draft(parseNode(tree.groupValues[2], number))
        while (current.branch.size > depth) current.branch.removeLast()
        (current.branch.lastOrNull()?.children ?: current.roots) += draft
        current.branch += draft
    }

    private fun markEmpty(number: Int) {
        val current = open?.takeIf { !it.hasContent }
        if (current == null) throw ReportFormatException(number, "\"$NO_DEPENDENCIES\" without a header")
        current.saysEmpty = true
    }

    private fun openConfiguration(
        line: String,
        number: Int,
    ) {
        val resolvable = !line.endsWith(NOT_RESOLVED_MARK)
        val header = HEADER.matchEntire(line.removeSuffix(NOT_RESOLVED_MARK))
        if (header == null || open != null) throw ReportFormatException(number, "unknown line \"$line\"")
        val name = header.groupValues[1]
        if (name in finished) {
            throw ReportFormatException(number, "a second configuration \"$name\"; read one project at a time")
        }
        open = Open(name, resolvable, number)
    }

    /** Ends the open configuration. A name that nothing follows was not a header but an unknown line. */
    private fun close() {
        val current = open ?: return
        if (!current.hasContent) throw ReportFormatException(current.line, "unknown line \"${current.name}\"")
        finished[current.name] =
            DependencyConfiguration(current.name, current.roots.map { it.build() }, current.resolvable)
        open = null
    }
}
