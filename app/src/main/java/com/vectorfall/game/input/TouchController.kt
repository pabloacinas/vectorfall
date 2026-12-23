package com.vectorfall.game.input

import android.graphics.RectF
import android.view.MotionEvent
import kotlin.math.hypot

/**
 * Multi-touch virtual twin-stick controller + ergonomic Dash / Bomb / Swap / Contextual Interact / Pause buttons.
 * Floating sticks appear where the player touches on the left/right halves.
 */
class TouchController {
    var screenW: Float = 1920f
    var screenH: Float = 1080f

    // Virtual stick state (exposed for HUD rendering)
    var leftPointerId: Int = -1
    var leftOriginX: Float = 0f
    var leftOriginY: Float = 0f
    var leftKnobX: Float = 0f
    var leftKnobY: Float = 0f
    var leftAxisX: Float = 0f
    var leftAxisY: Float = 0f

    var rightPointerId: Int = -1
    var rightOriginX: Float = 0f
    var rightOriginY: Float = 0f
    var rightKnobX: Float = 0f
    var rightKnobY: Float = 0f
    var rightAxisX: Float = 0f
    var rightAxisY: Float = 0f

    var stickRadius: Float = 110f

    // HUD button hitboxes (updated on resize)
    val dashBtnRect = RectF()
    val reloadBtnRect = RectF()
    private var grenadeId = -1
    private var originX = 0f
    private var originY = 0f
    val bombBtnRect = RectF()
    val pauseBtnRect = RectF()
    val swapWeaponBtnRect = RectF()
    val interactBtnRect = RectF()

    @Volatile var interactVisible: Boolean = false
    @Volatile var swapVisible: Boolean = false

    var dashPressedVisual: Boolean = false
    var bombPressedVisual: Boolean = false
    var swapPressedVisual: Boolean = false
    var interactPressedVisual: Boolean = false

    fun resize(w: Float, h: Float) {
        screenW = w
        screenH = h
        stickRadius = (h * 0.125f).coerceIn(h * 0.11f, 150f)

        val btnSize = (h * 0.132f).coerceIn(h * 0.115f, 144f)
        val margin = (h * 0.036f).coerceIn(h * 0.028f, 44f)

        // Pause top-right
        val pauseSize = (h * 0.092f).coerceIn(h * 0.082f, 104f)
        pauseBtnRect.set(w - margin - pauseSize, margin, w - margin, margin + pauseSize)

        // Dash bottom-right, Bomb above Dash
        dashBtnRect.set(
            w - margin - btnSize,
            h - margin - btnSize,
            w - margin,
            h - margin
        )
        bombBtnRect.set(
            w - margin - btnSize,
            h - margin * 1.45f - btnSize * 2f,
            w - margin,
            h - margin * 1.45f - btnSize
        )

        // Compact weapon swap pill to the left of Dash
        val swapW = (h * 0.23f).coerceIn(h * 0.20f, 240f)
        val swapH = (h * 0.092f).coerceIn(h * 0.082f, 102f)
        swapWeaponBtnRect.set(
            dashBtnRect.left - margin * 0.65f - swapW,
            h - margin - swapH,
            dashBtnRect.left - margin * 0.65f,
            h - margin
        )

        reloadBtnRect.set(swapWeaponBtnRect)
        reloadBtnRect.offset(0f, -swapH - margin * 0.28f)
        // Contextual Zombies Interact pill (bottom-center) — only active near doors/stations
        val intW = (w * 0.26f).coerceIn(w * 0.22f, 480f)
        val intH = (h * 0.112f).coerceIn(h * 0.098f, 118f)
        interactBtnRect.set(
            w * 0.5f - intW * 0.5f,
            h - margin - intH,
            w * 0.5f + intW * 0.5f,
            h - margin
        )
    }

    fun reset() {
        grenadeId = -1
        leftPointerId = -1
        rightPointerId = -1
        leftAxisX = 0f
        leftAxisY = 0f
        rightAxisX = 0f
        rightAxisY = 0f
        dashPressedVisual = false
        bombPressedVisual = false
        swapPressedVisual = false
        interactPressedVisual = false
    }

