package com.vectorfall.game.input

/**
 * Unified frame input combining touch twin-sticks, Zombies action buttons, and hardware gamepad.
 */
class InputState {
    var moveX: Float = 0f
    var moveY: Float = 0f
    var aimX: Float = 0f
    var aimY: Float = 0f
    var isFiring: Boolean = false

    // One-shot latched actions consumed per fixed physics tick
    var dashRequested: Boolean = false
    var reloadRequested = false
    var aiming = false
    var throwAngle: Float? = null
    fun releaseGrenade() {
        if (aiming) bombRequested = true
        aiming = false
    }
    var bombRequested: Boolean = false
    var pauseRequested: Boolean = false
    var interactRequested: Boolean = false
    var swapWeaponRequested: Boolean = false

    // UI tap/navigation events
    var uiTapPending: Boolean = false
    var uiTapX: Float = 0f
    var uiTapY: Float = 0f

    // Gamepad UI navigation latches
    var uiNavDir: Int = 0      // -1 left/up, +1 right/down
    var uiConfirm: Boolean = false
    var uiBack: Boolean = false

    fun clearLatches() {
        dashRequested = false
        reloadRequested = false
        if (!aiming) throwAngle = null
        bombRequested = false
        pauseRequested = false
        interactRequested = false
        swapWeaponRequested = false
        uiTapPending = false
        uiNavDir = 0
        uiConfirm = false
        uiBack = false
    }
}
