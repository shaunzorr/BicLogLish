package com.bicloglish.app.game

import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.core.game.AnswerEvent
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import java.time.LocalDate
import java.time.LocalTime

/**
 * The one place an answer is recorded: the review schedule (or practice tally), the daily goal,
 * then the game layer, with the goal and streak context it needs.
 */
class AnswerRecorder(
    private val study: StudyRepository,
    private val progress: ProgressRepository,
    private val game: GameRepository,
) {
    suspend fun review(deck: Deck, entryId: String, grade: Grade, typed: AnswerVerdict?, isNew: Boolean) {
        val today = LocalDate.now().toEpochDay()
        study.record(deck, entryId, grade, today)
        reward(deck, grade, typed, isNew, practice = false, today = today)
    }

    /** [typed] is the mark of a typed answer, or null when the card was flipped. */
    suspend fun practice(deck: Deck, known: Boolean, typed: AnswerVerdict? = null) {
        val today = LocalDate.now().toEpochDay()
        study.recordPractice(deck, today)
        reward(deck, if (known) Grade.GOOD else Grade.AGAIN, typed, isNew = false, practice = true, today = today)
    }

    private suspend fun reward(deck: Deck, grade: Grade, typed: AnswerVerdict?, isNew: Boolean, practice: Boolean, today: Long) {
        val stats = Deck.entries.associateWith { progress.currentStats(it) }
        val mine = stats.getValue(deck)
        game.answer(
            AnswerEvent(
                deck = deck,
                grade = grade,
                day = today,
                hour = LocalTime.now().hour,
                typed = typed,
                isNew = isNew,
                practice = practice,
                goalJustMet = mine.todayCount == mine.target,
                goalsMetToday = stats.filterValues { it.todayMet }.keys,
                streaks = stats.mapValues { it.value.current },
            )
        )
    }
}
