package com.vectorfall.game

import com.vectorfall.game.entities.Player
import com.vectorfall.game.upgrades.UpgradeId
import com.vectorfall.game.upgrades.UpgradeManager
import com.vectorfall.game.waves.ComboSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class UpgradeManagerTest {

    @Test
    fun catalogHasAtLeast8Upgrades_andRollChoicesReturns3Unique() {
        assertTrue(UpgradeId.entries.size >= 8)
        val mgr = UpgradeManager()
        val choices = mgr.rollChoices(Random(123))
        assertEquals(3, choices.size)
        assertEquals(3, choices.toSet().size)
    }

    @Test
    fun applyUpgrade_stacksAndModifiesPlayerAndComboStats() {
        val mgr = UpgradeManager()
        val player = Player().apply { reset() }
        val combo = ComboSystem()

        val initialInterval = player.fireInterval
        val initialDamage = player.bulletDamage
        val initialDashCd = player.dashCooldown.duration

        mgr.applyUpgrade(UpgradeId.FIRE_RATE, player, combo)
        mgr.applyUpgrade(UpgradeId.MULTI_SHOT, player, combo)
        mgr.applyUpgrade(UpgradeId.DAMAGE_UP, player, combo)
        mgr.applyUpgrade(UpgradeId.DASH_BOOST, player, combo)
        mgr.applyUpgrade(UpgradeId.MAGNET_COMBO, player, combo)

        assertTrue(player.fireInterval < initialInterval)
        assertEquals(1, player.extraProjectiles)
        assertTrue(player.bulletDamage > initialDamage)
        assertTrue(player.dashCooldown.duration < initialDashCd)
        assertEquals(1, player.dashShockwaveLevel)
        assertEquals(1.5f, combo.bonusDecaySeconds, 1e-4f)
        assertEquals(5, mgr.totalUpgradesPicked())
    }
}
