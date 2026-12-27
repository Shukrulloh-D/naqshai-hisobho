package com.note.fehrist.quiz

/** The answer "I don't know" in cards. */
const val UNKNOWN = ""

data class QuizProgress(
    val config: QuizConfig,
    val questions: List<Question>,
    /**
     * answers[i] — key of the option chosen for question i. In practice the list grows along the way;
     * in an exam and in cards every question has its place, null — not answered yet.
     */
    val answers: List<String?> = if (config.mode == QuizMode.TRAIN) emptyList() else questions.map { null },
    /** Options removed by the 50/50 hint, by question index. */
    val hidden: Map<Int, List<String>> = emptyMap(),
    /** Practice of mistakes or favorites: does not count for records. */
    val practice: Boolean = false,
    /** Both in [android.os.SystemClock.elapsedRealtime]: it goes on while the phone sleeps. */
    val startedAt: Long,
    val deadline: Long? = null,
) {
    val isExam: Boolean get() = config.mode == QuizMode.EXAM

    val started: Boolean get() = answers.any { it != null }

    /** Options of question [index] at the level the user has reached by then. */
    fun options(index: Int): List<String> {
        // A changing level would give away whether the previous answer of an exam was right.
        val level = if (isExam) QuizLevel.NORMAL else Quiz.levelAfter(questions, answers.take(index), hidden.keys)
        return questions[index].options.getValue(level)
    }

    fun isRight(index: Int): Boolean = answers.getOrNull(index) == questions[index].key

    /** Questions that count: all of them in an exam, otherwise only the answered ones (after leaving early). */
    val scored: List<Int> get() = questions.indices.filter { isExam || answers.getOrNull(it) != null }

    fun withAnswer(index: Int, key: String): QuizProgress = copy(answers = answers.toMutableList().also { it[index] = key })
}

sealed interface QuizState {
    data object Setup : QuizState

    data class Play(val progress: QuizProgress, val index: Int) : QuizState

    /** [queue] — indexes of the cards left, the current one first. [shown] grows with every card shown. */
    data class Cards(val progress: QuizProgress, val queue: List<Int>, val shown: Int = 0) : QuizState {
        /** An unknown card goes to the end until it is known; only the first try counts for the result. */
        fun graded(known: Boolean): Cards {
            val current = queue.first()
            val next = if (progress.answers[current] != null) progress
            else progress.withAnswer(current, if (known) progress.questions[current].key else UNKNOWN)
            return Cards(next, queue.drop(1) + if (known) emptyList() else listOf(current), shown + 1)
        }
    }

    data class Result(
        val progress: QuizProgress,
        val durationMs: Long,
        val timeUp: Boolean = false,
        val newBest: Boolean = false,
    ) : QuizState
}
