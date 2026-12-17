package com.bicloglish.core.game

import kotlin.random.Random

/** Kinds of daily quest. [targets] are the possible sizes; [rewardPerUnit] scales the XP reward. */
enum class QuestType(val targets: List<Int>, val baseReward: Int) {
    ANSWER(listOf(20, 30, 50), 40),
    CORRECT(listOf(15, 25, 40), 50),
    COMBO(listOf(8, 12, 20), 60),
    TYPED(listOf(10, 15, 25), 50),
    NEW_WORDS(listOf(3, 5, 8), 40),
    MEET_GOAL(listOf(1), 50),
    BOTH_GOALS(listOf(1), 90),
    EARN_XP(listOf(150, 250, 400), 50),
    PRACTICE(listOf(15, 25), 40),
    PERFECT(listOf(1), 80);

    fun describe(target: Int): String = when (this) {
        ANSWER -> "Answer $target cards"
        CORRECT -> "Get $target answers right"
        COMBO -> "Reach a $target combo"
        TYPED -> "Type $target answers correctly"
        NEW_WORDS -> "Learn $target new words"
        MEET_GOAL -> "Meet a daily goal"
        BOTH_GOALS -> "Meet both daily goals"
        EARN_XP -> "Earn $target XP"
        PRACTICE -> "Answer $target free-practice cards"
        PERFECT -> "Finish a flawless review (10+ cards)"
    }
}

data class Quest(val type: QuestType, val target: Int, val progress: Int = 0, val reward: Int) {
    val done: Boolean get() = progress >= target
    val title: String get() = type.describe(target)
    val fraction: Float get() = (progress.toFloat() / target).coerceIn(0f, 1f)
}

data class DailyQuests(val day: Long, val quests: List<Quest>, val chestAwarded: Boolean = false) {
    val allDone: Boolean get() = quests.isNotEmpty() && quests.all { it.done }
}

object Quests {
    const val PER_DAY = 3

    /** Today's three quests: the same for the whole day, different kinds, harder sizes pay more. */
    fun forDay(day: Long): DailyQuests {
        val random = Random(day * 7919 + 17)
        val picked = QuestType.entries.shuffled(random).take(PER_DAY)
        return DailyQuests(day, picked.map { type ->
            val tier = random.nextInt(type.targets.size)
            Quest(type, type.targets[tier], 0, type.baseReward + tier * type.baseReward / 2)
        })
    }
}
