package com.vectorfall.game.render

import android.content.Context
import android.graphics.*

/** All bitmaps decoded once, before the game loop starts. */
class SpriteAtlas(private val context: Context) {
    private fun load(name: String) = context.assets.open(name).use { checkNotNull(BitmapFactory.decodeStream(it)) }
    private val props = load("props.png")
    val sectors = load("sectors.png")
    val cover = load("cover.png")
    val materials = load("surfaces.png").let { source ->
        val width = source.width / 3
        Array(3) { Bitmap.createBitmap(source, width * it + 5, 0, width - 10, source.height) }
    }
    val floors = Array(3) { load("floor$it.jpg") }
    private val sheet = load("operators.png")
    private val src = Rect()
    private val dst = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun prop(c: Canvas, theme: Int, id: Int, x: Float, y: Float, w: Float, h: Float, alpha: Int = 255) {
        val width = props.width / 3
        val height = props.height / 3
        src.set(id * width + 2, theme * height + 2, (id + 1) * width - 2, (theme + 1) * height - 2)
        dst.set(x, y, x + w, y + h)
        paint.alpha = alpha
        c.drawBitmap(props, src, dst, paint)
    }

    fun draw(c: Canvas, row: Int, frame: Int, x: Float, y: Float, side: Float, alpha: Int = 255) {
        src.set(frame * 128, row * 128, frame * 128 + 128, row * 128 + 128)
        val r = side * 0.5f
        dst.set(x - r, y - r, x + r, y + r)
        paint.alpha = alpha
        c.drawBitmap(sheet, src, dst, paint)
    }
}
