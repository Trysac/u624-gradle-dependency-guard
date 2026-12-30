package io.github.trysac.gradle_dependency_guard

/** The line of the output for [change]. */
internal fun describe(change: DependencyChange): String {
    val text =
        when (change) {
            is Added -> "added ${change.module}:${change.version}"
            is Removed -> "removed ${change.module}:${change.version}"
            is Upgraded -> "upgraded ${change.module} ${change.from} -> ${change.to}"
            is Downgraded -> "downgraded ${change.module} ${change.from} -> ${change.to}"
        }
    return "${change.configuration}: $text${chain(change.path)}"
}

/** The line of the output for [violation]. */
internal fun describe(violation: GuardViolation): String =
    "${violation.configuration}: rule ${violation.rule} broken by ${violation.detail}${chain(violation.path)}"

private fun chain(path: List<String>): String = if (path.size > 1) " (${path.joinToString(" > ")})" else ""
