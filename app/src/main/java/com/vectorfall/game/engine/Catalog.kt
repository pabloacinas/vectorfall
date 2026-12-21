package com.vectorfall.game.engine

import com.vectorfall.game.entities.Player
import com.vectorfall.game.maps.*
import com.vectorfall.game.weapons.*

class Offer(val name: String, val cost: Int, val detail: String, val blocked: String?, val apply: () -> Unit)

object Catalog {
    fun offers(p: Player, st: MapInteractable, training: Boolean = false): List<Offer> {
        val w = p.activeWeapon
        fun ammo(slot: WeaponSlot) = Offer("Munición", slot.ammoPrice,
            slot.activeName + " • Reserva " + slot.reserve + " → " + slot.maxReserve,
            if (slot.reserve == slot.maxReserve) "Reserva llena" else null) { slot.reserve = slot.maxReserve }
        return when (st.kind) {
            InteractableKind.SUPPLY -> listOf(ammo(w),
                Offer("Placa",500,"+25 de blindaje",if (p.armor >= p.maxArmor) "Blindaje completo" else null) { p.restorePlate() },
                Offer("Granada",500,"+1 carga",if (p.bombs >= p.maxBombs) "Sin espacio" else null) { p.bombs++ })
            InteractableKind.WALL_WEAPON -> {
                val id = requireNotNull(st.weaponId)
                val owned = p.weapons.take(if (p.hasSecondaryWeapon) 2 else 1).find { it.id == id }
                listOf(if (owned != null) ammo(owned) else Offer(id.displayName,id.wallCost,
                    if (p.hasSecondaryWeapon) "Sustituye " + w.activeName + " y sus mejoras" else id.category,
                    null) { p.equipWeapon(id) })
            }
            InteractableKind.PACK_A_PUNCH -> listOf(Offer("Potencia " + (w.level+1).coerceAtMost(3),
                listOf(5000,12500,25000).getOrElse(w.level) { 0 },
                "Daño base ×" + WeaponSlot.power[(w.level+1).coerceAtMost(3)],
                if (w.level >= 3) "Nivel máximo" else null) { w.level++ })
            InteractableKind.PERK_MACHINE -> {
                val first = requireNotNull(st.perkType)
                listOf(first, PerkType.entries[first.ordinal+4]).map {
                    Offer(it.title,it.cost,it.description,when {
                        p.hasPerk(it) -> "Ya equipada"
                        p.perkCount() >= 4 -> "Límite de cuatro ventajas"
                        else -> null
                    }) { p.grantPerk(it) }
                }
            }
            InteractableKind.WORKBENCH -> Mod.entries.filter { !training || it == Mod.MAG }.map { mod ->
                val replaced = if (w.mods.size == 2) w.mods.first() else null
                val blocked = when {
                    mod in w.mods -> "Ya instalado"
                    mod.special && w.id !in listOf(WeaponId.PULSE_PISTOL,WeaponId.VORTEX_SMG) -> "Solo pistola o subfusil"
                    mod.special && w.mods.any { it.special && it != replaced } -> "Incompatible con " + w.mods.last().title
                    else -> null
                }
                val effect = if (mod == Mod.MAG) "Capacidad " + w.capacity + " → " + w.capacityWith(true) else mod.effect
                Offer(mod.title,mod.cost,effect + if (replaced != null) " • Sustituye " + replaced.title + " sin reembolso" else "",blocked) {
                    if (replaced != null) w.mods.removeAt(0)
                    w.mods.add(mod)
                    if (w.magazine > w.capacity) {
                        w.reserve = minOf(w.maxReserve,w.reserve+w.magazine-w.capacity)
                        w.magazine = w.capacity
                    }
                    w.reload = 0f
                }
            }
            else -> emptyList()
        }
    }

    fun buy(map: ZombieMapState, p: Player, station: MapInteractable, shown: Offer, training: Boolean = false): Boolean {
        val action = map.findNearestAction(p.pos.x,p.pos.y,p.essence)
        if (action !is NearbyAction.Station || action.station !== station || !action.available) return false
        val row = offers(p,station,training).find { it.name == shown.name && it.cost == shown.cost && it.detail == shown.detail } ?: return false
        if (row.blocked != null || p.essence < row.cost) return false
        row.apply()
        p.essence -= row.cost
        return true
    }
}
