package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** The rules of `guard.properties`: `deny`, `allow-snapshots=false` and `max-modules`. */
class GuardRulesTest {
    private val report =
        reportOf(
            "+--- com.a:a:1.0",
            """|    \--- com.b:b:1.0-SNAPSHOT""",
            """\--- com.b:c:1.0-20261230.101112-7""",
        )

    private fun violations(rules: String): List<GuardViolation> {
        val result = guard(report, Baseline.of(report), GuardRules.parse(rules))
        assertEquals(result.violations.isEmpty(), result.isClean)
        return result.violations
    }

    @Test
    fun `denies a module or a group`() {
        val b = GuardViolation("deny", "main", "com.b:b:1.0-SNAPSHOT", listOf("com.a:a:1.0", "com.b:b:1.0-SNAPSHOT"))
        val c = GuardViolation("deny", "main", "com.b:c:1.0-20261230.101112-7", listOf("com.b:c:1.0-20261230.101112-7"))

        assertEquals(listOf(b), violations("deny=com.b:b"))
        assertEquals(listOf(b, c), violations("deny = org.other , com.b"))
        assertEquals(emptyList<GuardViolation>(), violations("deny=com,com.b:bb"))
    }

    @Test
    fun `refuses snapshots`() {
        val found = violations("allow-snapshots=false")

        assertEquals(listOf("allow-snapshots"), found.map { it.rule }.distinct())
        assertEquals(listOf("com.b:b:1.0-SNAPSHOT", "com.b:c:1.0-20261230.101112-7"), found.map { it.detail })
        assertTrue(violations("allow-snapshots=true").isEmpty())
    }

    @Test
    fun `limits the number of modules`() {
        assertEquals(
            listOf(GuardViolation("max-modules", "main", "3 modules, the limit is 2", emptyList())),
            violations("max-modules=2"),
        )
        assertTrue(violations("max-modules=3").isEmpty())
    }

    @Test
    fun `sets no rule without keys`() {
        assertEquals(GuardRules(), GuardRules.parse("# nothing\n"))
    }

    @ParameterizedTest
    @ValueSource(
        strings = ["deny=", "deny=a:b:1.0", "allow-snapshots=no", "max-modules=-1", "max-modules=many", "denied=a"],
    )
    fun `refuses what it does not understand`(text: String) {
        val error = assertThrows<IllegalArgumentException> { GuardRules.parse(text) }

        assertTrue(text.substringBefore('=') in error.message.orEmpty())
    }
}
