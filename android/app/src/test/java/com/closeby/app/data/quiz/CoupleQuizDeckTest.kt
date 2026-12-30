package com.closeby.app.data.quiz

import com.closeby.app.data.model.CoupleQuizRound
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.QuizCategory
import com.closeby.app.data.model.QuizRoundStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoupleQuizDeckTest {

    @Test
    fun deckHas100UniquePromptsPerCategoryAndValidBoundsForFirestoreRules() {
        val ids = CoupleQuizDeck.questions.map { it.id }
        assertEquals("Question IDs must be unique", ids.size, ids.toSet().size)

        val texts = CoupleQuizDeck.questions.map { it.text.trim().lowercase() }
        assertEquals("Question texts must be unique", texts.size, texts.toSet().size)

        assertTrue("Deck should have at least 400 prompts", CoupleQuizDeck.questions.size >= 400)

        QuizCategory.entries.forEach { cat ->
            val count = CoupleQuizDeck.questions.count { it.category == cat }
            assertTrue("Category $cat must have >= 100 prompts (had $count)", count >= 100)
        }

        CoupleQuizDeck.questions.forEach { q ->
            assertTrue("id length ok: ${q.id}", q.id.length in 1..64)
            assertTrue("text length ok: ${q.id}", q.text.length in 1..200)
            assertTrue("options count 2..4: ${q.id}", q.options.size in 2..4)
            q.options.forEach { opt ->
                assertTrue("option non-blank <= 60: ${q.id} -> '$opt'", opt.trim().length in 1..60)
            }
            if (q.category == QuizCategory.WHOS_MORE_LIKELY) {
                assertEquals(listOf("BOY", "GIRL"), q.options)
            }
        }
    }

    @Test
    fun nextShuffledQuestionNeverRepeatsAnsweredAndReturnsNullWhenExhausted() {
        val catQuestions = CoupleQuizDeck.questions.filter { it.category == QuizCategory.THIS_OR_THAT }
        val twoRemaining = catQuestions.take(2)
        val answered = catQuestions.drop(2).map { it.id }.toSet()

        assertEquals(2, CoupleQuizDeck.remainingCount(QuizCategory.THIS_OR_THAT, answered))

        val first = CoupleQuizDeck.nextShuffledQuestion(
            category = QuizCategory.THIS_OR_THAT,
            answeredQuestionIds = answered,
            excludeId = null,
            random = Random(42)
        )
        assertNotNull(first)
        assertTrue(first!!.id in twoRemaining.map { it.id })
        assertFalse(first.id in answered)

        // When excluding the first of 2 remaining, must return the other unanswered prompt
        val second = CoupleQuizDeck.nextShuffledQuestion(
            category = QuizCategory.THIS_OR_THAT,
            answeredQuestionIds = answered,
            excludeId = first.id,
            random = Random(7)
        )
        assertNotNull(second)
        assertNotEquals(first.id, second!!.id)
        assertFalse(second.id in answered)

        // When all 100 in the category are answered, must return null (NEVER repeat)
        val allAnswered = catQuestions.map { it.id }.toSet()
        assertEquals(0, CoupleQuizDeck.remainingCount(QuizCategory.THIS_OR_THAT, allAnswered))
        val exhausted = CoupleQuizDeck.nextShuffledQuestion(
            category = QuizCategory.THIS_OR_THAT,
            answeredQuestionIds = allAnswered,
            excludeId = null,
            random = Random(1)
        )
        assertNull("Exhausted category must return null instead of repeating", exhausted)
    }

    @Test
    fun roundMatchAndRoleDisplayWorkProperly() {
        val matching = CoupleQuizRound(
            category = QuizCategory.WHOS_MORE_LIKELY.name,
            boyAnswer = "BOY",
            girlAnswer = "boy",
            status = QuizRoundStatus.REVEALED
        )
        assertTrue(matching.isMatch)
        assertEquals("Sam", matching.displayAnswer(PartnerRole.BOY, boyName = "Sam", girlName = "Mia"))
        assertEquals("Sam", matching.displayAnswer(PartnerRole.GIRL, boyName = "Sam", girlName = "Mia"))

        val pending = matching.copy(status = QuizRoundStatus.WAITING_FOR_PARTNER)
        assertFalse("Pending rounds must not report match", pending.isMatch)

        val mismatch = matching.copy(girlAnswer = "GIRL")
        assertFalse(mismatch.isMatch)
        assertEquals("Mia", mismatch.displayAnswer(PartnerRole.GIRL, boyName = "Sam", girlName = "Mia"))
    }
}
