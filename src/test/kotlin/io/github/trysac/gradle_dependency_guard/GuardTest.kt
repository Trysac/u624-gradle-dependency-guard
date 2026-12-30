package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GuardTest {
    private fun changes(
        report: DependencyReport,
        vararg modules: String,
    ): List<DependencyChange> = guard(report, Baseline(mapOf("main" to modules.toSet()))).changes

    /** `guard(report, baseline)` returns `Added`, `Removed`, `Upgraded` and `Downgraded`, each with its `path`. */
    @Test
    fun `explains each kind of change`() {
        val report =
            reportOf(
                "+--- com.a:a:1.0",
                "|    +--- com.b:b:1.10",
                """|    \--- com.c:c:1.0-rc-1""",
                """\--- com.d:d:1.0""",
            )

        assertEquals(
            listOf(
                Upgraded("main", "com.b:b", "1.9", "1.10", listOf("com.a:a:1.0", "com.b:b:1.10")),
                Downgraded("main", "com.c:c", "1.0", "1.0-rc-1", listOf("com.a:a:1.0", "com.c:c:1.0-rc-1")),
                Added("main", "com.d:d", "1.0", listOf("com.d:d:1.0")),
                Removed("main", "com.e:e", "1.0", listOf("com.e:e:1.0")),
            ),
            changes(report, "com.a:a:1.0", "com.b:b:1.9", "com.c:c:1.0", "com.e:e:1.0"),
        )
    }

    @Test
    fun `finds the shortest path`() {
        val report =
            reportOf(
                "+--- com.a:a:1.0",
                """|    \--- com.b:b:1.0""",
                """|         \--- com.x:x:1.0""",
                """\--- com.c:c:1.0""",
                """     \--- com.x:x:1.0""",
            )

        val change = changes(report, "com.a:a:1.0", "com.b:b:1.0", "com.c:c:1.0").single()
        assertEquals(listOf("com.c:c:1.0", "com.x:x:1.0"), change.path)
    }

    @Test
    fun `follows a repeated node to its dependencies`() {
        val report =
            reportOf(
                "+--- com.a:a:1.0",
                """|    \--- com.b:b:1.0""",
                """|         \--- com.c:c:1.0""",
                """|              \--- com.x:x:1.0""",
                """\--- com.c:c:1.0 (*)""",
            )

        val change = changes(report, "com.a:a:1.0", "com.b:b:1.0", "com.c:c:1.0").single()
        assertEquals(listOf("com.c:c:1.0", "com.x:x:1.0"), change.path)
    }

    @Test
    fun `goes through projects and never through constraints`() {
        val report =
            reportOf("+--- com.x:x:1.0 (c)", """\--- project ':lib'""", """     \--- com.x:x:1.0""")

        assertEquals(listOf("project :lib", "com.x:x:1.0"), changes(report).single().path)
    }

    @Test
    fun `reports several versions of one module one by one`() {
        val report = reportOf("+--- com.a:a:1.0", """\--- com.a:a:2.0""")

        assertEquals(
            listOf(
                Removed("main", "com.a:a", "3.0", listOf("com.a:a:3.0")),
                Added("main", "com.a:a", "1.0", listOf("com.a:a:1.0")),
                Added("main", "com.a:a", "2.0", listOf("com.a:a:2.0")),
            ),
            changes(report, "com.a:a:3.0"),
        )
    }

    @Test
    fun `compares every configuration of both sides`() {
        val result = guard(reportOf("""\--- com.a:a:1.0"""), Baseline.parse("[other]\ncom.a:a:1.0\n"))

        assertEquals(
            listOf(
                Added("main", "com.a:a", "1.0", listOf("com.a:a:1.0")),
                Removed("other", "com.a:a", "1.0", listOf("com.a:a:1.0")),
            ),
            result.changes,
        )
    }

    @Test
    fun `finds nothing between a report and its own baseline`() {
        val report = Fixtures.report("conflicts")

        assertTrue(guard(report, Baseline.of(report)).isClean)
    }
}
