package io.github.trysac.gradle_dependency_guard

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Combinators
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals

private const val MAX_DEPTH = 4
private const val MAX_CHILDREN = 3

class RoundTripProperties {
    @Property
    fun roundTrip(
        @ForAll("reports") report: DependencyReport,
    ) {
        assertEquals(report, DependencyReport.parse(print(report)))
    }

    @Property
    fun baselineRoundTrip(
        @ForAll("reports") report: DependencyReport,
    ) {
        assertEquals(Baseline.of(report), Baseline.parse(Baseline.write(report)))
    }

    @Provide
    fun reports(): Arbitrary<DependencyReport> {
        val names =
            Arbitraries
                .strings()
                .alpha()
                .ofMinLength(1)
                .ofMaxLength(MAX_DEPTH)
        val trees = tree(MAX_DEPTH).list().ofMaxSize(MAX_CHILDREN)
        return Combinators
            .combine(names, trees, Arbitraries.of(true, false))
            .`as`(::DependencyConfiguration)
            .list()
            .ofMinSize(1)
            .ofMaxSize(MAX_CHILDREN)
            .uniqueElements { it.name }
            .map(::DependencyReport)
    }

    private fun tree(depth: Int): Arbitrary<ModuleNode> {
        if (depth == 0) return nodes()
        val children = tree(depth - 1).list().ofMaxSize(MAX_CHILDREN)
        return Combinators.combine(nodes(), children).`as` { node, below ->
            val isLeaf = node.repeated || node.kind !in setOf(NodeKind.MODULE, NodeKind.PROJECT)
            if (isLeaf) node else node.copy(children = below)
        }
    }

    private fun nodes(): Arbitrary<ModuleNode> {
        val groups = Arbitraries.of("com.a", "com.b", "org.c")
        val names = Arbitraries.of("core", "api", "x-1")
        val versions = Arbitraries.of("1.0", "1.10", "2.0-rc-1", "3.0-SNAPSHOT")
        val requests = Arbitraries.of("1.0", "1.+", "[1.0,2.0)", "{strictly [2.8, 2.9[}").injectNull(0.2)
        val replaced = Arbitraries.of("old.group:old").injectNull(0.8)
        val module =
            Combinators
                .combine(groups, names, requests, versions, Arbitraries.of(true, false), replaced)
                .`as` { group, name, requested, selected, repeated, replaces ->
                    ModuleNode(group, name, requested, selected, repeated = repeated, replaces = replaces)
                }
        val withoutSelection = Arbitraries.of(NodeKind.FAILED, NodeKind.NOT_RESOLVED)
        val unresolved =
            Combinators.combine(groups, names, requests, withoutSelection).`as` { group, name, requested, kind ->
                ModuleNode(group, name, requested, null, kind = kind)
            }
        val constraint =
            Combinators.combine(groups, names, versions).`as` { group, name, version ->
                ModuleNode(group, name, version, version, kind = NodeKind.CONSTRAINT)
            }
        val project = names.map { ModuleNode("", ":$it", null, null, kind = NodeKind.PROJECT) }
        return Arbitraries.oneOf(listOf(module, unresolved, constraint, project))
    }

    /** Prints [report] in the format of Gradle. */
    private fun print(report: DependencyReport): String =
        buildString {
            val ruler = "-".repeat(60)
            appendLine("\n> Task :dependencies\n\n$ruler\nRoot project 'random'\n$ruler\n")
            report.configurations.forEach { configuration ->
                append(configuration.name).append(" - Some words.")
                appendLine(if (configuration.resolvable) "" else " (n)")
                if (configuration.dependencies.isEmpty()) appendLine("No dependencies")
                printTree(configuration.dependencies, "")
                appendLine()
            }
            appendLine("(*) - Indicates repeated occurrences of a transitive dependency subtree.")
            appendLine("\nBUILD SUCCESSFUL in 1s\n1 actionable task: 1 executed")
        }

    private fun StringBuilder.printTree(
        nodes: List<ModuleNode>,
        prefix: String,
    ) {
        nodes.forEachIndexed { index, node ->
            val isLast = index == nodes.lastIndex
            append(prefix).append(if (isLast) """\--- """ else "+--- ").appendLine(textOf(node))
            printTree(node.children, prefix + if (isLast) "     " else "|    ")
        }
    }

    private fun textOf(node: ModuleNode): String {
        val key = "${node.group}:${node.name}"
        val requested = listOfNotNull(node.replaces ?: key, node.requested).joinToString(":")
        val selected =
            when {
                node.selected == null || (node.replaces == null && node.requested == node.selected) -> ""
                node.replaces != null -> " -> $key:${node.selected}"
                else -> " -> ${node.selected}"
            }
        val mark =
            when (node.kind) {
                NodeKind.CONSTRAINT -> " (c)"
                NodeKind.NOT_RESOLVED -> " (n)"
                NodeKind.FAILED -> " FAILED"
                else -> ""
            }
        val body = if (node.kind == NodeKind.PROJECT) "project '${node.name}'" else requested + selected
        return body + mark + if (node.repeated) " (*)" else ""
    }
}
