package io.github.trysac.gradle_dependency_guard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** An unknown line gives `ReportFormatException` with its number. */
class ReportFormatTest {
    /** In [text], `/` stands for the end of a line. */
    @ParameterizedTest
    @CsvSource(
        delimiter = ';',
        quoteCharacter = '"',
        textBlock = """
        main/+--- com.a:b:1.0/what is this; 3
        what is this; 1
        main/+--- com.a:b:1.0//strange//main2/No dependencies; 4
        main/+--- com.a:b; 2
        main/+--- not a module; 2
        main/+--- com.a:b:1.0 -> ; 2
        main/+--- com.a:b:1.0 (x); 2
        main/|    +--- com.a:b:1.0; 2
        main/+--- com.a:b:1.0/|    |    +--- com.a:c:1.0; 3
        main/|  +--- com.a:b:1.0; 2
        +--- com.a:b:1.0; 1
        No dependencies; 1
        main/No dependencies/+--- com.a:b:1.0; 3
        main/+--- com.a:b:1.0/No dependencies; 3
        main/No dependencies//main/No dependencies; 4
        main; 1
        BUILD SUCCESSFUL in 1s; 1""",
    )
    fun `names the line that it does not know`(
        text: String,
        line: Int,
    ) {
        val error = assertThrows<ReportFormatException> { DependencyReport.parse(text.replace('/', '\n')) }

        assertEquals(line, error.lineNumber)
        assertEquals("line $line: ", error.message?.substring(0, "line $line: ".length))
    }

    @ParameterizedTest
    @CsvSource("'', 1", "'\n\n', 3", "'----------------------------------\nRoot project', 2")
    fun `refuses a report without a configuration`(
        text: String,
        line: Int,
    ) {
        assertEquals(line, assertThrows<ReportFormatException> { DependencyReport.parse(text) }.lineNumber)
    }
}
