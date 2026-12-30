package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class FixturesTest {
    /** `GRADLE_VERSION` comes from the wrapper properties. */
    @Test
    fun `were made by the Gradle version of the wrapper`() {
        val wrapper = Properties()
        Files.newBufferedReader(Path.of("gradle/wrapper/gradle-wrapper.properties")).use(wrapper::load)
        val gradleVersion = wrapper.getProperty("distributionUrl").substringAfter("gradle-").substringBefore("-bin.zip")

        assertTrue("output that Gradle $gradleVersion printed" in Fixtures.text("README.md"))
    }

    @Test
    fun `have their command in the README`() {
        val readme = Fixtures.text("README.md")

        val commands =
            mapOf(
                "conflicts" to "dependencies",
                "constraints" to "dependencies",
                "modules" to ":app:dependencies",
            )
        commands.forEach { (project, task) ->
            assertTrue("| `$project` | `gradlew $task" in readme, project)
            assertEquals(1, Regex("> Task .+").findAll(Fixtures.text("$project/report.txt")).count(), project)
        }
    }
}