    fun onTouchEvent(event: MotionEvent, isPlaying: Boolean, out: InputState): Boolean {
        val actionMasked = event.actionMasked
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        if (!isPlaying) {
            if (actionMasked == MotionEvent.ACTION_DOWN) {
                out.uiTapPending = true
                out.uiTapX = event.x
                out.uiTapY = event.y
            }
            reset()
            return true
        }

        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(actionIndex)
                val y = event.getY(actionIndex)

                // Check HUD buttons first
                if (pauseBtnRect.contains(x, y)) {
                    out.pauseRequested = true
                    return true
                }
                if (interactVisible && interactBtnRect.contains(x, y)) {
                    out.interactRequested = true
                    interactPressedVisual = true
                    return true
                }
                if (dashBtnRect.contains(x, y)) {
                    out.dashRequested = true
                    dashPressedVisual = true
                    return true
                }
                if (bombBtnRect.contains(x, y)) {
                    grenadeId = pointerId
                    originX = x
                    originY = y
                    out.aiming = true
                    out.throwAngle = null
                    bombPressedVisual = true
                    return true
                }
                if (reloadBtnRect.contains(x,y)) {
                    out.reloadRequested = true
                    return true
                }
                if (swapVisible && swapWeaponBtnRect.contains(x, y)) {
                    out.swapWeaponRequested = true
                    swapPressedVisual = true
                    return true
                }

                // Assign floating virtual twin-sticks
                if (x < screenW * 0.5f && leftPointerId == -1) {
                    leftPointerId = pointerId
                    leftOriginX = x
                    leftOriginY = y
                    leftKnobX = x
                    leftKnobY = y
                    leftAxisX = 0f
                    leftAxisY = 0f
                } else if (x >= screenW * 0.5f && rightPointerId == -1) {
                    rightPointerId = pointerId
                    rightOriginX = x
                    rightOriginY = y
                    rightKnobX = x
                    rightKnobY = y
                    rightAxisX = 0f
                    rightAxisY = 0f
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    if (id == grenadeId && hypot(y-originY,x-originX) > stickRadius * 0.12f) {
                        out.throwAngle = kotlin.math.atan2(y-originY,x-originX)
                    }
                    if (id == leftPointerId) {
                        updateStick(x, y, true)
                    } else if (id == rightPointerId) {
                        updateStick(x, y, false)
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                dashPressedVisual = false
                if (pointerId == grenadeId) {
                    if (actionMasked != MotionEvent.ACTION_CANCEL) out.releaseGrenade()
                    grenadeId = -1
                    bombPressedVisual = false
                }
                swapPressedVisual = false
                interactPressedVisual = false
                if (actionMasked == MotionEvent.ACTION_CANCEL) {
                    out.aiming = false
                    reset()
                } else if (pointerId == leftPointerId) {
                    leftPointerId = -1
                    leftAxisX = 0f
                    leftAxisY = 0f
                } else if (pointerId == rightPointerId) {
                    rightPointerId = -1
                    rightAxisX = 0f
                    rightAxisY = 0f
                }
            }
        }
        return true
    }

    private fun updateStick(x: Float, y: Float, isLeft: Boolean) {
        val ox = if (isLeft) leftOriginX else rightOriginX
        val oy = if (isLeft) leftOriginY else rightOriginY
        var dx = x - ox
        var dy = y - oy
        val dist = hypot(dx, dy)
        if (dist > stickRadius && dist > 1e-4f) {
            dx = dx / dist * stickRadius
            dy = dy / dist * stickRadius
        }
        val nx = (dx / stickRadius).coerceIn(-1f, 1f)
        val ny = (dy / stickRadius).coerceIn(-1f, 1f)
        val dead = 0.12f
        val mag = hypot(nx, ny)
        val fx = if (mag < dead) 0f else nx
        val fy = if (mag < dead) 0f else ny

        if (isLeft) {
            leftKnobX = ox + dx
            leftKnobY = oy + dy
            leftAxisX = fx
            leftAxisY = fy
        } else {
            rightKnobX = ox + dx
            rightKnobY = oy + dy
            rightAxisX = fx
            rightAxisY = fy
        }
    }
}
