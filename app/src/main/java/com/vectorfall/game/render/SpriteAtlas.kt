package com.vectorfall.game.render

import android.content.Context
import android.graphics.*

/** All bitmaps decoded once, before the game loop starts. */
class SpriteAtlas(private val context: Context) {
    private fun load(name: String) = context.assets.open(name).use { checkNotNull(BitmapFactory.decodeStream(it)) }
    private fun compact(name: String) = context.assets.open(name).use {
        checkNotNull(BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = 2 }))
    }
    private val arsenal = compact("arsenal.png")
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

    fun weapon(c: Canvas, id: Int, x: Float, y: Float, width: Float) {
        val col = id % 2
        val row = id / 2
        val w = arsenal.width / 2
        val h = arsenal.height / 4
        src.set(col*w+5,row*h+2,(col+1)*w-5,(row+1)*h-1)
        val half = width/2
        dst.set(x-half,y-half/4,x+half,y+half/4)
        c.drawBitmap(arsenal,src,dst,paint.apply { alpha = 255 })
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
