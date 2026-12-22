package com.vectorfall.game.maps

import com.vectorfall.game.maps.InteractableKind.*
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.WeaponId

/** One cell is 320 world units. Dots are inaccessible. Only marked seams can open. */
internal class SectorLayout(private val m: ZombieMapState) {
    private lateinit var grid: List<String>
    private lateinit var names: Array<out String>
    private val cell = 320f
    private fun center(i: Int) = cell * (i + 0.5f)
    private fun zone(x: Int, y: Int) = grid.getOrNull(y)?.getOrNull(x)?.digitToIntOrNull() ?: -1

    fun build() {
        when (m.mapId) {
            MapId.BUNKER_NEON -> depot()
            MapId.HYPERION_LABYRINTH -> helix()
            MapId.VECTOR_CATACOMBS -> crypt()
        }
        check(grid.size * cell == m.height && grid.all { it.length * cell == m.width })
        for (y in grid.indices) {
            var x = 0
            while (x < grid[y].length) {
                val id = zone(x,y)
                val left = x
                while (x < grid[y].length && zone(x,y) == id) {
                    if (id >= 0) {
                        boundary(x,y,true)
                        boundary(x,y,false)
                    }
                    x++
                }
                val w = (x-left)*cell
                if (id < 0) m.walls.add(WallRect(left*cell,y*cell,w,cell,void = true))
                else m.zones.add(ZoneInfo(id,names[id],left*cell,y*cell,w,cell))
            }
        }
    }

    private fun boundary(x: Int, y: Int, right: Boolean) {
        val other = if (right) zone(x+1,y) else zone(x,y+1)
        if (other < 0 || other == zone(x,y)) return
        val cx = center(x) + if (right) 160 else 0
        val cy = center(y) + if (right) 0 else 160
        if (m.doors.any { it.centerX == cx && it.centerY == cy }) return
        val w = if (right) 40f else cell
        val h = if (right) cell else 40f
        m.walls.add(WallRect(cx-w/2,cy-h/2,w,h))
    }

    private fun gate(x: Int, y: Int, right: Boolean, label: String, cost: Int) {
        val a = zone(x,y)
        val b = if (right) zone(x+1,y) else zone(x,y+1)
        check(a >= 0 && b >= 0 && a != b)
        m.doors.add(DoorBarrier(m.doors.size, if (right) (x+1)*cell-20 else x*cell,
            if (right) y*cell else (y+1)*cell-20, if (right) 40f else cell,
            if (right) cell else 40f,cost,minOf(a,b),maxOf(a,b),label))
    }

    private fun station(kind: InteractableKind, x: Int, y: Int, label: String, cost: Int = 0,
                        power: Boolean = false, perk: PerkType? = null, gun: WeaponId? = null) {
        val id = zone(x,y)
        check(id >= 0) { "$label ($x,$y)" }
        val cx = center(x)
        val cy = center(y)
        m.interactables.add(MapInteractable(m.interactables.size,kind,cx,cy,48f,id,cost,label,power,perk,gun,
            cx-150f,cy-150f,300f,300f,m.playerSpawn.x,m.playerSpawn.y))
    }

    private fun dispenser(x: Int, y: Int, perk: PerkType) =
        station(PERK_MACHINE,x,y,perk.title,perk.cost,zone(x,y)!=0,perk)
    private fun gun(x: Int,y: Int,w: WeaponId) = station(WALL_WEAPON,x,y,w.displayName,w.wallCost,gun=w)
    private fun vents(vararg sites: Pair<Int,Int>) {
        for ((x,y) in sites) {
            check(zone(x,y) >= 0)
            m.spawnPoints.add(SpawnPoint(center(x),center(y),zone(x,y)))
        }
    }

    private fun cover(x: Int,y: Int,art: Int,side: Float = 132f) {
        check(zone(x,y) >= 0)
        m.walls.add(WallRect(center(x)-side/2,center(y)-side/2,side,side,true,art))
    }

