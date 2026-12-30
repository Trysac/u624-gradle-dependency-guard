package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.math.sign

class GradleVersionComparatorTest {
    @ParameterizedTest
    @CsvSource(
        "1.0-rc-1, 1.0",
        "1.9, 1.10",
        "1.0, 1.0.1",
        "1.0-alpha, 1.0",
        "1.0-alpha, 1.0-beta",
        "1.0-dev, 1.0-alpha",
        "1.0-zeta, 1.0-rc",
        "1.0-rc, 1.0-snapshot",
        "1.0-snapshot, 1.0-final",
        "1.0-final, 1.0-ga",
        "1.0-ga, 1.0-release",
        "1.0-release, 1.0-sp",
        "1.0-sp, 1.0",
        "1.0-RC, 1.0-SNAPSHOT",
        "1.0-Beta, 1.0-alpha",
        "1.a, 1.1",
        "1.0rc1, 1.0rc2",
        "1..1, 1.0.1",
    )
    fun `puts the lower version first`(
        lower: String,
        higher: String,
    ) {
        assertEquals(-1, GradleVersionComparator.compare(lower, higher).sign)
        assertEquals(1, GradleVersionComparator.compare(higher, lower).sign)
    }

    @ParameterizedTest
    @CsvSource("1.0, 1-0", "1.0, 1_0", "1.0, 1+0", "1.0, 1.00", "1.0rc1, 1.0-rc-1", "1.0-RC1, 1.0-rc2")
    fun `takes these versions as equal`(
        a: String,
        b: String,
    ) {
        assertEquals(0, GradleVersionComparator.compare(a, b))
        assertEquals(0, GradleVersionComparator.compare(b, a))
    }
}
