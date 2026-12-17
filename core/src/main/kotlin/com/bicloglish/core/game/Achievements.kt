package com.bicloglish.core.game

import com.bicloglish.core.study.Deck

enum class Rarity(val label: String, val xp: Int) {
    COMMON("Common", 25),
    RARE("Rare", 75),
    EPIC("Epic", 200),
    LEGENDARY("Legendary", 500),
}

/** What the engine knows at the moment it checks for achievements. */
data class AchievementContext(
    val profile: PlayerProfile,
    val combo: Int = 0,
    val hour: Int = 12,
    val streaks: Map<Deck, Int> = emptyMap(),
    val goalsMetToday: Set<Deck> = emptySet(),
    val answersToday: Int = 0,
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val rarity: Rarity,
    val icon: String,
    val unlocked: (AchievementContext) -> Boolean,
)

object Achievements {
    private fun stat(c: AchievementContext, s: Stat) = c.profile.stat(s)
    private fun bestStreak(c: AchievementContext) = c.streaks.values.maxOrNull() ?: 0

    val all: List<Achievement> = listOf(
        Achievement("first_answer", "First Steps", "Answer your first card", Rarity.COMMON, "👣") { stat(it, Stat.ANSWERS) >= 1 },
        Achievement("combo_10", "On Fire", "Hit a 10 combo", Rarity.COMMON, "🔥") { stat(it, Stat.BEST_COMBO) >= 10 },
        Achievement("combo_25", "Unstoppable", "Hit a 25 combo", Rarity.RARE, "⚡") { stat(it, Stat.BEST_COMBO) >= 25 },
        Achievement("combo_50", "Eruption", "Hit a 50 combo", Rarity.EPIC, "🌋") { stat(it, Stat.BEST_COMBO) >= 50 },
        Achievement("combo_100", "Lava Flow", "Hit a 100 combo", Rarity.LEGENDARY, "☄️") { stat(it, Stat.BEST_COMBO) >= 100 },
        Achievement("streak_3", "Warming Up", "Keep a 3-day streak", Rarity.COMMON, "🕯️") { bestStreak(it) >= 3 },
        Achievement("streak_7", "Week Warrior", "Keep a 7-day streak", Rarity.RARE, "🗓️") { bestStreak(it) >= 7 },
        Achievement("streak_30", "Monthly Machine", "Keep a 30-day streak", Rarity.EPIC, "🏆") { bestStreak(it) >= 30 },
        Achievement("streak_100", "Centurion", "Keep a 100-day streak", Rarity.LEGENDARY, "👑") { bestStreak(it) >= 100 },
        Achievement("words_50", "Collector", "Start learning 50 words", Rarity.COMMON, "📚") { stat(it, Stat.WORDS_INTRODUCED) >= 50 },
        Achievement("words_100", "Wordsmith", "Start learning 100 words", Rarity.RARE, "🖋️") { stat(it, Stat.WORDS_INTRODUCED) >= 100 },
        Achievement("words_250", "Walking Dictionary", "Start learning 250 words", Rarity.EPIC, "📖") { stat(it, Stat.WORDS_INTRODUCED) >= 250 },
        Achievement("words_500", "Polyglot", "Start learning 500 words", Rarity.LEGENDARY, "🌏") { stat(it, Stat.WORDS_INTRODUCED) >= 500 },
        Achievement("perfect_1", "Flawless", "Finish a review of 10+ cards without an Again", Rarity.RARE, "💎") { stat(it, Stat.PERFECT_SESSIONS) >= 1 },
        Achievement("perfect_10", "Perfectionist", "10 flawless reviews", Rarity.EPIC, "💠") { stat(it, Stat.PERFECT_SESSIONS) >= 10 },
        Achievement("typist_100", "Keyboard Hero", "Type 100 answers correctly", Rarity.RARE, "⌨️") { stat(it, Stat.TYPED_CORRECT) >= 100 },
        Achievement("typist_1000", "Speed Demon", "Type 1,000 answers correctly", Rarity.LEGENDARY, "🚀") { stat(it, Stat.TYPED_CORRECT) >= 1000 },
        Achievement("night_owl", "Night Owl", "Study after 11 pm", Rarity.COMMON, "🦉") { it.hour >= 23 && stat(it, Stat.ANSWERS) >= 1 },
        Achievement("early_bird", "Early Bird", "Study before 7 am", Rarity.COMMON, "🐓") { it.hour < 7 && stat(it, Stat.ANSWERS) >= 1 },
        Achievement("bilingual", "Bilingual", "Meet your Bikol and Tagalog goals on the same day", Rarity.RARE, "🗣️") { it.goalsMetToday.size >= Deck.entries.size },
        Achievement("marathon", "Marathon", "Answer 100 cards in one day", Rarity.EPIC, "🏃") { it.answersToday >= 100 },
        Achievement("xp_1000", "Rising", "Earn 1,000 XP", Rarity.COMMON, "⭐") { it.profile.xp >= 1_000 },
        Achievement("xp_10000", "Star Power", "Earn 10,000 XP", Rarity.EPIC, "🌟") { it.profile.xp >= 10_000 },
        Achievement("level_10", "Estudyante", "Reach level 10", Rarity.RARE, "🎓") { Levels.levelOf(it.profile.xp) >= 10 },
        Achievement("level_30", "Maestro", "Reach level 30", Rarity.LEGENDARY, "🧙") { Levels.levelOf(it.profile.xp) >= 30 },
        Achievement("chests_10", "Treasure Hunter", "Open 10 chests", Rarity.RARE, "🗝️") { stat(it, Stat.CHESTS_OPENED) >= 10 },
        Achievement("quests_25", "Questmaster", "Complete 25 daily quests", Rarity.EPIC, "📜") { stat(it, Stat.QUESTS_DONE) >= 25 },
        Achievement("goals_50", "Disciplined", "Meet a daily goal 50 times", Rarity.EPIC, "🎯") { stat(it, Stat.GOALS_MET) >= 50 },
    )

    private val byId = all.associateBy { it.id }

    fun byId(id: String): Achievement? = byId[id]

    /** Achievements newly earned in [context], in list order. */
    fun newlyUnlocked(context: AchievementContext): List<Achievement> =
        all.filter { it.id !in context.profile.achievements && it.unlocked(context) }
}
