package com.vectorfall.game.engine

object GameConfig {
    const val TARGET_FPS = 60
    const val FIXED_DT = 1f / TARGET_FPS
    const val MAX_FRAME_DT = 0.05f

    // Logical arena dimensions (16:9 widescreen, scaled cleanly to any landscape screen)
    const val ARENA_WIDTH = 2200f
    const val ARENA_HEIGHT = 1240f

    // Grid resolution for spring-mass deformation
    const val GRID_COLS = 36
    const val GRID_ROWS = 21

    // Pre-allocated object pool capacities
    const val MAX_ENEMIES = 160
    const val MAX_PLAYER_BULLETS = 220
    const val MAX_ENEMY_BULLETS = 180
    const val MAX_PARTICLES = 640
    const val MAX_PICKUPS = 96
    const val MAX_MINES = 48
    const val MAX_FLOAT_TEXTS = 48
    const val MAX_SPAWN_PORTALS = 48

    // Player base stats
    const val PLAYER_RADIUS = 22f
    const val PLAYER_BASE_SPEED = 470f
    const val PLAYER_BASE_FIRE_INTERVAL = 0.135f
    const val PLAYER_BASE_DAMAGE = 18f
    const val PLAYER_DASH_DURATION = 0.19f
    const val PLAYER_DASH_SPEED_MULT = 3.15f
    const val PLAYER_DASH_COOLDOWN = 2.0f
    const val PLAYER_DASH_INVULN_EXTRA = 0.12f
    const val PLAYER_HURT_INVULN = 1.25f
    const val PLAYER_BASE_LIVES = 3
    const val PLAYER_BASE_SHIELD = 2
    const val PLAYER_BASE_BOMBS = 2
    const val PLAYER_BASE_MAGNET = 175f

    // Gamepad deadzone default
    const val DEFAULT_DEADZONE = 0.16f
}
