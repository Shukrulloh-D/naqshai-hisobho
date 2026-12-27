package com.note.fehrist.quiz

import java.util.TimeZone

/**
 * What the user remembers about an account. Step 0 — answered wrong; every right answer given in time raises the step,
 * and the account comes back for review less and less often (the Leitner method, as in Anki cards).
 */
data class Memory(
    val step: Int,
    /** The day to repeat the account, see [dayNumber]. */
    val due: Int,
) {
    val learned: Boolean get() = step > 0
}

private val INTERVAL_DAYS = listOf(0, 1, 3, 7, 16, 35, 90)

private const val DAY_MS = 86_400_000L

/** Days since 1970 in local time. */
fun dayNumber(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Int =
    Math.floorDiv(now + zone.getOffset(now), DAY_MS).toInt()

fun memoryAfter(memory: Memory?, right: Boolean, hinted: Boolean, today: Int): Memory? {
    if (!right) return Memory(0, today)
    if (hinted) return memory
    // Repeating early is fine, but it doesn't prove that the account is remembered for long.
    if (memory != null && memory.learned && memory.due > today) return memory
    val step = minOf((memory?.step ?: 0) + 1, INTERVAL_DAYS.lastIndex)
    return Memory(step, today + INTERVAL_DAYS[step])
}

fun QuizSource.matches(key: String, memory: Map<String, Memory>, favorites: Set<String>, today: Int): Boolean = when (this) {
    QuizSource.ALL -> true
    QuizSource.NEW -> key !in memory
    QuizSource.MISTAKES -> memory[key]?.step == 0
    QuizSource.REVIEW -> memory[key]?.let { it.learned && it.due <= today } == true
    QuizSource.FAVORITES -> key in favorites
}
