package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LockfileReaderTest {
    private val lockfile = Fixtures.root.resolve("constraints/gradle.lockfile")

    /** `LockfileReader.read(path)` gives the same model from a `gradle.lockfile`, without paths. */
    @Test
    fun `gives the same modules as the report of the same run`() {
        val fromLockfile = LockfileReader.read(lockfile)
        val fromReport = Baseline.of(Fixtures.report("constraints")).modules

        val locked = Baseline.of(fromLockfile).modules
        assertEquals(fromReport.filterKeys { it in locked }, locked)
        assertEquals(
            emptySet<String>(),
            fromReport
                .filterKeys { it !in locked }
                .values
                .flatten()
                .toSet(),
        )
        assertTrue(fromLockfile.configurations.flatMap { it.dependencies }.all { it.children.isEmpty() })
    }

    @Test
    fun `has paths with only the module`() {
        val result = guard(LockfileReader.read(lockfile), Baseline.parse("[runtimeClasspath]\n"))

        val gson = result.changes.first { it.configuration == "runtimeClasspath" && it.module.endsWith(":gson") }
        assertEquals(listOf("com.google.code.gson:gson:2.8.9"), gson.path)
    }

    @Test
    fun `reads configurations without modules`() {
        val report = LockfileReader.parse("empty=a,b\n")

        assertEquals(mapOf("a" to emptySet<String>(), "b" to emptySet()), Baseline.of(report).modules)
    }

    @Test
    fun `refuses lines that are not part of a lockfile`() {
        val unknown = assertThrows<ReportFormatException> { LockfileReader.parse("# comment\ncom.a:b=main\n") }

        assertEquals("line 2: unknown lockfile line \"com.a:b=main\"", unknown.message)
        assertThrows<ReportFormatException> { LockfileReader.parse("# only a comment\n") }
    }
}
