package com.vectorfall.game

import com.vectorfall.game.engine.Catalog
import com.vectorfall.game.entities.*
import com.vectorfall.game.input.InputState
import com.vectorfall.game.maps.*
import com.vectorfall.game.waves.ComboSystem
import com.vectorfall.game.weapons.*
import org.junit.Assert.*
import org.junit.Test

class SurvivalTest {
    private val map = ZombieMapState().apply { load(MapId.BUNKER_NEON) }
    private val player = Player().apply { essence = 100000 }
    private fun visit(kind: InteractableKind): MapInteractable {
        val station = map.interactables.first { it.kind == kind }
        player.pos.set(station.x, station.y)
        return station
    }

    @Test fun allMapsHaveReachableSuppliesAndLockedWorkshop() {
        for (id in MapId.entries) {
            map.load(id)
            val supply = visit(InteractableKind.SUPPLY)
            val plate = Catalog.offers(player, supply)[1]
            assertTrue(Catalog.buy(map, player, supply, plate))
            assertEquals(25, player.armor)
            player.armor = 0
            val bench = visit(InteractableKind.WORKBENCH)
            val grip = Catalog.offers(player, bench).first()
            assertFalse(Catalog.buy(map, player, bench, grip))
            map.doors.forEach { map.openDoor(it) }
            assertTrue(Catalog.buy(map, player, bench, grip))
            assertFalse(Catalog.buy(map, player, bench, grip))
            player.activeWeapon.mods.clear()
        }
    }

    @Test fun proximityWallsAndFundsAreCheckedAtConfirmation() {
        val supply = visit(InteractableKind.SUPPLY)
        val offer = Catalog.offers(player, supply)[2]
        player.pos.x += 150f
        assertFalse(Catalog.buy(map, player, supply, offer))
        player.pos.x -= 80f
        map.walls.add(WallRect(supply.x+25, supply.y-60, 10f, 120f))
        assertFalse(Catalog.buy(map, player, supply, offer))
        assertEquals(100000, player.essence)
        player.pos.x = supply.x
        player.essence = 499
        assertFalse(Catalog.buy(map, player, supply, offer))
        assertEquals(499, player.essence)
        assertEquals(2, player.bombs)
    }

    @Test fun repeatWallPurchaseOnlyRefillsOwnedWeapon() {
        val wall = visit(InteractableKind.WALL_WEAPON)
        fun buy() = Catalog.buy(map,player,wall,Catalog.offers(player,wall).single())
        assertTrue(buy())
        assertFalse(buy())
        val owned = player.activeWeapon
        owned.level = 2
        owned.reserve = 0
        player.swapWeapon()
        val before = player.essence
        assertTrue(buy())
        assertEquals(before-1500, player.essence)
        assertEquals(owned.maxReserve, owned.reserve)
        assertEquals(2, owned.level)
        assertFalse(buy())
    }

    @Test fun bankNeedsPowerAndPreservesModsUntilReplacement() {
        map.doors.forEach { map.openDoor(it) }
        val table = visit(InteractableKind.WORKBENCH)
        fun install(m: Mod) = Catalog.buy(map,player,table,Catalog.offers(player,table)[m.ordinal])
        assertTrue(install(Mod.BOUNCE))
        assertFalse(install(Mod.DOUBLE))
        assertTrue(install(Mod.MAG))
        assertEquals(16,player.activeWeapon.capacity)
        val bank = visit(InteractableKind.PACK_A_PUNCH)
        fun upgrade() = Catalog.buy(map,player,bank,Catalog.offers(player,bank).single())
        assertFalse(upgrade())
        map.activatePower()
        val before = player.essence
        repeat(3) { assertTrue(upgrade()) }
        assertFalse(upgrade())
        assertEquals(before - 42500,player.essence)
        assertEquals(52f,player.effectiveDamage(),0.01f)
        player.equipWeapon(WeaponId.TESLA_ARC)
        player.swapWeapon()
        assertEquals(2,player.activeWeapon.mods.size)
        player.equipWeapon(WeaponId.RAY_VECTOR)
        assertEquals(0,player.activeWeapon.level)
        assertTrue(player.activeWeapon.mods.isEmpty())
    }

    @Test fun reloadConservesAmmoAndSwapKeepsInsertedShells() {
        val gun = player.activeWeapon
        gun.magazine = 0
        gun.reserve = 3
        assertFalse(gun.tickReload(1f,false,false))
        assertTrue(gun.tickReload(0.5f,false,false))
        assertEquals(3,gun.magazine)
        assertEquals(0,gun.reserve)
        gun.magazine = 0
        assertTrue(player.needsKnife)
        player.equipWeapon(WeaponId.FRACTAL_SHOTGUN)
        assertFalse(player.needsKnife)
        val shotgun = player.activeWeapon
        shotgun.magazine = 1
        assertTrue(shotgun.tickReload(0.56f,true,false))
        player.swapWeapon()
        assertEquals(0f,shotgun.reload,0f)
        assertEquals(2,shotgun.magazine)
        assertEquals(41,shotgun.reserve)
    }

    @Test fun projectilesRememberEachTargetAndForgetOnReuse() {
        val bullet = Projectile()
        val enemy = Enemy()
        fun spawn() = enemy.init(EnemyType.BRUTE,100f,100f,1f,1f)
        spawn()
        assertTrue(bullet.register(enemy.serial))
        assertFalse(bullet.register(enemy.serial))
        spawn()
        assertTrue(bullet.register(enemy.serial))
        bullet.init(0f,0f,1f,1f,2f,105f,1f,0,false,5)
        assertTrue(bullet.register(enemy.serial))
    }

    @Test fun reviveIsSpentOnceAndHealingWaitsForSafety() {
        player.grantPerk(PerkType.REVIVE)
        player.applyDamage(34,DamageSource.BITE)
        player.recover(6f)
        assertEquals(66,player.health)
        player.recover(1f)
        assertEquals(81,player.health)
        repeat(2) {
            player.invulnTimer = 0f
            player.applyDamage(200,DamageSource.BOSS)
            assertEquals(if (it == 0) 100 else 0, player.health)
        }
        player.reset()
        assertFalse(player.revived)
        assertEquals(0,player.armor)
    }

    @Test fun releaseIsOneShotAndComboResets() {
        val input = InputState()
        input.aiming = true
        input.clearLatches()
        input.releaseGrenade()
        assertTrue(input.bombRequested)
        input.clearLatches()
        input.releaseGrenade()
        assertFalse(input.bombRequested)
        val combo = ComboSystem()
        combo.bonusDecaySeconds = 2f
        combo.reset()
        assertEquals(combo.baseDecaySeconds,combo.maxTimer,0f)
    }
}
