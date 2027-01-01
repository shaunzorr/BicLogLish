package com.bicloglish.app.screenshots

import androidx.test.core.app.ApplicationProvider
import com.bicloglish.app.BicLogLishApp
import com.bicloglish.app.di.AppContainer
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.Quests
import com.bicloglish.core.game.Stat
import com.bicloglish.core.model.Entry
import com.bicloglish.core.progress.ActivityLog
import com.bicloglish.core.confusion.ConfusionLog
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/** Puts the app into a lived-in state: some XP, streaks, due cards. */
object Seed {
    val container: AppContainer get() = ApplicationProvider.getApplicationContext<BicLogLishApp>().container

    /** Due Bikol cards, in the order seeded (for typing correct answers). */
    lateinit var bikolDue: List<Entry>

    fun apply(dueBikol: Int = 3) = runBlocking {
        val c = container
        val today = LocalDate.now().toEpochDay()
        val snapshot = c.dictionaryRepository.snapshot.first { it.isLoaded }
        c.studyRepository.loadedStates()
        c.gameRepository.loaded()

        val bikol = snapshot.entries.filter { it.coreRank != null && it.bikol.isNotBlank() }.sortedBy { it.coreRank }
        val tagalog = snapshot.entries.filter { it.tagalogCoreRank != null }.sortedBy { it.tagalogCoreRank }
        bikolDue = bikol.take(dueBikol)
        fun state(e: Entry, deck: Deck, due: Long, lapses: Int) =
            ReviewState(e.id, 3, 2.3, due, 4, lapses, today - 20, today - 3, deck)
        val states = buildList {
            bikolDue.forEach { add(state(it, Deck.BIKOL, today, 1)) }
            // Lapses double as misses, so some Bikol words count as troubling in free practice.
            bikol.drop(dueBikol).take(40).forEachIndexed { i, e -> add(state(e, Deck.BIKOL, today + 1 + i % 9, i % 4).copy(misses = i % 4, trouble = i % 4)) }
            tagalog.take(60).forEachIndexed { i, e ->
                var st = state(e, Deck.TAGALOG, today + i % 5, i % 3)
                // Some well-known words (sentence test) and one word you keep missing (rescue).
                if (i % 3 == 0) st = st.copy(intervalDays = 30)
                if (i == 5) st = st.copy(misses = 6, streak = 0, trouble = 5)
                add(st)
            }
        }.associateBy { it.key }

        var activity = ActivityLog.EMPTY
        for (d in 1..6) activity = activity.plus(Deck.BIKOL, today - d, 12)
        activity = activity.plus(Deck.BIKOL, today, 4)
        for (d in 1..2) activity = activity.plus(Deck.TAGALOG, today - d, 15)
        activity = activity.plus(Deck.TAGALOG, today, 10)
        c.studyRepository.replaceAll(states, activity)
        c.studyRepository.updateSettings(Deck.BIKOL) { it.copy(newPerDay = 0) }
        c.studyRepository.updateSettings(Deck.TAGALOG) { it.copy(newPerDay = 2) }
        // A pair of Tagalog words mixed up twice, for the confused-pairs screen.
        var pairs = ConfusionLog.record(emptyMap(), Deck.TAGALOG, tagalog[1].id, tagalog[2].id, today - 1)
        pairs = ConfusionLog.record(pairs, Deck.TAGALOG, tagalog[1].id, tagalog[2].id, today)
        c.confusionRepository.replaceAll(pairs)

        val quests = Quests.forDay(today).let { q ->
            q.copy(quests = q.quests.mapIndexed { i, quest -> quest.copy(progress = listOf(quest.target, quest.target / 2, 0)[i]) })
        }
        c.gameRepository.replace(
            PlayerProfile(
                xp = 2_350, chests = 2, shields = 1,
                achievements = mapOf("first_answer" to today, "combo_10" to today, "streak_3" to today, "words_50" to today),
                stats = mapOf(Stat.ANSWERS to 412, Stat.CORRECT to 361, Stat.BEST_COMBO to 17, Stat.WORDS_INTRODUCED to 96, Stat.TYPED_CORRECT to 220),
                quests = quests, today = today, answersToday = 14, xpToday = 240,
            )
        )
    }
}
