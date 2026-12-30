package io.github.trysac.gradle_dependency_guard

import java.io.StringReader
import java.util.Properties

private const val DENY = "deny"
private const val ALLOW_SNAPSHOTS = "allow-snapshots"
private const val MAX_MODULES = "max-modules"
private val DENIED = Regex("""[^\s:]+(?::[^\s:]+)?""")

/**
 * The rules of a `guard.properties` file.
 *
 * @property deny the modules (`group:name`) and groups (`group`) that a build must not use
 * @property allowSnapshots whether a build may use snapshot versions
 * @property maxModules the highest number of modules in one configuration, or `null` for no limit
 */
public data class GuardRules(
    public val deny: Set<String> = emptySet(),
    public val allowSnapshots: Boolean = true,
    public val maxModules: Int? = null,
) {
    /** Reads rules. */
    public companion object {
        /**
         * Reads the text of a `guard.properties` file with the keys `deny` (a list with commas), `allow-snapshots`
         * and `max-modules`. A key that is missing sets no rule.
         *
         * @throws IllegalArgumentException when a key is unknown or a value is not valid
         */
        public fun parse(text: String): GuardRules {
            val properties = Properties().apply { load(StringReader(text.removePrefix("\uFEFF"))) }
            val values = properties.entries.associate { (key, value) -> "$key" to "$value".trim() }
            val unknown = values.keys - setOf(DENY, ALLOW_SNAPSHOTS, MAX_MODULES)
            require(unknown.isEmpty()) { "unknown rules: ${unknown.sorted().joinToString()}" }
            return GuardRules(
                deny = values[DENY]?.let(::parseDenied).orEmpty(),
                allowSnapshots = values[ALLOW_SNAPSHOTS]?.let(::parseBoolean) ?: true,
                maxModules = values[MAX_MODULES]?.let(::parseLimit),
            )
        }

        private fun parseDenied(value: String): Set<String> {
            val entries = value.split(',').map { it.trim() }
            entries.forEach { require(DENIED.matches(it)) { "$DENY: \"$it\" is neither a group nor group:name" } }
            return entries.toSet()
        }

        private fun parseBoolean(value: String): Boolean =
            requireNotNull(value.toBooleanStrictOrNull()) { "$ALLOW_SNAPSHOTS: \"$value\" is neither true nor false" }

        private fun parseLimit(value: String): Int =
            requireNotNull(value.toIntOrNull()?.takeIf { it >= 0 }) { "$MAX_MODULES: \"$value\" is not a limit" }
    }
}
