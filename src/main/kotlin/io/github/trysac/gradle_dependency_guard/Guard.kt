package io.github.trysac.gradle_dependency_guard

private val SNAPSHOT = Regex(""".*(?:^|[.\-])SNAPSHOT|.+-\d{8}\.\d{6}-\d+""", RegexOption.IGNORE_CASE)

/**
 * Compares the modules of [report] with [baseline] and checks [rules].
 *
 * Only resolvable configurations take part. A configuration that only one side has counts as empty on the other side.
 * Dependencies that Gradle could not resolve have no version to compare: see [DependencyReport.failures].
 */
public fun guard(
    report: DependencyReport,
    baseline: Baseline,
    rules: GuardRules = GuardRules(),
): GuardResult {
    val current = Baseline.of(report).modules
    val paths = report.configurations.associate { it.name to shortestPaths(it) }
    val names = (current.keys + baseline.modules.keys).sorted()
    val changes =
        names.flatMap { name ->
            changesIn(name, baseline.modules[name].orEmpty(), current[name].orEmpty(), paths[name].orEmpty())
        }
    val violations =
        current.keys.sorted().flatMap { name ->
            violationsIn(name, current.getValue(name).sorted(), paths.getValue(name), rules)
        }
    return GuardResult(changes, violations)
}

/**
 * The shortest chain to each module. Gradle prints the dependencies of a module only once, so the search joins all the
 * places where the module appears.
 */
private fun shortestPaths(configuration: DependencyConfiguration): Map<String, List<String>> {
    val children =
        allNodes(configuration)
            .filter { it.kind != NodeKind.CONSTRAINT }
            .groupBy({ it.coordinates }, { it.children })
            .mapValues { (_, lists) -> lists.flatten() }
    val paths = LinkedHashMap<String, List<String>>()
    val waiting = ArrayDeque(configuration.dependencies.map { it to emptyList<String>() })
    while (waiting.isNotEmpty()) {
        val (node, parents) = waiting.removeFirst()
        if (node.kind == NodeKind.CONSTRAINT || node.coordinates in paths) continue
        val path = parents + node.coordinates
        paths[node.coordinates] = path
        children.getValue(node.coordinates).forEach { waiting += it to path }
    }
    return paths
}

private fun changesIn(
    configuration: String,
    before: Set<String>,
    after: Set<String>,
    paths: Map<String, List<String>>,
): List<DependencyChange> {
    val old = versionsByModule(before - after)
    val new = versionsByModule(after - before)
    return (old.keys + new.keys).sorted().flatMap { module ->
        val from = old[module].orEmpty()
        val to = new[module].orEmpty()
        val single = from.singleOrNull()?.let { a -> to.singleOrNull()?.let { b -> a to b } }
        val order = single?.let { (a, b) -> GradleVersionComparator.compare(a, b) } ?: 0
        val pathTo = { version: String -> paths["$module:$version"] ?: listOf("$module:$version") }
        when {
            order < 0 -> {
                listOf(Upgraded(configuration, module, from[0], to[0], pathTo(to[0])))
            }

            order > 0 -> {
                listOf(Downgraded(configuration, module, from[0], to[0], pathTo(to[0])))
            }

            else -> {
                from.map { Removed(configuration, module, it, listOf("$module:$it")) } +
                    to.map { Added(configuration, module, it, pathTo(it)) }
            }
        }
    }
}

private fun versionsByModule(coordinates: Set<String>): Map<String, List<String>> =
    coordinates.sorted().groupBy({ it.substringBeforeLast(':') }, { it.substringAfterLast(':') })

private fun violationsIn(
    configuration: String,
    modules: List<String>,
    paths: Map<String, List<String>>,
    rules: GuardRules,
): List<GuardViolation> {
    val broken = { rule: String, module: String ->
        GuardViolation(rule, configuration, module, paths.getValue(module))
    }
    val denied = modules.filter { it.substringBefore(':') in rules.deny || it.substringBeforeLast(':') in rules.deny }
    val snapshots = modules.filter { !rules.allowSnapshots && SNAPSHOT.matches(it.substringAfterLast(':')) }
    val excess =
        rules.maxModules?.takeIf { modules.size > it }?.let {
            GuardViolation("max-modules", configuration, "${modules.size} modules, the limit is $it", emptyList())
        }
    return denied.map { broken("deny", it) } + snapshots.map { broken("allow-snapshots", it) } + listOfNotNull(excess)
}
