package io.github.trysac.gradle_dependency_guard

import java.nio.file.Files
import java.nio.file.Path

/** The files under `src/test/resources/fixtures`. */
internal object Fixtures {
    val root: Path = Path.of("src/test/resources/fixtures")

    fun text(name: String): String = Files.readString(root.resolve(name))

    fun report(project: String): DependencyReport = DependencyReport.parse(text("$project/report.txt"))
}

/** A report with one configuration called `main` and these tree [lines]. */
internal fun reportOf(vararg lines: String): DependencyReport =
    DependencyReport.parse((listOf("main") + lines).joinToString("\n"))

/** The direct dependencies of the configuration [name]. */
internal fun DependencyReport.rootsOf(name: String = "main"): List<ModuleNode> =
    checkNotNull(configuration(name)).dependencies
