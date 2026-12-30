package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** `run(arrayOf("check", "--baseline", file), in, out, err)`. */
class CliTest {
    @field:TempDir
    lateinit var folder: Path

    private data class Outcome(
        val code: Int,
        val out: String,
        val err: String,
    )

    private fun execute(
        vararg args: String,
        input: String = "",
    ): Outcome {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = run(arrayOf(*args), input.byteInputStream(), PrintStream(out), PrintStream(err))
        return Outcome(code, out.toString().replace("\r\n", "\n"), err.toString().replace("\r\n", "\n"))
    }

    private fun file(
        name: String,
        text: String,
    ): String = Files.writeString(folder.resolve(name), text).toString()

    @Test
    fun `update writes the baseline and check then returns 0`() {
        val report = Fixtures.text("conflicts/report.txt")
        val baseline = folder.resolve("baseline.txt").toString()

        assertEquals(Outcome(0, "wrote $baseline\n", ""), execute("update", "--baseline", baseline, input = report))
        assertEquals(Baseline.write(DependencyReport.parse(report)), Files.readString(Path.of(baseline)))
        assertEquals(
            Outcome(0, "0 changes, 0 violations\n", ""),
            execute("check", "--baseline", baseline, input = report),
        )
    }

    @Test
    fun `check returns 1 with changes`() {
        val baseline = file("baseline.txt", "[main]\ncom.a:a:1.0\ncom.b:b:1.0\ncom.c:c:2.0\ncom.d:d:1.0\n")
        val report = "main\n+--- com.a:a:1.0\n|    \\--- com.b:b:1.1\n+--- com.c:c:1.0\n\\--- com.e:e:1.0\n"

        val expected =
            """
            main: upgraded com.b:b 1.0 -> 1.1 (com.a:a:1.0 > com.b:b:1.1)
            main: downgraded com.c:c 2.0 -> 1.0
            main: removed com.d:d:1.0
            main: added com.e:e:1.0
            4 changes, 0 violations

            """.trimIndent()
        assertEquals(Outcome(1, expected, ""), execute("check", "--baseline", baseline, input = report))
    }

    @Test
    fun `check returns 1 with violations only`() {
        val baseline = file("baseline.txt", "[main]\ncom.a:a:1.0\n")
        val rules = file("guard.properties", "deny=com.a\nmax-modules=0\n")

        val expected =
            """
            main: rule deny broken by com.a:a:1.0
            main: rule max-modules broken by 1 modules, the limit is 0
            0 changes, 2 violations

            """.trimIndent()
        val outcome =
            execute("check", "--baseline", baseline, "--rules", rules, input = "main\n\\--- com.a:a:1.0\n")
        assertEquals(Outcome(1, expected, ""), outcome)
    }

    @Test
    fun `reads a lockfile in place of the input`() {
        val lockfile = file("gradle.lockfile", "com.a:a:1.0=main\nempty=\n")
        val baseline = folder.resolve("baseline.txt").toString()

        assertEquals(0, execute("update", "--baseline", baseline, "--lockfile", lockfile).code)
        assertEquals(0, execute("check", "--lockfile", lockfile, "--baseline", baseline).code)
        assertTrue("[main]\ncom.a:a:1.0\n" in Files.readString(Path.of(baseline)))
    }

    @Test
    fun `returns 2 for bad input`() {
        val good = file("baseline.txt", "[main]\n")
        val bad = file("bad.txt", "what\n")
        val rules = file("guard.properties", "max-modules=x\n")
        val report = "main\nNo dependencies\n"
        val missing = folder.resolve("missing.txt").toString()
        val cases =
            mapOf(
                execute() to "Usage:",
                execute("clean") to "Usage:",
                execute("check", input = report) to "error: --baseline FILE is missing",
                execute("update", input = report) to "error: --baseline FILE is missing",
                execute("check", "--baseline") to "error: --baseline needs a file",
                execute("check", "--base", good) to "error: unknown option \"--base\"",
                execute("check", "--baseline", good, "--baseline", good) to "error: --baseline is given twice",
                execute("check", "--baseline", missing, input = report) to "error: cannot use the file: ",
                execute("check", "--baseline", bad, input = report) to "error: $bad: line 1: ",
                execute("check", "--baseline", good, "--rules", rules, input = report) to "error: $rules: max-modules",
                execute("check", "--baseline", good, input = "main\nwhat\n") to "error: report: line 2: ",
                execute("check", "--baseline", good) to "error: report: line 1: ",
            )

        cases.forEach { (outcome, message) ->
            assertEquals(2, outcome.code, message)
            assertEquals("", outcome.out, message)
            assertTrue(outcome.err.startsWith(message), outcome.err)
        }
    }

    @Test
    fun `returns 2 and keeps the baseline when Gradle could not resolve a module`() {
        val baseline = file("baseline.txt", "[main]\n")

        val outcome = execute("update", "--baseline", baseline, input = Fixtures.text("modules/report.txt"))

        assertEquals(2, outcome.code)
        assertTrue("runtimeClasspath: io.github.trysac:does-not-exist:1.0" in outcome.err)
        assertEquals("[main]\n", Files.readString(Path.of(baseline)))
    }

    @Test
    fun `prints its usage`() {
        val outcome = execute("--help")

        assertEquals(0, outcome.code)
        assertTrue(outcome.out.startsWith("Usage:"))
    }

    @Test
    fun `main ends the process with the exit code of run`() {
        val report = file("report.txt", "main\n\\--- com.a:a:1.0\n")
        val baseline = file("baseline.txt", "[main]\n")
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val mainClass = "io.github.trysac.gradle_dependency_guard.MainKt"
        val classPath = System.getProperty("java.class.path")

        val process =
            ProcessBuilder(java, "-cp", classPath, mainClass, "check", "--baseline", baseline)
                .redirectInput(Path.of(report).toFile())
                .redirectErrorStream(true)
                .start()
        val output = process.inputReader().readText().replace("\r\n", "\n")

        assertEquals(1, process.waitFor())
        assertEquals("main: added com.a:a:1.0\n1 changes, 0 violations\n", output)
    }
}
