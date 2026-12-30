package io.github.trysac.gradle_dependency_guard

import java.nio.file.Files
import java.nio.file.Path

private val LOCKED = Regex("""([^\s:=]*):([^\s:=]+):([^\s:=]+)=([^\s=]+)""")
private const val EMPTY = "empty="

/** Reads the `gradle.lockfile` of a project. */
public object LockfileReader {
    /**
     * Reads the lockfile at [path]. A lockfile has no tree, so every module is a direct dependency of its
     * configuration.
     *
     * @throws ReportFormatException when a line is not part of a lockfile
     * @throws java.io.IOException when the file cannot be read
     */
    public fun read(path: Path): DependencyReport = parse(Files.readString(path))

    /**
     * Reads the text of a lockfile.
     *
     * @throws ReportFormatException when a line is not part of a lockfile
     */
    public fun parse(text: String): DependencyReport {
        val configurations = LinkedHashMap<String, MutableList<ModuleNode>>()
        val lines = linesOf(text)
        lines.forEachIndexed { index, line ->
            when {
                line.isBlank() || line.startsWith("#") -> {}

                line.startsWith(EMPTY) -> {
                    namesIn(line.removePrefix(EMPTY)).forEach { configurations.getOrPut(it) { mutableListOf() } }
                }

                else -> {
                    if (!LOCKED.matches(line)) {
                        throw ReportFormatException(index + 1, "unknown lockfile line \"$line\"")
                    }
                    val (group, name, version) = line.substringBefore('=').split(':')
                    val node = ModuleNode(group, name, version, version)
                    namesIn(
                        line.substringAfter('='),
                    ).forEach { configurations.getOrPut(it) { mutableListOf() } += node }
                }
            }
        }
        if (configurations.isEmpty()) throw ReportFormatException(lines.size, "the lockfile has no configuration")
        return DependencyReport(configurations.map { (name, nodes) -> DependencyConfiguration(name, nodes) })
    }

    private fun namesIn(list: String): List<String> = list.split(',').filter { it.isNotBlank() }
}
