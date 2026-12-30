package io.github.trysac.gradle_dependency_guard

/** What a line of a dependency tree stands for. */
public enum class NodeKind {
    /** A module with a selected version. */
    MODULE,

    /** A project of the same build, such as `project ':lib'`. It has no version. */
    PROJECT,

    /** A dependency constraint, marked `(c)`. The module that it affects is elsewhere in the tree. */
    CONSTRAINT,

    /** A dependency that was only declared, marked `(n)`. It has no selected version. */
    NOT_RESOLVED,

    /** A dependency that Gradle could not resolve, marked `FAILED`. It has no selected version. */
    FAILED,
}

/**
 * One node of a dependency tree.
 *
 * @property group the group of the selected module; empty for a project
 * @property name the name of the selected module, or the path of a project
 * @property requested the version as the build asks for it, such as `1.0`, `1.7.+` or `{strictly [2.8, 2.9[}`;
 *   `null` when the build gives no version
 * @property selected the version that Gradle selected; `null` for a node without one
 * @property children the dependencies of this node, in the order of the report
 * @property kind what the node stands for
 * @property repeated whether the node has the mark `(*)`: its dependencies are printed at another place of the tree
 * @property replaces the requested `group:name` when Gradle selected another module or a project in its place
 */
public data class ModuleNode(
    public val group: String,
    public val name: String,
    public val requested: String?,
    public val selected: String?,
    public val children: List<ModuleNode> = emptyList(),
    public val kind: NodeKind = NodeKind.MODULE,
    public val repeated: Boolean = false,
    public val replaces: String? = null,
) {
    /** The name of the node in a path: `group:name:version`, or `project :path` for a project. */
    public val coordinates: String
        get() =
            when (kind) {
                NodeKind.PROJECT -> "project $name"
                else -> listOfNotNull(group, name, selected ?: requested).joinToString(":")
            }
}
