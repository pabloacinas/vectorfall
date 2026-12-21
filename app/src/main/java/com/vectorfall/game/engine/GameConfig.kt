package com.vectorfall.game.engine

object GameConfig {
    const val TARGET_FPS = 60
    const val FIXED_DT = 1f / TARGET_FPS
    const val MAX_FRAME_DT = 0.05f

    // Default logical arena dimensions (maps override with larger multi-zone sizes)
    const val ARENA_WIDTH = 2200f
    const val ARENA_HEIGHT = 1240f

    // Default grid resolution for spring-mass deformation
    const val GRID_COLS = 36
    const val GRID_ROWS = 21

    // Pre-allocated object pool capacities
    const val MAX_ENEMIES = 180
    const val MAX_PLAYER_BULLETS = 280
    const val MAX_ENEMY_BULLETS = 200
    const val MAX_PARTICLES = 900
    const val MAX_PICKUPS = 110
    const val MAX_MINES = 56
    const val MAX_FLOAT_TEXTS = 64
    const val MAX_SPAWN_PORTALS = 56

    // Player base stats
    const val PLAYER_RADIUS = 22f
    const val PLAYER_BASE_SPEED = 475f
    const val PLAYER_BASE_FIRE_INTERVAL = 0.135f
    const val PLAYER_BASE_DAMAGE = 18f
    const val PLAYER_DASH_DURATION = 0.20f
    const val PLAYER_DASH_SPEED_MULT = 3.2f
    const val PLAYER_DASH_COOLDOWN = 1.95f
    const val PLAYER_DASH_INVULN_EXTRA = 0.14f
    const val PLAYER_HURT_INVULN = 1.25f
    const val PLAYER_BASE_LIVES = 3
    const val PLAYER_BASE_SHIELD = 2
    const val PLAYER_BASE_BOMBS = 2
    const val PLAYER_BASE_MAGNET = 185f
    const val PLAYER_START_ESSENCE = 500

    // Gamepad deadzone default
    const val DEFAULT_DEADZONE = 0.16f
}
