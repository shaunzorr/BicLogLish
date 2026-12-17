package com.bicloglish.core

import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import com.bicloglish.core.game.AnswerEvent
import com.bicloglish.core.game.ChestReward
import com.bicloglish.core.game.GameEngine
import com.bicloglish.core.game.GameReward
import com.bicloglish.core.game.Levels
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.PlayerProfileCodec
import com.bicloglish.core.game.QuestType
import com.bicloglish.core.game.Quests
import com.bicloglish.core.game.Stat
import com.bicloglish.core.game.StreakShields
import com.bicloglish.core.game.XpRules
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.progress.StreakCalculator
import com.bicloglish.core.progress.StreakGoal
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import kotlin.random.Random
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse

class GameTest {
    private val day = 20_000L

    @Test
    fun levelCurveIsMonotonicAndRanksProgress() {
        assertEquals(1, Levels.levelOf(0))
        assertEquals(2, Levels.levelOf(Levels.xpForLevel(1)))
        var last = 0
        for (l in 1..60) { val x = Levels.xpForLevel(l); assertTrue(x > last); last = x }
        assertEquals("Bisita", Levels.rankFor(1).title)
        assertEquals("Estudyante", Levels.rankFor(12).title)
        assertEquals("Mayon Master", Levels.rankFor(80).title)
        val p = Levels.progress(Levels.xpForLevel(1) + 10)
        assertEquals(10, p.xpIntoLevel)
    }

    @Test
    fun comboMultipliesAndBreaks() {
        assertEquals(1f, XpRules.multiplier(4))
        assertEquals(2f, XpRules.multiplier(10))
        assertEquals(15, XpRules.answerXp(Grade.GOOD, AnswerVerdict.CORRECT, false, 1, false))
        assertEquals(45, XpRules.answerXp(Grade.GOOD, AnswerVerdict.CORRECT, false, 25, false))
        assertEquals(7, XpRules.answerXp(Grade.GOOD, AnswerVerdict.CORRECT, false, 1, true))

        var profile = PlayerProfile()
        var run = GameEngine.startRun(profile, Deck.TAGALOG, practice = false)
        val rewards = mutableListOf<GameReward>()
        repeat(10) {
            val o = GameEngine.answer(profile, run, AnswerEvent(Deck.TAGALOG, Grade.GOOD, day))
            profile = o.profile; run = o.run!!; rewards += o.rewards
        }
        assertEquals(10, run.combo)
        assertTrue(rewards.any { it is GameReward.ComboMilestone && it.combo == 5 })
        assertTrue(rewards.any { it is GameReward.ComboMilestone && it.combo == 10 })
        assertTrue(rewards.any { it is GameReward.AchievementUnlocked && it.achievement.id == "first_answer" })
        assertTrue(rewards.any { it is GameReward.AchievementUnlocked && it.achievement.id == "combo_10" })
        val miss = GameEngine.answer(profile, run, AnswerEvent(Deck.TAGALOG, Grade.AGAIN, day))
        assertEquals(0, miss.run!!.combo)
        assertTrue(miss.rewards.any { it is GameReward.ComboBroken && it.combo == 10 })
        assertEquals(10, miss.profile.stat(Stat.BEST_COMBO))
        assertEquals(11, miss.profile.stat(Stat.ANSWERS))
        assertEquals(11, miss.profile.answersToday)
    }

    @Test
    fun perfectSessionAndLevelUpGrantChests() {
        var profile = PlayerProfile()
        var run = GameEngine.startRun(profile, Deck.BIKOL, practice = false)
        val rewards = mutableListOf<GameReward>()
        repeat(12) {
            val o = GameEngine.answer(profile, run, AnswerEvent(Deck.BIKOL, Grade.GOOD, day, typed = AnswerVerdict.CORRECT, isNew = true))
            profile = o.profile; run = o.run!!; rewards += o.rewards
        }
        val end = GameEngine.finishRun(profile, run, day)
        rewards += end.rewards
        assertTrue(end.run!!.isPerfect)
        assertEquals(3, end.run!!.stars)
        assertEquals(1, end.profile.stat(Stat.PERFECT_SESSIONS))
        assertTrue(rewards.any { it is GameReward.LevelUp })
        assertTrue(end.profile.chests >= 1)
        assertTrue(end.rewards.last() is GameReward.SessionComplete)
        // XP in rewards adds up to the profile's XP.
        assertEquals(end.profile.xp, rewards.filterIsInstance<GameReward.Xp>().sumOf { it.amount })
    }

