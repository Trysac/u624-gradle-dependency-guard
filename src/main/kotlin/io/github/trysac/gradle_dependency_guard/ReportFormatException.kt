package io.github.trysac.gradle_dependency_guard

/**
 * A line of a dependency report, a lockfile or a baseline does not have the expected format.
 *
 * @property lineNumber the number of the line, counted from 1
 * @param detail what is wrong with the line
 */
public class ReportFormatException(
    public val lineNumber: Int,
    detail: String,
) : IllegalArgumentException("line $lineNumber: $detail")
