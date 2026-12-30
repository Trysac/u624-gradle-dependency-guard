# Architecture

## Overview

Text goes in, plain data comes out. Only `run` in `Main.kt` and `LockfileReader.read` touch files, and
nothing starts Gradle.

```text
gradle dependencies --> DependencyReport.parse --+
gradle.lockfile ------> LockfileReader ----------+--> guard --> GuardResult
baseline file --------> Baseline.parse ----------+
guard.properties -----> GuardRules.parse --------+
```

## Components

- `DependencyReport`: the configurations of a report, each one a tree of `ModuleNode`. `ReportParser`
  reads the lines and the depth of the tree, and `NodeParser` reads the text of one node.
- `Baseline`: the modules of each resolvable configuration. It writes and reads the reviewed file.
- `LockfileReader`: reads a `gradle.lockfile` into the same `DependencyReport`, without depth.
- `GradleVersionComparator`: decides between `Upgraded` and `Downgraded`.
- `guard`: compares a report with a baseline and checks `GuardRules`. Its `GuardResult` has the changes
  and the violations.
- `run`: the command line. It returns the exit code; `main` only passes it to `exitProcess`.

## Design decisions

- An unknown line is an error with its number. A report that is only partly understood could hide a
  change.
- Lines marked `(n)` and `(c)` stay in the tree with their own `NodeKind`, but they are not modules.
- Gradle prints the dependencies of a module once and marks the repetitions with `(*)`. The shortest
  path to a module is therefore searched over all the places where its parents appear.
- The baseline is sorted and its lines end with `\n` on every system, so a diff shows only real changes.

See [the decisions](decisions/) for the version order.
