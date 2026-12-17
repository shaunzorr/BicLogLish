package com.bicloglish.core.game

import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import kotlin.random.Random

/** One answered card, as the game layer sees it. */
data class AnswerEvent(
    val deck: Deck,
    val grade: Grade,
    val day: Long,
    val hour: Int = 12,
    val typed: AnswerVerdict? = null,
    val isNew: Boolean = false,
    val practice: Boolean = false,
    /** True when this answer is the one that reached today's goal for [deck]. */
    val goalJustMet: Boolean = false,
    val goalsMetToday: Set<Deck> = emptySet(),
    val streaks: Map<Deck, Int> = emptyMap(),
) {
    val correct: Boolean get() = grade != Grade.AGAIN
}

/** The live state of one sitting: combo and tallies for the results screen. */
data class SessionRun(
    val deck: Deck,
    val practice: Boolean = false,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val answers: Int = 0,
    val correct: Int = 0,
    val misses: Int = 0,
    val typedCorrect: Int = 0,
    val newWords: Int = 0,
    val xp: Int = 0,
    val startLevel: Int = 1,
) {
    val accuracy: Float get() = if (answers == 0) 0f else correct.toFloat() / answers
    val isPerfect: Boolean get() = !practice && answers >= XpRules.PERFECT_SESSION_MIN_CARDS && misses == 0

    /** 1-3 stars for the results screen. */
    val stars: Int get() = when {
        answers == 0 -> 0
        accuracy >= 0.95f -> 3
        accuracy >= 0.8f -> 2
        else -> 1
    }
}

enum class XpReason { ANSWER, GOAL, SESSION, PERFECT, QUEST, ACHIEVEMENT, CHEST }

sealed interface GameReward {
    data class Xp(val amount: Int, val reason: XpReason, val combo: Int = 0, val multiplier: Float = 1f) : GameReward
    data class ComboMilestone(val combo: Int, val multiplier: Float) : GameReward
    data class ComboBroken(val combo: Int) : GameReward
    data class LevelUp(val level: Int, val rank: Rank, val newRank: Boolean) : GameReward
    data class AchievementUnlocked(val achievement: Achievement) : GameReward
    data class QuestCompleted(val quest: Quest) : GameReward
    data object AllQuestsComplete : GameReward
    data class GoalMet(val deck: Deck, val streak: Int) : GameReward
    data class ChestEarned(val reason: String) : GameReward
    data class SessionComplete(val run: SessionRun, val profile: PlayerProfile) : GameReward
    data class ChestOpened(val reward: ChestReward) : GameReward
}

data class GameOutcome(val profile: PlayerProfile, val run: SessionRun?, val rewards: List<GameReward>)

/** Pure game rules: takes the profile and an event, returns the new profile and what to celebrate. */
object GameEngine {

    fun startRun(profile: PlayerProfile, deck: Deck, practice: Boolean) =
        SessionRun(deck = deck, practice = practice, startLevel = profile.level.level)

    fun answer(profile: PlayerProfile, run: SessionRun, event: AnswerEvent): GameOutcome {
        val b = Builder(profile.onDay(event.day).withQuestsFor(event.day))
        val correct = event.correct
        val combo = if (correct) run.combo + 1 else 0

        b.profile = b.profile.addStat(Stat.ANSWERS)
            .let { if (event.practice) it.addStat(Stat.PRACTICE_ANSWERS) else it }
            .let { if (correct) it.addStat(Stat.CORRECT) else it }
            .let { if (event.typed == AnswerVerdict.CORRECT && correct) it.addStat(Stat.TYPED_CORRECT) else it }
            .let { if (event.isNew) it.addStat(Stat.WORDS_INTRODUCED) else it }
            .maxStat(Stat.BEST_COMBO, combo)
            .let { it.copy(answersToday = it.answersToday + 1) }

        if (!correct && run.combo >= XpRules.comboMilestones.first()) b.rewards += GameReward.ComboBroken(run.combo)
        val xp = XpRules.answerXp(event.grade, event.typed, event.isNew, combo, event.practice)
        b.xp(xp, XpReason.ANSWER, combo, if (correct) XpRules.multiplier(combo) else 1f)
        if (correct && combo in XpRules.comboMilestones) b.rewards += GameReward.ComboMilestone(combo, XpRules.multiplier(combo))

        b.quest(QuestType.ANSWER, 1, onlyIf = !event.practice)
        b.quest(QuestType.PRACTICE, 1, onlyIf = event.practice)
        b.quest(QuestType.CORRECT, 1, onlyIf = correct)
        b.questMax(QuestType.COMBO, combo)
        b.quest(QuestType.TYPED, 1, onlyIf = correct && event.typed == AnswerVerdict.CORRECT)
        b.quest(QuestType.NEW_WORDS, 1, onlyIf = event.isNew)
        if (event.goalJustMet) {
            b.profile = b.profile.addStat(Stat.GOALS_MET)
            b.rewards += GameReward.GoalMet(event.deck, event.streaks[event.deck] ?: 1)
            b.xp(XpRules.GOAL_MET_BONUS, XpReason.GOAL)
            b.quest(QuestType.MEET_GOAL, 1)
            if (event.goalsMetToday.size >= Deck.entries.size) b.quest(QuestType.BOTH_GOALS, 1)
        }
        b.finish(AchievementContext(b.profile, combo, event.hour, event.streaks, event.goalsMetToday, b.profile.answersToday))

        val nextRun = run.copy(
            combo = combo,
            bestCombo = maxOf(run.bestCombo, combo),
            answers = run.answers + 1,
            correct = run.correct + if (correct) 1 else 0,
            misses = run.misses + if (correct) 0 else 1,
            typedCorrect = run.typedCorrect + if (correct && event.typed == AnswerVerdict.CORRECT) 1 else 0,
            newWords = run.newWords + if (event.isNew) 1 else 0,
            xp = run.xp + b.xpGained,
        )
        return GameOutcome(b.profile, nextRun, b.rewards)
    }

