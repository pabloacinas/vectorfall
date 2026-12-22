package com.vectorfall.game.lab

import android.content.res.AssetManager
import android.opengl.GLES20.*
import android.opengl.Matrix
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.atan2

/** Reader for generate_assets.py only: root pivots, packed triangles and uniform Z keys. */
internal class KitMesh(assets: AssetManager, name: String) {
    private class Joint(val offset: Int, val count: Int, val pivot: FloatArray) {
        val tracks = arrayOfNulls<FloatArray>(3)
    }

    private val vbo = IntArray(1)
    private val joints: Array<Joint>
    private val durations = FloatArray(3)

    init {
        val bytes = assets.open("models3d/$name.glb").use { it.readBytes() }
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        check(data.getInt(0) == 0x46546c67 && data.getInt(4) == 2)
        val size = data.getInt(12)
        val start = 28 + size
        val doc = JSONObject(String(bytes,20,size,Charsets.UTF_8))
        val accessors = doc.getJSONArray("accessors")
        fun view(a: JSONObject) = doc.getJSONArray("bufferViews").getJSONObject(a.getInt("bufferView"))
        val nodes = doc.getJSONArray("nodes")
        joints = Array(nodes.length()) { i ->
            val node = nodes.getJSONObject(i)
            val pivot = node.getJSONArray("translation")
            val primitive = doc.getJSONArray("meshes").getJSONObject(node.getInt("mesh"))
                .getJSONArray("primitives").getJSONObject(0)
            val pos = accessors.getJSONObject(primitive.getJSONObject("attributes").getInt("POSITION"))
            check(view(pos).getInt("byteStride") == 28 && !primitive.has("indices"))
            Joint(view(pos).getInt("byteOffset"),pos.getInt("count"),FloatArray(3) { pivot.getDouble(it).toFloat() })
        }
        val animations = doc.optJSONArray("animations")
        if (animations != null) for (i in 0 until animations.length()) {
            val animation = animations.getJSONObject(i)
            val clip = listOf("Idle","Walk","Attack").indexOf(animation.getString("name"))
            val channels = animation.getJSONArray("channels")
            for (j in 0 until channels.length()) {
                val channel = channels.getJSONObject(j)
                val sampler = animation.getJSONArray("samplers").getJSONObject(channel.getInt("sampler"))
                val input = accessors.getJSONObject(sampler.getInt("input"))
                durations[clip] = input.getJSONArray("max").getDouble(0).toFloat()
                val keys = accessors.getJSONObject(sampler.getInt("output"))
                val offset = start + view(keys).getInt("byteOffset")
                val joint = joints[channel.getJSONObject("target").getInt("node")]
                joint.tracks[clip] = FloatArray(keys.getInt("count")) {
                    val p = offset + it*16
                    2f * atan2(data.getFloat(p+8),data.getFloat(p+12)) * 57.29578f
                }
            }
        }
        val binary = ByteBuffer.allocateDirect(bytes.size-start)
        binary.put(bytes,start,binary.capacity())
        binary.rewind()
        glGenBuffers(1,vbo,0)
        glBindBuffer(GL_ARRAY_BUFFER,vbo[0])
        glBufferData(GL_ARRAY_BUFFER,binary.capacity(),binary,GL_STATIC_DRAW)
    }

    private val model = FloatArray(16)
    fun draw(uniform: Int, x: Float, z: Float, yaw: Float, clip: Int, time: Float, scale: Float = 1f) {
        glBindBuffer(GL_ARRAY_BUFFER,vbo[0])
        for (joint in joints) {
            Matrix.setIdentityM(model,0)
            Matrix.translateM(model,0,x,0f,z)
            if (yaw != 0f) Matrix.rotateM(model,0,yaw,0f,1f,0f)
            if (scale != 1f) Matrix.scaleM(model,0,scale,scale,scale)
            val p = joint.pivot
            Matrix.translateM(model,0,p[0],p[1],p[2])
            val keys = joint.tracks[clip]
            if (keys != null) {
                val duration = durations[clip]
                val t = (time % duration) / duration * keys.lastIndex
                val i = t.toInt().coerceAtMost(keys.lastIndex-1)
                val degrees = keys[i] + (keys[i+1]-keys[i])*(t-i)
                Matrix.rotateM(model,0,degrees,0f,0f,1f)
            }
            glUniformMatrix4fv(uniform,1,false,model,0)
            glVertexAttribPointer(0,3,GL_FLOAT,false,28,joint.offset)
            glVertexAttribPointer(1,3,GL_FLOAT,false,28,joint.offset+12)
            glVertexAttribPointer(2,4,GL_UNSIGNED_BYTE,true,28,joint.offset+24)
            glDrawArrays(GL_TRIANGLES,0,joint.count)
        }
    }
}