    private fun depot() {
        names = arrayOf("HANGAR 17","ARMERÍA NORTE","GENERADORES","PATIO DE BLINDADOS","MUELLE DE CARGA","POLVORÍN")
        grid = listOf(
            "000011111..333..",
            "00001111133333..",
            "0000111113333333",
            "0000222..3333333",
            "000022222333..55",
            "000022222333..55",
            ".00.222244444455",
            ".000002244444455",
            "....0022..4444..")
        m.playerSpawn.set(620f,960f)
        gate(3,1,true,names[1],1000)
        gate(3,4,true,names[2],1250)
        gate(6,2,false,"PASO DE SERVICIO",2000)
        gate(8,1,true,names[3],2250)
        gate(8,4,true,"PUERTA DEL PATIO",2000)
        gate(5,7,true,"RAMPA SUR",1200)
        gate(7,6,true,names[4],2000)
        gate(10,5,false,"ANDÉN",2000)
        gate(14,3,false,names[5],2500)
        gate(13,7,true,"ACCESO DE CARGA",2000)
        gun(0,0,WeaponId.VORTEX_SMG)
        gun(0,5,WeaponId.FRACTAL_SHOTGUN)
        gun(6,5,WeaponId.HYPERION_RAILGUN)
        gun(15,6,WeaponId.PLASMA_LAUNCHER)
        dispenser(3,3,PerkType.SPEED_FLUX)
        dispenser(7,0,PerkType.JUGGER_CORE)
        dispenser(4,5,PerkType.DOUBLE_PULSE)
        dispenser(12,2,PerkType.STAMIN_DRIVE)
        station(POWER_SWITCH,10,3,"GENERADOR")
        station(PACK_A_PUNCH,5,6,"BANCO DE ARMAS",5000,true)
        station(MYSTERY_BOX,5,0,"CAJÓN",1250)
        station(LASER_TRAP,4,2,"BARRERA ELÉCTRICA",1000,true)
        station(LASER_TRAP,11,6,"CERCO DE CARGA",1000,true)
        station(TELEPORTER,15,4,"RETORNO AL HANGAR",500,true)
        station(SUPPLY,0,3,"SUMINISTROS")
        station(SUPPLY,9,7,"SUMINISTROS")
        station(SALVAGE,2,5,"ALIJO MILITAR")
        station(SALVAGE,14,7,"ALIJO MILITAR")
        station(WORKBENCH,4,1,"ACCESORIOS")
        cover(1,1,8,178f); cover(1,3,8,172f); cover(3,0,9); cover(1,4,9,170f); cover(3,7,8)
        cover(7,2,9); cover(5,4,8); cover(7,5,9); cover(11,1,8,198f)
        cover(13,3,8,194f); cover(10,5,9); cover(12,7,9); cover(14,5,8)
        vents(0 to 1,3 to 2,0 to 4,1 to 5,2 to 7,5 to 8,4 to 0,8 to 2,
            4 to 4,6 to 8,8 to 5,11 to 0,15 to 2,9 to 4,8 to 7,13 to 6,15 to 7,14 to 4)
    }

    private fun helix() {
        names = arrayOf("TRIAJE","PASARELA NORTE","PASARELA SUR","CÁMARA DEL NÚCLEO","TURBINAS","CULTIVOS")
        grid = listOf(
            "....111111....",
            "..1111111111..",
            ".0011....1144.",
            "000..3333..444",
            "000..3333..444",
            "000553..333444",
            "000..3333..444",
            ".002233332244.",
            "..2222222222..",
            "....222222....")
        m.playerSpawn.set(center(1),center(4))
        gate(2,2,true,names[1],1000)
        gate(2,7,true,names[2],1000)
        gate(2,5,true,names[5],1500)
        gate(4,5,true,names[3],2250)
        gate(6,7,false,"ESCLUSA SUR",2000)
        gate(10,2,true,names[4],2250)
        gate(10,7,true,"TURBINA SUR",2250)

        gate(10,5,true,"DESCONTAMINACIÓN",2000)
        gun(0,4,WeaponId.VORTEX_SMG)
        gun(4,1,WeaponId.FRACTAL_SHOTGUN)
        gun(8,8,WeaponId.PLASMA_LAUNCHER)
        dispenser(2,4,PerkType.STAMIN_DRIVE)
        dispenser(4,8,PerkType.JUGGER_CORE)
        dispenser(8,4,PerkType.DOUBLE_PULSE)
        dispenser(12,6,PerkType.SPEED_FLUX)
        station(POWER_SWITCH,12,4,"GENERADOR")
        station(PACK_A_PUNCH,5,6,"BANCO DE ARMAS",5000,true)
        station(MYSTERY_BOX,8,0,"CAJÓN",1250)
        station(LASER_TRAP,11,3,"ARCO TESLA",1000,true)
        station(TELEPORTER,7,3,"RETORNO A TRIAJE",500,true)
        station(TELEPORTER,13,5,"RETORNO A TRIAJE",500,true)
        station(SUPPLY,1,3,"SUMINISTROS")
        station(SUPPLY,11,8,"SUMINISTROS")
        station(CRYO,1,6,"PURGA CRIOGÉNICA",450)
        station(CRYO,7,7,"PURGA CRIOGÉNICA",450)
        station(CRYO,9,1,"PURGA CRIOGÉNICA",450)
        station(WORKBENCH,6,1,"ACCESORIOS")
        cover(0,5,10,158f); cover(2,5,10,132f); cover(2,3,11); cover(2,6,11); cover(5,0,10)
        cover(8,1,11); cover(6,4,10,186f); cover(7,6,10); cover(12,3,11)
        cover(11,5,10); cover(5,9,11); cover(9,8,10)
        vents(0 to 3,1 to 2,1 to 5,0 to 6,2 to 7,3 to 1,7 to 0,11 to 1,
            2 to 8,6 to 9,10 to 8,5 to 3,8 to 7,13 to 3,13 to 6,12 to 7,4 to 5,9 to 5)
    }

