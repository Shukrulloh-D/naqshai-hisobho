package com.note.fehrist

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.quiz.Question
import com.note.fehrist.quiz.QuestionKind
import com.note.fehrist.quiz.Quiz
import com.note.fehrist.quiz.QuizConfig
import com.note.fehrist.quiz.QuizLevel
import com.note.fehrist.quiz.QuizScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class QuizTest {

    private val catalog = AccountCatalog(AccountCatalog.parse(File("src/main/assets/accounts.json").readText()))

    private fun config(domain: AccountDomain = AccountDomain.CREDIT) = QuizConfig(domain, null, 20)

    @Test
    fun everyQuestionHasFourDistinctOptionsWithTheAnswer() {
        for (domain in AccountDomain.entries) for (language in AppLanguage.entries) {
            val questions = Quiz.generate(catalog, config(domain), language, Random(42))
            assertEquals("$domain $language", 20, questions.size)
            assertEquals(20, questions.map { it.key }.distinct().size)
            for (q in questions) for (level in QuizLevel.entries) {
                val options = q.options.getValue(level)
                assertEquals(Quiz.OPTIONS_PER_QUESTION, options.size)
                assertTrue(q.key in options)
                val labels = options.map {
                    val account = catalog.find(it)!!.account
                    if (q.kind == QuestionKind.NAME) AccountCatalog.normalize(account.name[language]) else account.number
                }
                assertEquals("same label twice in $q at $level", 4, labels.distinct().size)
            }
        }
    }

    @Test
    fun rangesAreNeverAsked() {
        val pool = Quiz.pool(catalog, AccountDomain.ISLAMIC, null, AppLanguage.RU)
        assertTrue(pool.size > 100)
        assertFalse(pool.any { '–' in it.account.number })
    }

    @Test
    fun hardLevelTakesWrongAnswersFromTheSameGroupWhenPossible() {
        val questions = Quiz.generate(catalog, config(), AppLanguage.RU, Random(1))
        val sameGroup = questions.sumOf { q ->
            val parent = catalog.find(q.key)!!.parent
            q.options.getValue(QuizLevel.HARD).count { it != q.key && catalog.find(it)!!.parent === parent }
        }
        // Most wrong answers come from the same group (small groups borrow from the section).
        assertTrue(sameGroup > questions.size)
    }

    @Test
    fun retryUsesOnlyTheGivenQuestions() {
        val first = Quiz.generate(catalog, config(), AppLanguage.TJ, Random(7)).take(3)
        val retry = Quiz.generate(catalog, config(), AppLanguage.TJ, Random(8), only = first)
        assertEquals(first.map { it.key to it.kind }, retry.map { it.key to it.kind })
    }

    @Test
    fun hintRemovesTwoWrongOptions() {
        repeat(10) {
            val hidden = Quiz.pickHidden(listOf("b", "a", "c", "d"), "a", Random(it))
            assertEquals(2, hidden.size)
            assertFalse("a" in hidden)
        }
    }

    @Test
    fun easyLevelTakesWrongAnswersFromOtherSections() {
        for (q in Quiz.generate(catalog, config(), AppLanguage.RU, Random(1))) {
            val root = catalog.find(q.key)!!.root
            assertTrue(q.options.getValue(QuizLevel.EASY).all { it == q.key || catalog.find(it)!!.root !== root })
        }
    }

    @Test
    fun ownNumberOfQuestions() {
        assertEquals(7, Quiz.parseSize("7", 858))
        assertEquals(1, Quiz.parseSize("1", 858))
        assertEquals(Quiz.MAX_SIZE, Quiz.parseSize("100", 858))
        assertEquals(25, Quiz.parseSize("25", 25))
        for (bad in listOf("", "0", "-5", "101", "abc", "1.5", "99999999999")) assertEquals(bad, null, Quiz.parseSize(bad, 858))
        assertEquals("more than the section has", null, Quiz.parseSize("26", 25))
        for (size in listOf(1, 7, 100)) {
            val questions = Quiz.generate(catalog, QuizConfig(AccountDomain.ISLAMIC, null, size), AppLanguage.RU, Random(3))
            assertEquals(size, questions.map { it.key }.distinct().size)
        }
    }

    @Test
    fun everySectionGivesACompleteQuiz() {
        for (domain in AccountDomain.entries) for (section in catalog.sections(domain)) {
            val key = section.account.key
            val poolSize = Quiz.pool(catalog, domain, key, AppLanguage.TJ).size
            if (poolSize < Quiz.OPTIONS_PER_QUESTION) continue
            val size = Quiz.maxSize(poolSize)
            val questions = Quiz.generate(catalog, QuizConfig(domain, key, size), AppLanguage.TJ, Random(5))
            assertEquals(key, size, questions.size)
            assertTrue(key, questions.all { q -> q.options.values.all { it.size == Quiz.OPTIONS_PER_QUESTION && q.key in it } })
        }
    }

    private fun question(key: String) = Question(QuestionKind.NAME, key, emptyMap())

    @Test
    fun levelFollowsTheAnswers() {
        val questions = List(12) { question("a") }
        // "+" right, "-" wrong, "h" right with the hint.
        fun level(answers: String) = Quiz.levelAfter(
            questions,
            answers.map { if (it == '-') "x" else "a" },
            answers.indices.filter { answers[it] == 'h' }.toSet(),
        )
        assertEquals(QuizLevel.EASY, level(""))
        assertEquals(QuizLevel.EASY, level("++"))
        assertEquals(QuizLevel.NORMAL, level("+++"))
        assertEquals(QuizLevel.NORMAL, level("+++++"))
        assertEquals(QuizLevel.HARD, level("++++++"))
        assertEquals(QuizLevel.HARD, level("+++++++++"))
        assertEquals(QuizLevel.NORMAL, level("++++++-"))
        assertEquals(QuizLevel.EASY, level("++-+"))
        assertEquals(QuizLevel.EASY, level("---"))
        assertEquals(QuizLevel.EASY, level("++h"))
        assertEquals(QuizLevel.NORMAL, level("++h+"))
    }

    @Test
    fun recordsAndScoring() {
        assertTrue(Quiz.isBetter(QuizScore(5, 10), null))
        assertTrue(Quiz.isBetter(QuizScore(8, 10), QuizScore(7, 10)))
        assertTrue(Quiz.isBetter(QuizScore(20, 20), QuizScore(10, 10)))
        assertFalse(Quiz.isBetter(QuizScore(7, 10), QuizScore(7, 10)))
        val q = listOf(question("a"), question("b"))
        assertEquals(1, Quiz.countCorrect(q, listOf("a", "x")))
        assertEquals(1, Quiz.countCorrect(q, listOf("a")))
        assertEquals(listOf(10, 20, 25), Quiz.sizesFor(25))
        assertEquals(Quiz.SIZES, Quiz.sizesFor(1000))
        assertEquals("credit|*|10", QuizConfig(AccountDomain.CREDIT, null, 10).key)
    }
}
