package com.vectorfall.game.engine

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.maps.*
import com.vectorfall.game.weapons.*
import kotlin.math.hypot

class Training(private val g: GameEngine) {
    var step = 0
        private set
    var elapsed = 0f
        private set
    var reloaded = false
    var grenadeHit = false
    private var dodged = false
    private var charging = false
    private var hurt = false
    fun onHit() { hurt = true }
    var waveStarted = false
        private set
    private val p get() = g.player
    private val gun get() = p.weapons[0]
    private val bench get() = g.map.interactables.first { it.kind == InteractableKind.WORKBENCH }
    private val supply get() = g.map.interactables.first { it.kind == InteractableKind.SUPPLY }

    val x get() = when (step) {
        1 -> 710f
        5 -> 1070f
        6 -> 1282f
        7 -> bench.x
        9 -> if (p.pos.x > 1304f) 1200f else supply.x
        else -> p.pos.x
    }
    val y get() = when (step) {
        1 -> 690f
        5 -> 690f
        6 -> 480f
        7 -> bench.y
        9 -> if (p.pos.x > 1304f) 480f else supply.y
        else -> p.pos.y
    }

    fun hint(pad: Boolean): String = when (step) {
        1 -> if (pad) "Stick izquierdo • llega a la marca" else "Arrastra en la mitad izquierda hasta la marca"
        2 -> "Apunta con el stick derecho • elimina a los dos infectados"
        3 -> if (pad) "Pulsa el stick derecho para recargar" else "Toca el contador de balas para recargar"
        4 -> if (pad) "Franja roja • esquiva con A" else "Franja roja • pulsa EVADIR durante la embestida"
        5 -> if (pad) "Mantén L1 • apunta con el stick derecho y suelta" else "Mantén GRANADA • arrastra hacia el grupo y suelta"
        6 -> "Abre la Armería Norte • " + (if (pad) "pulsa X" else "toca ABRIR junto a la puerta")
        7 -> if (Mod.MAG in gun.mods) "Recarga hasta llenar el nuevo cargador" else
            "Instala el cargador en la mesa • " + if (pad) "X y luego A" else "toca ACCESORIOS"
        8 -> if (waveStarted) "Sobrevive a la minihorda" else if (pad) "Pulsa Y para equipar el subfusil" else "Toca el arma para cambiar al subfusil"
        else -> "Tregua • vuelve al puesto de suministros para terminar"
    }

    fun allows(a: NearbyAction) = when (step) {
        6 -> a is NearbyAction.Door && a.door.id == 0
        7 -> a is NearbyAction.Station && a.station === bench && Mod.MAG !in gun.mods
        else -> false
    }

    fun begin(n: Int) {
        step = n
        elapsed = 0f
        reloaded = false
        grenadeHit = false
        dodged = false
        charging = false
        hurt = false
        waveStarted = false
        if (n == 0) return
        g.playerBullets.clear()
        g.grenades.clear()
        g.enemies.clear()
        fun target(x: Float, y: Float, speed: Float) =
            g.enemies.obtain()?.init(EnemyType.CHASER,x,y,0.8f,speed)
        when (n) {
            2 -> {
                target(970f,680f,0.28f)
                target(1060f,560f,0.28f)
            }
            3 -> {
                gun.reload = 0f
                gun.magazine = gun.magazine.coerceIn(1,9)
            }
            4,5 -> {
                p.pos.set(710f,690f)
                p.vel.set(0f,0f)
                p.dashCooldown.reset()
                if (n == 4) {
                    p.restorePlate()
                    g.enemies.obtain()?.init(EnemyType.CHARGER,710f,340f,1f,1f)
                } else {
                    p.aimAngle = 0f
                    for (i in -1..1) target(x,y+i*72f,0f)
                }
            }
            6 -> p.essence = g.map.doors.first().cost + Mod.MAG.cost + 300
            8 -> {
                p.equipWeapon(WeaponId.VORTEX_SMG)
                p.swapWeapon()
            }
            9 -> g.intermission = 12f
        }
    }

    fun tick(dt: Float) {
        elapsed += dt
        p.activeWeapon.reserve = p.activeWeapon.maxReserve
        if (p.bombs == 0 && g.grenades.isEmpty()) p.bombs = 2
        when (step) {
            1 -> if (hypot(x-p.pos.x,y-p.pos.y) < 70f) begin(2)
            2 -> if (g.enemies.activeCount == 0) begin(3)
            3 -> if (reloaded) begin(4)
            4 -> {
                var avoided = false
                g.enemies.forEachActive { _,e ->
                    if ((e.isTelegraphing || e.isCharging) && p.isDashing) dodged = true
                    if (charging && !e.isCharging) {
                        avoided = dodged && !hurt
                        dodged = false
                        hurt = false
                    }
                    charging = e.isCharging
                }
                if (avoided) begin(5)
                else if (elapsed > 8f) begin(4)
            }
            5 -> if (grenadeHit) begin(6)
                else if (elapsed > 8f && g.grenades.isEmpty() && !g.input.aiming && hypot(x-p.pos.x,y-p.pos.y) !in 210f..490f) begin(5)
            6 -> if (g.map.doors.first().isOpen) begin(7)
            7 -> if (Mod.MAG in gun.mods && gun.magazine == gun.capacity) begin(8)
            8 -> if (!waveStarted && p.activeWeaponIndex == 1) {
                waveStarted = true
                repeat(6) { g.enemies.obtain()?.init(EnemyType.CHASER,2100f,240f+it*100f,1f,0.6f) }
            } else if (waveStarted && g.enemies.activeCount == 0) begin(9)
            9 -> if (hypot(supply.x-p.pos.x,supply.y-p.pos.y) < 110f) g.finishTraining()
        }
    }
}
