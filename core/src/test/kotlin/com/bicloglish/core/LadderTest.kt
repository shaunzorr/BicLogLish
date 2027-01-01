package com.bicloglish.core

import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import com.bicloglish.core.learn.ChoiceBuilder
import com.bicloglish.core.learn.ClozeBuilder
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.PartOfSpeech
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.ReviewStateCodec
import com.bicloglish.core.study.SrsScheduler
import com.bicloglish.core.study.StepOutcome
import com.bicloglish.core.study.TroublePolicy
import com.bicloglish.core.study.StudySitting
import com.bicloglish.core.study.StudyStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LadderTest {
    private fun word(id: String, tl: String, en: String, pos: PartOfSpeech = PartOfSpeech.NOUN) =
        Entry(id, en, "", tl, pos)

    private fun state(id: String, reps: Int = 3, interval: Int = 5, misses: Int = 0, streak: Int = 3, trouble: Int = 0) =
        ReviewState(id, interval, 2.5, 0, reps, 0, 0, 0, Deck.TAGALOG, misses, streak, trouble = trouble)

    @Test
    fun `new word climbs meet then choose then recall and is done when recalled`() {
        val w = word("w1", "kain", "eat")
        var s = StudySitting.start(emptyList(), listOf(w), emptyMap(), Deck.TAGALOG) { false }
        assertEquals(StudyStep.MEET, s.current!!.step)
        s = s.advance(StepOutcome.SEEN)
        assertEquals(StudyStep.CHOOSE, s.current!!.step)
        s = s.advance(StepOutcome.CORRECT)
        assertEquals(StudyStep.RECALL, s.current!!.step)
        assertTrue(s.isFirstGradeOfNew("w1"))
        s = s.advance(StepOutcome.WRONG) // a miss goes back to recognising it
        assertFalse(s.isFirstGradeOfNew("w1"))
        assertEquals(StudyStep.CHOOSE, s.current!!.step)
        s = s.advance(StepOutcome.CORRECT).advance(StepOutcome.CORRECT)
        assertTrue(s.isFinished)
        assertEquals(setOf("w1"), s.done)
    }

    @Test
    fun `next steps come back a few cards later, not straight away`() {
        val words = (1..5).map { word("w$it", "salita$it", "word $it") }
        val s = StudySitting.start(emptyList(), words, emptyMap(), Deck.TAGALOG) { false }.advance(StepOutcome.SEEN)
        assertEquals(listOf("w2", "w3", "w1"), s.queue.take(3).map { it.entry.id })
        assertEquals(StudyStep.CHOOSE, s.queue[2].step)
    }

    @Test
    fun `first step depends on how well the word is known`() {
        val w = word("w", "kain", "eat")
        fun first(st: ReviewState, context: Boolean = true) =
            StudySitting.start(listOf(w), emptyList(), mapOf(st.key to st), Deck.TAGALOG) { context }.current!!.step
        // Seen before: always tried cold first, or the schedule can't tell whether you knew it.
        assertEquals(StudyStep.RECALL, first(state("w", misses = 5, trouble = 5)))
        assertEquals(StudyStep.RECALL, first(state("w", reps = 0)))
        assertEquals(StudyStep.CONTEXT, first(state("w", reps = 4, interval = 30)))
        assertEquals(StudyStep.RECALL, first(state("w", reps = 4, interval = 30), context = false))
        assertEquals(StudyStep.RECALL, first(state("w", reps = 3, interval = 30)))
        assertEquals(StudyStep.RECALL, first(state("w")))
    }

    @Test
    fun `a word is tagged by misses and let go by recalls on later days`() {
        var st = SrsScheduler.review(null, "w", Grade.AGAIN, 1, Deck.TAGALOG)
        assertFalse("one slip is not a problem word", TroublePolicy.isTroubling(st))
        repeat(3) { st = SrsScheduler.review(st, "w", Grade.AGAIN, 1) }
        assertTrue(TroublePolicy.isStruggling(st) && TroublePolicy.isTroubling(st))
        // Right answers minutes after seeing it prove nothing.
        repeat(5) { st = SrsScheduler.review(st, "w", Grade.GOOD, 1) }
        assertEquals(4, st.trouble)
        st = SrsScheduler.review(st, "w", Grade.GOOD, 2)
        assertFalse(TroublePolicy.isStruggling(st))
        assertTrue(TroublePolicy.isTroubling(st))
        st = SrsScheduler.review(st, "w", Grade.HARD, 3)
        assertEquals("hard takes nothing off", 3, st.trouble)
        st = SrsScheduler.review(st, "w", Grade.GOOD, 4)
        st = SrsScheduler.review(st, "w", Grade.GOOD, 11) // a week's gap counts double
        assertFalse(TroublePolicy.isTroubling(st))
        // Forgetting it again puts it straight back.
        st = SrsScheduler.review(st, "w", Grade.AGAIN, 20)
        assertTrue(TroublePolicy.isTroubling(st))
        assertEquals(st, ReviewStateCodec.decode(ReviewStateCodec.encode(listOf(st))).values.single())
    }

    @Test
    fun `every sitting finishes, with every word recalled`() {
        repeat(500) { seed ->
            val random = Random(seed)
            val words = (1..random.nextInt(1, 20)).map { word("w$it", "salita$it", "word $it") }
            val (new, due) = words.partition { random.nextBoolean() }
            val states = due.associate { ReviewState.keyOf(Deck.TAGALOG, it.id) to state(it.id, trouble = random.nextInt(7)) }
            var s = StudySitting.start(due, new, states, Deck.TAGALOG) { random.nextBoolean() }
            var steps = 0
            while (!s.isFinished) {
                assertTrue("sitting $seed never ends", steps++ < 2_000)
                s = s.advance(if (random.nextInt(100) < 40) StepOutcome.WRONG else StepOutcome.CORRECT)
            }
            assertEquals(words.map { it.id }.toSet(), s.done)
        }
    }

    @Test
    fun `a word that keeps failing in a sitting is rescued`() {
        val words = (1..30).map { word("w$it", "salita$it", "word $it") }
        val states = words.associate { ReviewState.keyOf(Deck.TAGALOG, it.id) to state(it.id) }
        var s = StudySitting.start(words, emptyList(), states, Deck.TAGALOG) { false }
        val steps = mutableListOf<StudyStep>()
        while (!s.isFinished) {
            val card = s.current!!
            if (card.entry.id == "w1") steps += card.step
            val miss = card.entry.id == "w1" && card.step == StudyStep.RECALL && steps.count { it == StudyStep.RECALL } <= 2
            s = s.advance(if (miss) StepOutcome.WRONG else StepOutcome.CORRECT)
        }
        // Missed cold, missed again -> rescue, then recalled twice, spaced out, before it's done.
        assertEquals(
            listOf(StudyStep.RECALL, StudyStep.CHOOSE, StudyStep.RECALL, StudyStep.RESCUE, StudyStep.CHOOSE, StudyStep.RECALL, StudyStep.RECALL),
            steps,
        )
    }

    @Test
    fun `old review files start misses from lapses`() {
        val old = "deck\tid\tinterval\tease\tdue\treps\tlapses\tintroduced\tlast\ntl\tw\t3\t2.5\t5\t2\t2\t1\t2\n"
        val s = ReviewStateCodec.decode(old).values.single()
        assertEquals(2, s.misses)
        assertEquals(0, s.streak)
        assertEquals(2, s.trouble)
    }

    @Test
    fun `choices are real words but never look-alikes or synonyms`() {
        val target = word("t", "bili", "buy", PartOfSpeech.VERB)
        val pool = listOf(
            word("a", "bilis", "speed"), // look-alike
            word("b", "bumili", "to buy", PartOfSpeech.VERB), // synonym
            word("c", "takbo", "run", PartOfSpeech.VERB),
            word("d", "tulog", "sleep", PartOfSpeech.VERB),
            word("e", "upo", "sit", PartOfSpeech.VERB),
            word("f", "bahay", "house"),
        )
        val choice = ChoiceBuilder.build(target, pool, Language.TAGALOG, Random(1))
        assertEquals(4, choice.options.size)
        assertEquals("bili", choice.options[choice.correct])
        assertFalse("bilis" in choice.options)
        assertFalse("bumili" in choice.options)
        // Same part of speech first: the three verbs, not the noun.
        assertEquals(setOf("bili", "takbo", "tulog", "upo"), choice.options.toSet())
    }

    @Test
    fun `cloze blanks the word only where the example uses it as written`() {
        val w = Entry("w", "to study", "", "mag-aral", PartOfSpeech.VERB,
            exampleTagalog = "Gusto kong mag-aral ng Bikol.", exampleTagalogEnglish = "I want to study Bikol.")
        val c = ClozeBuilder.build(w, Language.TAGALOG)!!
        assertEquals("Gusto kong ", c.before)
        assertEquals("mag-aral", c.answer)
        assertEquals(" ng Bikol.", c.after)
        val inflected = w.copy(exampleTagalog = "Nag-aral ako kahapon.")
        assertNull(ClozeBuilder.build(inflected, Language.TAGALOG))
    }

    @Test
    fun `look-alike new words are not introduced on the same day`() {
        val words = listOf(word("a", "bili", "buy"), word("b", "bilis", "speed"), word("c", "takbo", "run"))
        val plan = ReviewQueue.plan(Deck.TAGALOG, words.associateBy { it.id }, emptyMap(), words, today = 10, newPerDay = 3)
        assertEquals(listOf("a", "c"), plan.new.map { it.id })
    }

    @Test
    fun `memory hooks survive a backup round trip and merge`() {
        val data = BackupData(emptySet(), emptyList(), emptyMap(), hooks = mapOf("tl:w" to "Billy buys\teverything"))
        val decoded = BackupCodec.decode(BackupCodec.encode(data))
        assertEquals(mapOf("tl:w" to "Billy buys everything"), decoded.hooks)
        val merged = data.mergedWith(BackupData.EMPTY.copy(hooks = mapOf("bcl:x" to "hook")))
        assertEquals(2, merged.hooks.size)
    }
}
