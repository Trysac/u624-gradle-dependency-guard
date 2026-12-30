# Implement the guard with its own version comparator

Status: accepted

## Context

The guard must say whether a version went up or down as Gradle sees it. The comparator of Gradle is an
internal class, and a library without dependencies cannot use it.

## Decision

Write a comparator with the same result as `StaticVersionComparator` of Gradle, including two details
that a new design would not have:

- Two special words that differ only in their case end the comparison as equal, so `1.0-RC1` and
  `1.0-rc2` are equal.
- A number that does not fit in 64 bits is compared as a word.

## Consequences

- The library has no runtime dependencies apart from the Kotlin standard library.
- The result was compared once with the class of Gradle 9.8.2 on 3,000,000 random pairs of versions,
  without a difference. That comparison is not part of the tests, because it needs the internal jars of
  Gradle. Repeat it when Gradle changes its order.
- The comparator is not a total order, so the code does not sort with it.
