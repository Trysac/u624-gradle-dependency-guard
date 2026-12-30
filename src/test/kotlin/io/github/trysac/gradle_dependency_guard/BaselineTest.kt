package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BaselineTest {
    /** `Baseline.write(report)`: one sorted `group:name:version` per line, and lines that end with `\n`. */
    @Test
    fun `writes sorted modules for each resolvable configuration`() {
        val report =
            DependencyReport.parse(
                """
                test - Second.
                +--- com.b:b:1.0
                |    \--- com.a:a:1.0 -> 2.0
                +--- com.b:b:1.0 (*)
                +--- project ':lib'
                \--- com.c:c:3.0 (c)

                declared (n)
                \--- com.b:b:1.0 (n)

                empty
                No dependencies
                """.trimIndent(),
            )

        assertEquals(
            "# Reviewed dependencies. Written by gradle-dependency-guard.\n" +
                "\n[empty]\n" +
                "\n[test]\ncom.a:a:2.0\ncom.b:b:1.0\n",
            Baseline.write(report),
        )
    }

    @Test
    fun `has the same line ends on every system`() {
        val separator = System.lineSeparator()
        try {
            System.setProperty("line.separator", "\r\n")
            assertFalse('\r' in Baseline.write(Fixtures.report("conflicts")))
        } finally {
            System.setProperty("line.separator", separator)
        }
    }

    @Test
    fun `reads what it writes`() {
        listOf("conflicts", "constraints", "modules").map(Fixtures::report).forEach { report ->
            assertEquals(Baseline.of(report), Baseline.parse(Baseline.write(report)))
        }
    }

    @Test
    fun `refuses lines that are not part of a baseline`() {
        val unknown = assertThrows<ReportFormatException> { Baseline.parse("[main]\r\ncom.a:b:1.0\r\ncom.a:b\r\n") }
        val outside = assertThrows<ReportFormatException> { Baseline.parse("# comment\ncom.a:b:1.0\n") }

        assertEquals("line 3: unknown baseline line \"com.a:b\"", unknown.message)
        assertEquals(2, outside.lineNumber)
    }
}
