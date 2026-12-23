package com.vectorfall.game.render

import android.content.Context
import android.graphics.*

/** All bitmaps decoded once, before the game loop starts. */
class SpriteAtlas(private val context: Context) {
    private fun load(name: String) = context.assets.open(name).use { checkNotNull(BitmapFactory.decodeStream(it)) }
    private fun compact(name: String) = context.assets.open(name).use {
        checkNotNull(BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = 2 }))
    }
    private val arsenal3d = load("ui_weapons_3d.png")
    private val stations3d = load("ui_stations_3d.png")
    private val gear = load("sector-kit.png")
    private val props = compact("props.png")
    private val ground = load("ground-kit.png")
    private val emblems = compact("emblems.png")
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

    /** Renders the 3D Blender weapon icon matching [WeaponId.ordinal] (0..6) or knife (7). */
    fun weapon(c: Canvas, id: Int, x: Float, y: Float, width: Float) {
        val clamped = id.coerceIn(0, 7)
        val col = clamped % 2
        val row = clamped / 2
        val w = arsenal3d.width / 2
        val h = arsenal3d.height / 4
        src.set(col * w + 2, row * h + 2, (col + 1) * w - 2, (row + 1) * h - 2)
        val halfW = width * 0.5f
        val halfH = halfW * 0.5f
        dst.set(x - halfW, y - halfH, x + halfW, y + halfH)
        c.drawBitmap(arsenal3d, src, dst, paint.apply { alpha = 255 })
    }

    /** Renders the 3D Blender station icon matching [InteractableKind.ordinal] (0..11). */
    fun station3d(c: Canvas, kindOrdinal: Int, x: Float, y: Float, side: Float) {
        val clamped = kindOrdinal.coerceIn(0, 11)
        val col = clamped % 4
        val row = clamped / 4
        val w = stations3d.width / 4
        val h = stations3d.height / 3
        src.set(col * w + 2, row * h + 2, (col + 1) * w - 2, (row + 1) * h - 2)
        val r = side * 0.5f
        dst.set(x - r, y - r, x + r, y + r)
        c.drawBitmap(stations3d, src, dst, paint.apply { alpha = 255 })
    }

    fun gear(c: Canvas, id: Int, x: Float, y: Float, side: Float, alpha: Int = 255) =
        tile(c,gear,id,x,y,side,alpha)

    fun detail(c: Canvas, id: Int, x: Float, y: Float, side: Float, alpha: Int = 255) =
        tile(c,ground,id,x,y,side,alpha)

    fun badge(c: Canvas, id: Int, x: Float, y: Float, side: Float) =
        tile(c,emblems,id,x,y,side,255)

    private fun tile(c: Canvas, image: Bitmap, id: Int, x: Float, y: Float, side: Float, alpha: Int) {
        val col = id % 4
        val row = id / 4
        src.set(image.width*col/4+2,image.height*row/4+2,image.width*(col+1)/4-2,image.height*(row+1)/4-2)
        val r = side/2
        dst.set(x-r,y-r,x+r,y+r)
        paint.alpha = alpha
        c.drawBitmap(image,src,dst,paint)
    }

    fun draw(c: Canvas, row: Int, frame: Int, x: Float, y: Float, side: Float, alpha: Int = 255) {
        src.set(frame * 128, row * 128, frame * 128 + 128, row * 128 + 128)
        val r = side * 0.5f
        dst.set(x - r, y - r, x + r, y + r)
        paint.alpha = alpha
        c.drawBitmap(sheet, src, dst, paint)
    }
}