    /** End of a sitting: completion and flawless bonuses. Returns nothing to celebrate for an empty run. */
    fun finishRun(profile: PlayerProfile, run: SessionRun, day: Long, hour: Int = 12): GameOutcome {
        if (run.answers == 0) return GameOutcome(profile, run, emptyList())
        val b = Builder(profile.onDay(day).withQuestsFor(day).addStat(Stat.SESSIONS))
        if (!run.practice) {
            b.xp(XpRules.SESSION_COMPLETE_BONUS, XpReason.SESSION)
            if (run.isPerfect) {
                b.profile = b.profile.addStat(Stat.PERFECT_SESSIONS)
                b.xp(XpRules.PERFECT_SESSION_BONUS, XpReason.PERFECT)
                b.quest(QuestType.PERFECT, 1)
            }
        }
        b.finish(AchievementContext(b.profile, run.bestCombo, hour, answersToday = b.profile.answersToday))
        val finalRun = run.copy(xp = run.xp + b.xpGained)
        return GameOutcome(b.profile, finalRun, b.rewards + GameReward.SessionComplete(finalRun, b.profile))
    }

    fun openChest(profile: PlayerProfile, day: Long, random: Random = Random.Default): GameOutcome {
        if (profile.chests <= 0) return GameOutcome(profile, null, emptyList())
        val reward = Chests.roll(random, profile.shields < PlayerProfile.MAX_SHIELDS)
        val b = Builder(profile.onDay(day).withQuestsFor(day).copy(chests = profile.chests - 1).addStat(Stat.CHESTS_OPENED))
        b.rewards += GameReward.ChestOpened(reward)
        when (reward) {
            is ChestReward.Xp -> b.xp(reward.amount, XpReason.CHEST)
            is ChestReward.Shield -> b.profile = b.profile.copy(shields = (b.profile.shields + reward.count).coerceAtMost(PlayerProfile.MAX_SHIELDS))
        }
        b.finish(AchievementContext(b.profile))
        return GameOutcome(b.profile, null, b.rewards)
    }

    /** Records days saved by shields and spends them. */
    fun spendShields(profile: PlayerProfile, deck: Deck, days: Set<Long>): PlayerProfile {
        if (days.isEmpty()) return profile
        return profile.copy(
            shields = (profile.shields - days.size).coerceAtLeast(0),
            shieldedDays = profile.shieldedDays + (deck to profile.shielded(deck) + days),
        )
    }

    private fun PlayerProfile.withQuestsFor(day: Long): PlayerProfile =
        if (quests?.day == day) this else copy(quests = Quests.forDay(day))

    /** Accumulates XP, level-ups, quests and achievements for one event. */
    private class Builder(var profile: PlayerProfile) {
        val rewards = mutableListOf<GameReward>()
        var xpGained = 0

        fun xp(amount: Int, reason: XpReason, combo: Int = 0, multiplier: Float = 1f) {
            if (amount <= 0) return
            val before = profile.level
            profile = profile.copy(xp = profile.xp + amount, xpToday = profile.xpToday + amount)
            xpGained += amount
            rewards += GameReward.Xp(amount, reason, combo, multiplier)
            val after = profile.level
            for (level in before.level + 1..after.level) {
                val rank = Levels.rankFor(level)
                rewards += GameReward.LevelUp(level, rank, rank.minLevel == level)
                profile = profile.copy(chests = profile.chests + 1)
                rewards += GameReward.ChestEarned("Level $level")
            }
            if (reason != XpReason.QUEST) quest(QuestType.EARN_XP, amount)
        }

        fun quest(type: QuestType, by: Int, onlyIf: Boolean = true) = updateQuest(type, onlyIf) { it + by }

        fun questMax(type: QuestType, value: Int) = updateQuest(type, true) { maxOf(it, value) }

        private fun updateQuest(type: QuestType, onlyIf: Boolean, progress: (Int) -> Int) {
            val daily = profile.quests ?: return
            if (!onlyIf || daily.quests.none { it.type == type && !it.done }) return
            val completed = mutableListOf<Quest>()
            val updated = daily.quests.map { q ->
                if (q.type != type || q.done) q else q.copy(progress = progress(q.progress).coerceAtMost(q.target)).also {
                    if (it.done) completed += it
                }
            }
            profile = profile.copy(quests = daily.copy(quests = updated))
            completed.forEach { q ->
                profile = profile.addStat(Stat.QUESTS_DONE)
                rewards += GameReward.QuestCompleted(q)
                xp(q.reward, XpReason.QUEST)
            }
            val now = profile.quests!!
            if (now.allDone && !now.chestAwarded) {
                profile = profile.copy(quests = now.copy(chestAwarded = true), chests = profile.chests + 1)
                rewards += GameReward.AllQuestsComplete
                rewards += GameReward.ChestEarned("Daily quests")
            }
        }

        /** Unlocks achievements; their XP can unlock more (e.g. an XP milestone), so repeat until stable. */
        fun finish(context: AchievementContext) {
            repeat(3) {
                val unlocked = Achievements.newlyUnlocked(context.copy(profile = profile))
                if (unlocked.isEmpty()) return
                unlocked.forEach { a ->
                    profile = profile.copy(achievements = profile.achievements + (a.id to profile.today))
                    rewards += GameReward.AchievementUnlocked(a)
                    xp(a.rarity.xp, XpReason.ACHIEVEMENT)
                }
            }
        }
    }
}
