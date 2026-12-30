# Gradle Dependency Guard

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Compares the resolved dependencies of a Gradle build with a reviewed baseline and explains every
added, removed or changed version.

A small change in a build file can change many transitive versions. This tool keeps the reviewed
versions in a text file. When the build resolves something else, it says what changed and which
dependency brings it.

## Installation

The package is not published. Build it from the repository; it needs Java 21 or later:

```sh
git clone https://github.com/Trysac/u624-gradle-dependency-guard.git
cd u624-gradle-dependency-guard
./gradlew build
```

The library is `build/libs/gradle-dependency-guard-0.1.0.jar`. At run time it needs only the Kotlin
standard library, which the build leaves in the cache of Gradle.

## Library

```kotlin
val report =
    DependencyReport.parse(
        """
        compileClasspath - Compile classpath for 'main'.
        \--- com.a:b:1.0 -> 1.2
             \--- com.c:d:2.1
        """.trimIndent(),
    )
val baseline = Baseline.parse("[compileClasspath]\ncom.a:b:1.1\ncom.c:d:2.1\n")
val rules = GuardRules.parse("deny=com.c")

val result = guard(report, baseline, rules)

result.changes.filterIsInstance<Upgraded>().forEach { println("${it.module} ${it.from} -> ${it.to}") }
result.violations.forEach { println("${it.rule}: ${it.path.joinToString(" > ")}") }
```

Everything is in the package `io.github.trysac.gradle_dependency_guard`. The example prints:

```text
com.a:b 1.1 -> 1.2
deny: com.a:b:1.2 > com.c:d:2.1
```

## Command line

Define a short name for the program in the folder of this repository. On Windows, use Git Bash.

```sh
stdlib=$(find ~/.gradle/caches -name kotlin-stdlib-2.4.21.jar | head -n 1)
classpath="$PWD/build/libs/gradle-dependency-guard-0.1.0.jar:$stdlib"
guard() { java -cp "$classpath" io.github.trysac.gradle_dependency_guard.MainKt "$@"; }
```

Then go to your project, write the baseline once and commit it:

```sh
gradle -q dependencies | guard update --baseline dependencies.baseline
```

Check it after each change:

```sh
gradle -q dependencies | guard check --baseline dependencies.baseline --rules guard.properties
```

A project with dependency locking can use its lockfile instead of the report:

```sh
guard check --baseline dependencies.baseline --lockfile gradle.lockfile
```

| Exit code | Meaning |
| --- | --- |
| 0 | no changes and no violations, or the baseline was written |
| 1 | changes or violations, one per line on the standard output |
| 2 | bad input: the reason is on the standard error |

The report covers one project of the build. For a subproject use `gradle -q :app:dependencies` and a
baseline of its own.

### Rules

`guard.properties` is optional, and so is each key:

```properties
# Groups or modules that no configuration may use
deny=commons-logging, org.example:old-client
# false refuses snapshot versions
allow-snapshots=false
# The highest number of modules in one configuration
max-modules=200
```

An unknown key or a value that is not valid gives exit code 2.

## What it reads

- `a:b:1.0 -> 1.2` is a module with the requested version `1.0` and the selected version `1.2`.
  Substitutions, projects and version ranges are read too.
- `(*)` is a module whose dependencies are printed elsewhere, `(c)` is a constraint and `(n)` is not
  resolved. Constraints, projects and `(n)` lines are not modules, so the baseline does not have them.
- A line that it does not know gives `ReportFormatException` with the line number.
- Versions are ordered as Gradle orders them: `1.0-rc-1` is lower than `1.0`, and `1.10` is higher
  than `1.9`.

## Limits

- The program refuses a report with a `FAILED` dependency. The library lists them in
  `DependencyReport.failures()`.
- A lockfile has no tree, so each path has only the module itself.
- When a configuration has several versions of a module, or when Gradle orders two different versions
  as equal, the change is shown as removed and added versions.
- The parser was tested with real outputs of Gradle 9.8.2 only. They are in
  [src/test/resources/fixtures](src/test/resources/fixtures/README.md).
- It is not a Gradle plugin, it does not change versions and it does not know vulnerabilities.

## How to verify

```sh
java scripts/Gradle.java test   # the tests
java scripts/Check.java         # every gate, as CI runs it
```

The tests run the library example and the arguments of the command line examples in this file.