    private fun crypt() {
        names = arrayOf("NAVE DE LOS CAÍDOS","CATACUMBAS","RELICARIO","SANTUARIO NORTE","FORJA SUBTERRÁNEA","CAMPANARIO","PANTEÓN")
        grid = listOf(
            "......333......",
            "......333..555.",
            "..11.333335555.",
            ".111133333..55.",
            ".11..00000..22.",
            "1111.00000.2222",
            "1111100.0022222",
            "1111.00000.2222",
            ".66..00000..22.",
            ".66..44444.222.",
            ".666644444..22.",
            "..666.444......",
            "......444......")
        m.playerSpawn.set(center(7),center(5))
        gate(4,6,true,names[1],1250)
        gate(9,6,true,names[2],1250)
        gate(7,3,false,names[3],1000)
        gate(7,8,false,names[4],1500)
        gate(9,2,true,names[5],2000)
        gate(12,3,false,"ESCALERA ESTE",2000)
        gate(1,7,false,names[6],2000)
        gate(4,10,true,"PASO DE CENIZA",2000)
        gate(4,3,true,"PASO DEL MONJE",2000)
        gun(5,5,WeaponId.FRACTAL_SHOTGUN)
        gun(9,7,WeaponId.VORTEX_SMG)
        gun(7,0,WeaponId.HYPERION_RAILGUN)
        gun(5,10,WeaponId.PLASMA_LAUNCHER)
        dispenser(1,3,PerkType.JUGGER_CORE)
        dispenser(13,9,PerkType.SPEED_FLUX)
        dispenser(5,2,PerkType.DOUBLE_PULSE)
        dispenser(9,2,PerkType.STAMIN_DRIVE)
        station(POWER_SWITCH,0,6,"GENERADOR")
        station(PACK_A_PUNCH,7,12,"BANCO DE ARMAS",5000,true)
        station(MYSTERY_BOX,14,6,"CAJÓN",1250)
        station(LASER_TRAP,3,6,"ARCO ABISAL",1000,true)
        station(LASER_TRAP,11,6,"ARCO ABISAL",1000,true)
        station(TELEPORTER,12,1,"RETORNO A LA NAVE",500,true)
        station(TELEPORTER,2,11,"RETORNO A LA NAVE",500,true)
        station(SUPPLY,7,8,"SUMINISTROS")
        station(SUPPLY,12,7,"SUMINISTROS")
        station(BRAZIER,6,6,"BRASERO VOTIVO",600)
        station(BRAZIER,2,9,"BRASERO VOTIVO",600)
        station(BRAZIER,12,3,"BRASERO VOTIVO",600)
        station(WORKBENCH,7,2,"ACCESORIOS")
        cover(6,4,15,168f); cover(8,4,15,168f); cover(6,7,12); cover(8,7,12)
        cover(2,3,12); cover(1,5,13); cover(2,7,15); cover(3,10,12)
        cover(11,2,13); cover(13,5,12); cover(13,7,12); cover(12,9,15)
        cover(6,1,13); cover(8,1,13); cover(6,10,13); cover(8,10,12)
        vents(5 to 4,9 to 4,5 to 8,9 to 8,8 to 6,3 to 2,0 to 5,0 to 7,12 to 4,
            14 to 5,14 to 7,12 to 10,6 to 0,8 to 0,9 to 3,5 to 9,8 to 12,13 to 1,1 to 10)
    }
}
