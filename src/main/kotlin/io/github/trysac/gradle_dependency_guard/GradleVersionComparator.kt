package io.github.trysac.gradle_dependency_guard

private const val OTHER = "any other word"

/** The words with a place of their own, from low to high, and the place of every other word among them. */
private val WORDS = listOf("dev", OTHER, "rc", "snapshot", "final", "ga", "release", "sp")

private val SEPARATOR = Regex("[._+-]")

/** The empty place between a digit and a character that is not a digit. */
private val DIGIT_BOUNDARY = Regex("(?<=[0-9])(?=[^0-9])|(?<=[^0-9])(?=[0-9])")

/**
 * Orders versions as Gradle does: `1.0-rc-1` is lower than `1.0`, and `1.10` is higher than `1.9`.
 *
 * The separators `.`, `-`, `_` and `+` are equal, and a change between digits and letters also starts a new part.
 * Numbers are higher than words. The words `dev`, `rc`, `snapshot`, `final`, `ga`, `release` and `sp` have a fixed
 * order without regard to case. Of two versions with the same start, the longer one is higher when its next part is a
 * number, and lower when it is a word.
 *
 * Like Gradle, it does not look further when two of these words differ only in their case, so `1.0-RC1` and `1.0-rc2`
 * are equal, and it takes a number that does not fit in a [Long] as a word. Because of the first case this is not an
 * order for sorting.
 */
public object GradleVersionComparator : Comparator<String> {
    override fun compare(
        a: String,
        b: String,
    ): Int {
        val left = partsOf(a)
        val right = partsOf(b)
        val firstDifference = left.zip(right).firstOrNull { (x, y) -> isDifferent(x, y) }
        return when {
            firstDifference != null -> compareParts(firstDifference.first, firstDifference.second)
            left.size > right.size -> signOfExtra(left[right.size])
            left.size < right.size -> -signOfExtra(right[left.size])
            else -> 0
        }
    }

    private fun partsOf(version: String): List<String> {
        val parts = version.split(SEPARATOR).flatMap { it.split(DIGIT_BOUNDARY) }
        return if (parts.last().isEmpty()) parts.dropLast(1) else parts
    }

    private fun isDifferent(
        a: String,
        b: String,
    ): Boolean = a != b && (a.toLongOrNull() == null || a.toLongOrNull() != b.toLongOrNull())

    private fun signOfExtra(part: String): Int = if (part.toLongOrNull() != null) 1 else -1

    private fun compareParts(
        a: String,
        b: String,
    ): Int {
        val numberA = a.toLongOrNull()
        val numberB = b.toLongOrNull()
        return when {
            numberA != null && numberB != null -> numberA.compareTo(numberB)
            numberA != null -> 1
            numberB != null -> -1
            else -> compareWords(a, b)
        }
    }

    private fun compareWords(
        a: String,
        b: String,
    ): Int {
        val placeOfA = placeOf(a)
        val placeOfB = placeOf(b)
        val other = WORDS.indexOf(OTHER)
        return if (placeOfA == other && placeOfB == other) a.compareTo(b) else placeOfA - placeOfB
    }

    private fun placeOf(word: String): Int = WORDS.indexOf(if (word.lowercase() in WORDS) word.lowercase() else OTHER)
}
