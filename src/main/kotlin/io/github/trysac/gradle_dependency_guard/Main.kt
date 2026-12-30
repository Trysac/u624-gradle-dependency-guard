package io.github.trysac.gradle_dependency_guard

import java.io.IOException
import java.io.InputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

private const val CLEAN = 0
private const val CHANGED = 1
private const val BAD_INPUT = 2

private const val USAGE = """Usage:
  check  --baseline FILE [--rules FILE] [--lockfile FILE]
  update --baseline FILE [--lockfile FILE]

Reads the output of "gradle -q dependencies" from the standard input, or a gradle.lockfile with --lockfile.
Exit codes: 0 no changes, 1 changes or violations, 2 bad input."""

/** Starts the command line. See [run]. */
public fun main(args: Array<String>) {
    exitProcess(run(args, System.`in`, System.out, System.err))
}

/**
 * Runs the command line without ending the process.
 *
 * `check` compares a report with a baseline and `update` writes the baseline.
 *
 * @param args the command and its options
 * @param input the report, read only when there is no `--lockfile`
 * @param out receives the result
 * @param err receives the reason of an exit code 2
 * @return 0 without changes, 1 with changes or violations, and 2 for bad input
 */
public fun run(
    args: Array<String>,
    input: InputStream,
    out: PrintStream,
    err: PrintStream,
): Int =
    try {
        when (args.firstOrNull()) {
            "check" -> check(optionsOf(args, setOf("--baseline", "--rules", "--lockfile")), input, out)
            "update" -> update(optionsOf(args, setOf("--baseline", "--lockfile")), input, out)
            "--help" -> CLEAN.also { out.println(USAGE) }
            else -> BAD_INPUT.also { err.println(USAGE) }
        }
    } catch (e: IllegalArgumentException) {
        BAD_INPUT.also { err.println("error: ${e.message}") }
    } catch (e: IOException) {
        BAD_INPUT.also { err.println("error: cannot use the file: $e") }
    }

private fun check(
    options: Map<String, String>,
    input: InputStream,
    out: PrintStream,
): Int {
    val baseline = within(options, "--baseline", Baseline::parse) ?: missingBaseline()
    val rules = within(options, "--rules", GuardRules::parse) ?: GuardRules()
    val result = guard(reportFrom(options, input), baseline, rules)
    result.changes.forEach { out.println(describe(it)) }
    result.violations.forEach { out.println(describe(it)) }
    out.println("${result.changes.size} changes, ${result.violations.size} violations")
    return if (result.isClean) CLEAN else CHANGED
}

private fun update(
    options: Map<String, String>,
    input: InputStream,
    out: PrintStream,
): Int {
    val target = options["--baseline"] ?: missingBaseline()
    val text = Baseline.write(reportFrom(options, input))
    Files.writeString(Path.of(target), text)
    out.println("wrote $target")
    return CLEAN
}

private fun missingBaseline(): Nothing = throw IllegalArgumentException("--baseline FILE is missing")

private fun optionsOf(
    args: Array<String>,
    known: Set<String>,
): Map<String, String> {
    val options = mutableMapOf<String, String>()
    args.drop(1).chunked(2).forEach { pair ->
        require(pair[0] in known) { "unknown option \"${pair[0]}\"" }
        require(pair.size == 2) { "${pair[0]} needs a file" }
        require(options.put(pair[0], pair[1]) == null) { "${pair[0]} is given twice" }
    }
    return options
}

private fun reportFrom(
    options: Map<String, String>,
    input: InputStream,
): DependencyReport {
    val report =
        within(options, "--lockfile", LockfileReader::parse)
            ?: named("report") { DependencyReport.parse(input.readBytes().decodeToString()) }
    val failures = report.failures()
    require(failures.isEmpty()) { "Gradle could not resolve ${failures.joinToString()}" }
    return report
}

/** Reads the file of [option] with [parse], or returns `null` when the option is not given. */
private fun <T> within(
    options: Map<String, String>,
    option: String,
    parse: (String) -> T,
): T? = options[option]?.let { file -> named(file) { parse(Files.readString(Path.of(file))) } }

/** Adds the [source] to the message of a format error. */
private fun <T> named(
    source: String,
    read: () -> T,
): T =
    try {
        read()
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$source: ${e.message}", e)
    }
