package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DependencyReportTest {
    private fun module(
        coordinates: String,
        vararg children: ModuleNode,
        requested: String? = coordinates.substringAfterLast(':'),
    ): ModuleNode {
        val (group, name, version) = coordinates.split(':')
        return ModuleNode(group, name, requested, version, children.toList())
    }

    /** `DependencyReport.parse(text)` reads the output of `gradle dependencies` into `group:name:version` nodes. */
    @Test
    fun `reads the tree of each configuration of a real report`() {
        val report = Fixtures.report("conflicts")

        val names = report.configurations.map { it.name }
        assertTrue(names.containsAll(listOf("annotationProcessor", "compileClasspath", "implementation")))
        assertEquals(names.distinct(), names)
        assertEquals(emptyList<ModuleNode>(), report.rootsOf("annotationProcessor"))
        val slf4j = "org.slf4j:slf4j-api:1.7.36"
        assertEquals(
            listOf(
                module("org.apache.commons:commons-text:1.10.0", module("org.apache.commons:commons-lang3:3.12.0")),
                module("org.apache.commons:commons-lang3:3.12.0", requested = "3.9"),
                module(
                    "ch.qos.logback:logback-classic:1.2.11",
                    module("ch.qos.logback:logback-core:1.2.11"),
                    module(slf4j, requested = "1.7.32"),
                ),
                module(slf4j, requested = "1.7.30"),
                module("org.slf4j:jul-to-slf4j:1.7.36", module(slf4j), requested = "1.7.+"),
            ),
            report.rootsOf("runtimeClasspath"),
        )
    }

    @Test
    fun `tells declared configurations from resolvable ones`() {
        val report = Fixtures.report("conflicts")

        assertEquals(false, report.configuration("implementation")?.resolvable)
        assertEquals(true, report.configuration("runtimeClasspath")?.resolvable)
        assertNull(report.configuration("missing"))
    }

    @Test
    fun `reads the requested and the selected version`() {
        val node = reportOf("""\--- com.a:b:1.0 -> 1.2""").rootsOf().single()

        assertEquals("1.0", node.requested)
        assertEquals("1.2", node.selected)
        assertEquals("com.a:b:1.2", node.coordinates)
    }

    @Test
    fun `reads a dependency without a requested version and a strict range`() {
        val roots = Fixtures.report("constraints").rootsOf("runtimeClasspath")

        val databind = roots.first { it.name == "jackson-databind" }
        assertNull(databind.requested)
        assertEquals("2.15.2", databind.selected)
        val gson = roots.first { it.name == "gson" }
        assertEquals("{strictly [2.8, 2.9[}", gson.requested)
        assertEquals("2.8.9", gson.selected)
    }

    @Test
    fun `reads a range with a space`() {
        val (range, failed) = reportOf("+--- com.a:b:[2.8, 2.9[ -> 2.8.9", "\\--- com.a:c:(1.0, 2.0] FAILED").rootsOf()

        assertEquals("[2.8, 2.9[" to "2.8.9", range.requested to range.selected)
        assertEquals("(1.0, 2.0]" to NodeKind.FAILED, failed.requested to failed.kind)
    }

    /** The marks `(*)`, `(c)` and `(n)`. */
    @Test
    fun `understands the marks`() {
        val (repeated, constraint, declared) =
            reportOf("+--- com.a:a:1.0 (*)", "+--- com.a:b:1.0 -> 1.1 (c)", """\--- com.a:c:1.0 (n)""").rootsOf()

        assertTrue(repeated.repeated)
        assertEquals(NodeKind.MODULE, repeated.kind)
        assertEquals(NodeKind.CONSTRAINT, constraint.kind)
        assertEquals("1.1", constraint.selected)
        assertFalse(constraint.repeated)
        assertEquals(NodeKind.NOT_RESOLVED, declared.kind)
        assertEquals("1.0", declared.requested)
        assertNull(declared.selected)
    }

    @Test
    fun `reads projects, substitutions and failures of a real report`() {
        val report = Fixtures.report("modules")

        val (lib, client, missing) = report.rootsOf("runtimeClasspath")
        assertEquals(NodeKind.PROJECT, lib.kind)
        assertEquals("project :lib", lib.coordinates)
        assertEquals("org.slf4j:slf4j-api:1.7.36", lib.children.single().coordinates)
        val logging = client.children[1]
        assertEquals("org.slf4j:jcl-over-slf4j:1.7.36", logging.coordinates)
        assertEquals("commons-logging:commons-logging", logging.replaces)
        assertEquals("1.2", logging.requested)
        assertEquals(NodeKind.FAILED, missing.kind)
        assertNull(missing.selected)
        assertTrue("runtimeClasspath: io.github.trysac:does-not-exist:1.0" in report.failures())
        assertEquals(emptyList<String>(), Fixtures.report("conflicts").failures())
    }

    @Test
    fun `reads a module that a project replaces`() {
        val node = reportOf("""\--- com.a:b:1.0 -> project ':b'""").rootsOf().single()

        assertEquals(NodeKind.PROJECT, node.kind)
        assertEquals("project :b", node.coordinates)
        assertEquals("com.a:b", node.replaces)
    }

    @Test
    fun `accepts Windows line ends and a byte order mark`() {
        val text = Fixtures.text("conflicts/report.txt")

        assertEquals(DependencyReport.parse(text), DependencyReport.parse("\uFEFF" + text.replace("\n", "\r\n")))
    }
}
