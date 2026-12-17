package com.bicloglish.core.game

import com.bicloglish.core.study.Deck

/** Lifetime counters. Stored by name, so new ones can be added freely. */
enum class Stat {
    ANSWERS, CORRECT, BEST_COMBO, PERFECT_SESSIONS, SESSIONS, WORDS_INTRODUCED, TYPED_CORRECT,
    GOALS_MET, CHESTS_OPENED, QUESTS_DONE, PRACTICE_ANSWERS,
}

/** Everything the game layer remembers about you. Immutable; the engine returns updated copies. */
data class PlayerProfile(
    val xp: Int = 0,
    /** Unopened chests. */
    val chests: Int = 0,
    /** Streak shields in stock: each saves one missed day. */
    val shields: Int = 0,
    /** Achievement id -> epoch day unlocked. */
    val achievements: Map<String, Long> = emptyMap(),
    val stats: Map<Stat, Int> = emptyMap(),
    val quests: DailyQuests? = null,
    /** Days saved by a shield, per deck. */
    val shieldedDays: Map<Deck, Set<Long>> = emptyMap(),
    /** Answers and XP earned on [today]; reset when the day changes. */
    val today: Long = 0,
    val answersToday: Int = 0,
    val xpToday: Int = 0,
) {
    val level: LevelProgress get() = Levels.progress(xp)

    fun stat(s: Stat): Int = stats[s] ?: 0

    fun withStat(s: Stat, value: Int): PlayerProfile = copy(stats = stats + (s to value))

    fun addStat(s: Stat, by: Int = 1): PlayerProfile = withStat(s, stat(s) + by)

    fun maxStat(s: Stat, value: Int): PlayerProfile = if (value > stat(s)) withStat(s, value) else this

    fun shielded(deck: Deck): Set<Long> = shieldedDays[deck].orEmpty()

    /** Rolls the per-day counters over when [day] is a new day. */
    fun onDay(day: Long): PlayerProfile = if (day == today) this else copy(today = day, answersToday = 0, xpToday = 0)

    companion object {
        const val MAX_SHIELDS = 3
    }
}

/**
 * Line-based text format: `key<TAB>value...`. Unknown lines are skipped, so older and newer
 * versions of the app can read each other's files.
 */
object PlayerProfileCodec {
    fun encode(p: PlayerProfile): String = buildString {
        appendLine("xp\t${p.xp}")
        appendLine("chests\t${p.chests}")
        appendLine("shields\t${p.shields}")
        appendLine("today\t${p.today}\t${p.answersToday}\t${p.xpToday}")
        p.stats.toSortedMap().forEach { (k, v) -> appendLine("stat\t${k.name}\t$v") }
        p.achievements.toSortedMap().forEach { (k, v) -> appendLine("ach\t$k\t$v") }
        p.shieldedDays.forEach { (deck, days) -> days.sorted().forEach { appendLine("shielded\t${deck.code}\t$it") } }
        p.quests?.let { q ->
            appendLine("quests\t${q.day}\t${if (q.chestAwarded) 1 else 0}")
            q.quests.forEach { appendLine("quest\t${it.type.name}\t${it.target}\t${it.progress}\t${it.reward}") }
        }
    }

    fun decode(text: String): PlayerProfile {
        var p = PlayerProfile()
        var questDay: Long? = null
        var chestAwarded = false
        val quests = mutableListOf<Quest>()
        val shielded = mutableMapOf<Deck, MutableSet<Long>>()
        for (raw in text.lineSequence()) {
            val f = raw.trimEnd('\r').split('\t')
            runCatching {
                when (f[0]) {
                    "xp" -> p = p.copy(xp = f[1].toInt())
                    "chests" -> p = p.copy(chests = f[1].toInt())
                    "shields" -> p = p.copy(shields = f[1].toInt())
                    "today" -> p = p.copy(today = f[1].toLong(), answersToday = f[2].toInt(), xpToday = f[3].toInt())
                    "stat" -> Stat.entries.firstOrNull { it.name == f[1] }?.let { p = p.withStat(it, f[2].toInt()) }
                    "ach" -> p = p.copy(achievements = p.achievements + (f[1] to f[2].toLong()))
                    "shielded" -> Deck.fromCode(f[1])?.let { shielded.getOrPut(it) { mutableSetOf() }.add(f[2].toLong()) }
                    "quests" -> { questDay = f[1].toLong(); chestAwarded = f.getOrNull(2) == "1" }
                    "quest" -> QuestType.entries.firstOrNull { it.name == f[1] }
                        ?.let { quests += Quest(it, f[2].toInt(), f[3].toInt(), f[4].toInt()) }
                }
            }
        }
        return p.copy(
            shieldedDays = shielded.mapValues { it.value.toSet() },
            quests = questDay?.let { DailyQuests(it, quests, chestAwarded) },
        )
    }

    /** Keeps whichever profile has more progress; achievements and shielded days are combined. */
    fun merge(a: PlayerProfile, b: PlayerProfile): PlayerProfile {
        val base = if (b.xp > a.xp) b else a
        val other = if (base === a) b else a
        return base.copy(
            achievements = other.achievements + base.achievements,
            stats = (base.stats.keys + other.stats.keys).associateWith { maxOf(base.stat(it), other.stat(it)) },
            shieldedDays = Deck.entries.associateWith { base.shielded(it) + other.shielded(it) }.filterValues { it.isNotEmpty() },
        )
    }
}
