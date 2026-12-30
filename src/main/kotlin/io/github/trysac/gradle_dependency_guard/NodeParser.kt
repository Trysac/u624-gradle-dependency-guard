package io.github.trysac.gradle_dependency_guard

private const val ARROW = " -> "
private const val PROJECT = "project "

/** The version is one word, a range such as `[1.0, 2.0)` or a rich version such as `{strictly 1.0}`. */
private val MODULE = Regex("""([^\s:]*):([^\s:]+)(?::([^\s:{}]+|[\[(\]][^:{}]*[\])\[]|\{.+}))?""")
private val VERSION = Regex("""[^\s:{}]+""")

private val MARKS =
    mapOf(
        " (c)" to NodeKind.CONSTRAINT,
        " (n)" to NodeKind.NOT_RESOLVED,
        " FAILED" to NodeKind.FAILED,
    )

/** One side of an arrow. */
private data class Named(
    val group: String,
    val name: String,
    val version: String?,
    val isProject: Boolean = false,
) {
    val key get() = if (isProject) "$PROJECT$name" else "$group:$name"
}

/** Reads the text of a node, such as `com.a:b:1.0 -> 1.2 (*)`. */
internal fun parseNode(
    text: String,
    number: Int,
): ModuleNode {
    val repeated = text.endsWith(" (*)")
    val unrepeated = text.removeSuffix(" (*)")
    val mark = MARKS.entries.find { unrepeated.endsWith(it.key) }
    val body = unrepeated.removeSuffix(mark?.key.orEmpty())
    val requested = parseNamed(body.substringBefore(ARROW))
    val target = if (ARROW in body) parseTarget(body.substringAfter(ARROW), requested) else requested
    val kind = mark?.value ?: if (target?.isProject == true) NodeKind.PROJECT else NodeKind.MODULE
    val selected = target?.version.takeIf { kind == NodeKind.MODULE || kind == NodeKind.CONSTRAINT }
    val withoutVersion = kind == NodeKind.MODULE && selected == null
    if (requested == null || target == null || withoutVersion) {
        throw ReportFormatException(number, "unknown dependency \"$text\"")
    }
    return ModuleNode(
        group = target.group,
        name = target.name,
        requested = requested.version,
        selected = selected,
        kind = kind,
        repeated = repeated,
        replaces = requested.key.takeIf { it != target.key },
    )
}

private fun parseNamed(text: String): Named? {
    if (text.startsWith(PROJECT)) {
        val path = text.removePrefix(PROJECT).removeSurrounding("'")
        return Named("", path, null, isProject = true).takeIf { path.isNotBlank() }
    }
    return MODULE.matchEntire(text)?.destructured?.let { (group, name, version) ->
        Named(group, name, version.ifEmpty { null })
    }
}

/** What follows an arrow: only a version, another module or a project. */
private fun parseTarget(
    text: String,
    requested: Named?,
): Named? = if (VERSION.matches(text)) requested?.copy(version = text) else parseNamed(text)
