package com.vectorfall.game

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.Player
import com.vectorfall.game.waves.WaveDirector
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.WeaponId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WeaponsAndPerksTest {

    @Test
    fun playerWeaponSlots_equipSwapAndPackAPunchScaleStats() {
        val p = Player().apply { reset() }
        assertEquals(WeaponId.PULSE_PISTOL, p.activeWeapon.id)
        assertFalse(p.hasSecondaryWeapon)

        p.equipWeapon(WeaponId.TESLA_ARC)
        assertTrue(p.hasSecondaryWeapon)
        assertEquals(WeaponId.TESLA_ARC, p.activeWeapon.id)

        val baseDmg = p.effectiveDamage()
        val baseChains = p.effectiveChainTargets()
        val baseInterval = p.effectiveFireInterval()

        p.activeWeapon.packAPunched = true
        assertTrue(p.effectiveDamage() == baseDmg * 1.4f)
        assertTrue(p.effectiveChainTargets() == baseChains)
        assertTrue(p.effectiveFireInterval() == baseInterval)
        assertEquals(WeaponId.TESLA_ARC.papName + " 1", p.activeWeapon.activeName)

        // Swap back to starter pistol
        assertTrue(p.swapWeapon())
        assertEquals(WeaponId.PULSE_PISTOL, p.activeWeapon.id)
    }

    @Test
    fun mysteryBox_neverRollsStarterPistolOrCurrentWeapon() {
        val rng = Random(99)
        repeat(50) {
            val rolled = WeaponId.rollMysteryBox(rng, WeaponId.VORTEX_SMG)
            assertNotEquals(WeaponId.PULSE_PISTOL, rolled)
            assertNotEquals(WeaponId.VORTEX_SMG, rolled)
        }
    }

    @Test
    fun perks_applyDistinctBonusesAndPreventDuplicates() {
        val p = Player().apply { reset() }
        val initHealth = p.maxHealth
        val initSpeed = p.moveSpeed
        val initInterval = p.effectiveFireInterval()
        val initDmg = p.effectiveDamage()
        val initPellets = p.effectiveProjectileCount()

        assertTrue(p.grantPerk(PerkType.JUGGER_CORE))
        assertFalse(p.grantPerk(PerkType.JUGGER_CORE))
        assertTrue(p.maxHealth > initHealth)
        assertEquals(p.maxHealth, p.health)

        assertTrue(p.grantPerk(PerkType.SPEED_FLUX))
        assertTrue(p.effectiveFireInterval() == initInterval)

        assertTrue(p.grantPerk(PerkType.DOUBLE_PULSE))
        assertTrue(p.effectiveDamage() > initDmg)
        assertTrue(p.effectiveProjectileCount() == initPellets)

        assertTrue(p.grantPerk(PerkType.STAMIN_DRIVE))
        assertTrue(p.moveSpeed > initSpeed)
        assertEquals(4, p.perkCount())
    }

    @Test
    fun waveDirector_handlesHellhoundRoundsBrutesPhantomsAndRotatingBosses() {
        val dir = WaveDirector()
        val w4 = dir.buildPlan(4)
        val w5 = dir.buildPlan(5)
        val w6 = dir.buildPlan(6)
        val w7 = dir.buildPlan(7)
        val w10 = dir.buildPlan(10)
        val w15 = dir.buildPlan(15)

        assertTrue(w4.isHellhoundWave)
        assertFalse(w5.isHellhoundWave)
        assertTrue(w6.unlockedTypes.contains(EnemyType.BRUTE))
        assertTrue(w7.unlockedTypes.contains(EnemyType.PHANTOM))

        assertEquals(0, w5.bossVariant)
        assertEquals(1, w10.bossVariant)
        assertEquals(2, w15.bossVariant)
    }
}
