package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** Runs the examples of the README. */
class ReadmeTest {
    @field:TempDir
    lateinit var folder: Path

    private fun textOf(file: String): String = Files.readString(Path.of(file)).replace("\r\n", "\n")

    /** The code blocks of [language] in the README. */
    private fun blocks(language: String): List<String> =
        Regex("```$language\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
            .findAll(textOf("README.md"))
            .map { it.groupValues[1] }
            .toList()

    private fun libraryExample() {
        // README start
        val report =
            DependencyReport.parse(
                """
                compileClasspath - Compile classpath for 'main'.
                \--- com.a:b:1.0 -> 1.2
                     \--- com.c:d:2.1
                """.trimIndent(),
            )
        val baseline = Baseline.parse("[compileClasspath]\ncom.a:b:1.1\ncom.c:d:2.1\n")
        val rules = GuardRules.parse("deny=com.c")

        val result = guard(report, baseline, rules)

        result.changes.filterIsInstance<Upgraded>().forEach { println("${it.module} ${it.from} -> ${it.to}") }
        result.violations.forEach { println("${it.rule}: ${it.path.joinToString(" > ")}") }
        // README end
    }

    @Test
    fun `library example prints what the README shows`() {
        val source = textOf("src/test/kotlin/io/github/trysac/gradle_dependency_guard/ReadmeTest.kt")
        val body = source.substringAfter("// README start\n").substringBefore("        // README end")
        val before = System.out
        val printed = ByteArrayOutputStream()
        System.setOut(PrintStream(printed, true))
        try {
            libraryExample()
        } finally {
            System.setOut(before)
        }

        assertEquals(blocks("kotlin").single(), body.trimIndent() + "\n")
        assertEquals(blocks("text").single(), printed.toString().replace("\r\n", "\n"))
    }

    @Test
    fun `command line examples run in their order`() {
        Files.writeString(folder.resolve("guard.properties"), blocks("properties").single())
        Files.writeString(folder.resolve("gradle.lockfile"), Fixtures.text("constraints/gradle.lockfile"))
        val report = Fixtures.text("constraints/report.txt")
        val commands = blocks("sh").flatMap { it.lines() }.mapNotNull { Regex("guard (\\w+ --.+)").find(it) }

        val codes =
            commands.map { command ->
                val words = command.groupValues[1].split(' ')
                val args = words.map { if ('.' in it) "${folder.resolve(it)}" else it }
                val sink = PrintStream(ByteArrayOutputStream())
                words[0] to run(args.toTypedArray(), report.byteInputStream(), sink, sink)
            }

        assertEquals(listOf("update" to 0, "check" to 0, "check" to 0), codes)
    }

    @Test
    fun `rules example is valid`() {
        val rules = GuardRules.parse(blocks("properties").single())

        assertEquals(GuardRules(setOf("commons-logging", "org.example:old-client"), false, 200), rules)
    }
}
