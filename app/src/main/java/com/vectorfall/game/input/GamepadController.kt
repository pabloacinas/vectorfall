package com.vectorfall.game.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.vectorfall.game.engine.GameConfig
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Hardware gamepad support (Xbox, DualSense, 8BitDo, Backbone, etc.).
 * Supports dual analog sticks with radial deadzone, triggers, Dash, Bomb, Interact (X), Swap Weapon (Y), Pause, and menu navigation.
 */
class GamepadController {
    var deadzone: Float = GameConfig.DEFAULT_DEADZONE
    var connected: Boolean = false
        private set

    var leftX: Float = 0f
    var leftY: Float = 0f
    var rightX: Float = 0f
    var rightY: Float = 0f

    private var r2WasDown = false
    private var l2WasDown = false
    private var dpadNavCooldown = false

    fun onGenericMotionEvent(event: MotionEvent, isPlaying: Boolean, out: InputState): Boolean {
        val src = event.source
        if ((src and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (src and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return false
        }
        if (event.action != MotionEvent.ACTION_MOVE) return false
        connected = true

        // Left stick
        val rawLX = event.getAxisValue(MotionEvent.AXIS_X)
        val rawLY = event.getAxisValue(MotionEvent.AXIS_Y)
        applyRadialDeadzone(rawLX, rawLY) { x, y ->
            leftX = x
            leftY = y
        }

        // Right stick (standard Android maps AXIS_Z/AXIS_RZ; some controllers use AXIS_RX/AXIS_RY)
        var rawRX = event.getAxisValue(MotionEvent.AXIS_Z)
        var rawRY = event.getAxisValue(MotionEvent.AXIS_RZ)
        if (abs(rawRX) < 0.02f && abs(rawRY) < 0.02f) {
            rawRX = event.getAxisValue(MotionEvent.AXIS_RX)
            rawRY = event.getAxisValue(MotionEvent.AXIS_RY)
        }
        applyRadialDeadzone(rawRX, rawRY) { x, y ->
            rightX = x
            rightY = y
        }

        // Triggers for Dash (L2) and Bomb (R2)
        val l2 = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val r2 = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))

        if (isPlaying) {
            if (l2 > 0.55f && !l2WasDown) out.dashRequested = true
            if (r2 > 0.55f && !r2WasDown) out.aiming = true
            if (r2 <= 0.55f && r2WasDown) out.releaseGrenade()
        } else {
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val navAxis = when {
                abs(hatX) > 0.5f -> hatX
                abs(hatY) > 0.5f -> hatY
                abs(leftY) > abs(leftX) -> leftY
                else -> leftX
            }
            if (abs(navAxis) > 0.6f && !dpadNavCooldown) {
                out.uiNavDir = if (navAxis > 0f) 1 else -1
                dpadNavCooldown = true
            } else if (abs(navAxis) < 0.25f) {
                dpadNavCooldown = false
            }
        }
        l2WasDown = l2 > 0.55f
        r2WasDown = r2 > 0.55f
        return true
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent, isPlaying: Boolean, out: InputState): Boolean {
        if (event.repeatCount > 0) return false
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
        if (isGamepad) connected = true

        if (isPlaying) {
            return when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_R1,
                KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_SPACE -> {
                    out.dashRequested = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_L1,
                KeyEvent.KEYCODE_BUTTON_B -> {
                    out.aiming = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_R -> {
                    out.reloadRequested = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_X,
                KeyEvent.KEYCODE_E,
                KeyEvent.KEYCODE_F -> {
                    out.interactRequested = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_Y,
                KeyEvent.KEYCODE_Q -> {
                    out.swapWeaponRequested = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_START,
                KeyEvent.KEYCODE_BUTTON_SELECT,
                KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_P -> {
                    out.pauseRequested = true
                    true
                }
                else -> false
            }
        } else {
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> {
                    out.uiNavDir = -1
                    true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    out.uiNavDir = 1
                    true
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    out.uiConfirm = true
                    true
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> {
                    out.uiBack = true
                    true
                }
                else -> false
            }
        }
    }

    private inline fun applyRadialDeadzone(rx: Float, ry: Float, assign: (Float, Float) -> Unit) {
        val mag = hypot(rx, ry)
        if (mag < deadzone) {
            assign(0f, 0f)
        } else {
            val rescaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
            assign(rx / mag * rescaled, ry / mag * rescaled)
        }
    }
}