    @Test
    fun questsAreStablePerDayAndComplete() {
        val q = Quests.forDay(day)
        assertEquals(q, Quests.forDay(day))
        assertEquals(3, q.quests.map { it.type }.distinct().size)
        // Force a known quest set and finish an ANSWER quest.
        var profile = PlayerProfile(today = day, quests = q.copy(quests = listOf(
            q.quests[0].copy(type = QuestType.ANSWER, target = 3),
            q.quests[1].copy(type = QuestType.CORRECT, target = 2),
            q.quests[2].copy(type = QuestType.COMBO, target = 2),
        )))
        var run = GameEngine.startRun(profile, Deck.BIKOL, false)
        val rewards = mutableListOf<GameReward>()
        repeat(3) {
            val o = GameEngine.answer(profile, run, AnswerEvent(Deck.BIKOL, Grade.GOOD, day))
            profile = o.profile; run = o.run!!; rewards += o.rewards
        }
        assertEquals(3, rewards.count { it is GameReward.QuestCompleted })
        assertTrue(rewards.any { it is GameReward.AllQuestsComplete })
        assertTrue(profile.quests!!.chestAwarded)
        assertEquals(3, profile.stat(Stat.QUESTS_DONE))
        // A new day brings new quests.
        val next = GameEngine.answer(profile, run, AnswerEvent(Deck.BIKOL, Grade.GOOD, day + 1))
        assertEquals(day + 1, next.profile.quests!!.day)
        assertEquals(1, next.profile.answersToday)
    }

    @Test
    fun chestsPayOutAndShieldsSaveStreaks() {
        val profile = PlayerProfile(chests = 2)
        val o = GameEngine.openChest(profile, day, Random(1))
        assertEquals(1, o.profile.stat(Stat.CHESTS_OPENED))
        val reward = (o.rewards.first() as GameReward.ChestOpened).reward
        when (reward) {
            is ChestReward.Xp -> assertTrue(o.profile.xp >= reward.amount)
            is ChestReward.Shield -> assertEquals(1, o.profile.shields)
        }
        assertEquals(PlayerProfile(), GameEngine.openChest(PlayerProfile(), day).profile)

        val goal = StreakGoal(dailyTarget = 5)
        val today = day
        val counts = mapOf(today - 4 to 5L, today - 3 to 5L, today - 2 to 5L).mapValues { it.value.toInt() }
        // Yesterday missed, streak of 3 before it: one shield saves it.
        val days = StreakShields.daysToShield(counts, goal, today, emptySet(), available = 1)
        assertEquals(setOf(today - 1), days)
        assertEquals(3, StreakCalculator.compute(counts, goal, today, shielded = days).current)
        assertEquals(0, StreakCalculator.compute(counts, goal, today).current)
        // Two missed days need two shields; one isn't enough.
        val gap2 = counts.mapKeys { it.key - 1 }
        assertTrue(StreakShields.daysToShield(gap2, goal, today, emptySet(), 1).isEmpty())
        assertEquals(2, StreakShields.daysToShield(gap2, goal, today, emptySet(), 2).size)
        // Nothing to save, nothing spent.
        assertTrue(StreakShields.daysToShield(emptyMap(), goal, today, emptySet(), 3).isEmpty())
        val spent = GameEngine.spendShields(PlayerProfile(shields = 2), Deck.BIKOL, days)
        assertEquals(1, spent.shields)
        assertEquals(days, spent.shielded(Deck.BIKOL))
    }

    @Test
    fun profileRoundTripsAndTravelsInBackups() {
        var profile = PlayerProfile()
        var run = GameEngine.startRun(profile, Deck.BIKOL, false)
        repeat(6) {
            val o = GameEngine.answer(profile, run, AnswerEvent(Deck.BIKOL, Grade.EASY, day, goalJustMet = it == 5, goalsMetToday = setOf(Deck.BIKOL)))
            profile = o.profile; run = o.run!!
        }
        profile = GameEngine.spendShields(profile.copy(shields = 1), Deck.TAGALOG, setOf(day - 1))
        assertEquals(profile, PlayerProfileCodec.decode(PlayerProfileCodec.encode(profile)))

        val backup = BackupData(emptySet(), emptyList(), emptyMap(), game = profile)
        assertEquals(profile, BackupCodec.decode(BackupCodec.encode(backup)).game)
        assertEquals(null, BackupCodec.decode(BackupCodec.encode(BackupData.EMPTY)).game)
        val merged = PlayerProfileCodec.merge(PlayerProfile(xp = 5, achievements = mapOf("x" to 1L)), profile)
        assertEquals(profile.xp, merged.xp)
        assertTrue(merged.achievements.containsKey("x"))
        assertFalse(merged.achievements.isEmpty())
    }
}
