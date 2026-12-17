package com.bicloglish.core.game

import kotlin.random.Random

/** What's inside a chest. [rarity] drives how big the opening effect is. */
sealed interface ChestReward {
    val rarity: Rarity

    data class Xp(val amount: Int, override val rarity: Rarity) : ChestReward
    data class Shield(val count: Int) : ChestReward { override val rarity = Rarity.EPIC }
}

object Chests {
    /** Weighted loot table. Shields only drop while you have room for one. */
    fun roll(random: Random, canHoldShield: Boolean): ChestReward {
        val r = random.nextInt(100)
        return when {
            r < 50 -> ChestReward.Xp(50 + random.nextInt(4) * 10, Rarity.COMMON)
            r < 78 -> ChestReward.Xp(120 + random.nextInt(5) * 20, Rarity.RARE)
            r < 92 -> if (canHoldShield) ChestReward.Shield(1) else ChestReward.Xp(300, Rarity.EPIC)
            r < 98 -> ChestReward.Xp(400 + random.nextInt(3) * 50, Rarity.EPIC)
            else -> ChestReward.Xp(1_000, Rarity.LEGENDARY)
        }
    }
}
