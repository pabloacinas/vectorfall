package com.vectorfall.game.render3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.atan2

/**
 * Pure Kotlin parser for VECTORFALL's narrow glTF 2.0 binary (.glb) profile:
 * - Stride 28 (legacy lab kits): position float3 + normal float3 + linear RGBA8
 * - Stride 36 (full-game textured kits): position float3 + normal float3 + linear RGBA8 + TEXCOORD_0 float2
 * - Root-pivoted rigid joints and uniform local-Z quaternion animation tracks (Idle, Walk, Attack).
 *
 * Uses a minimal built-in JSON parser so it runs cleanly in both Android and plain JVM unit tests.
 */
class GlbJoint(
    val name: String,
    val byteOffset: Int,
    val vertexCount: Int,
    val byteStride: Int,
    val hasTexCoords: Boolean,
    val pivotX: Float,
    val pivotY: Float,
    val pivotZ: Float
) {
    /** Keyframe Z-rotation angles in degrees for clips: 0=Idle, 1=Walk, 2=Attack. */
    val tracks = arrayOfNulls<FloatArray>(3)

    fun sampleDegrees(clip: Int, duration: Float, time: Float): Float {
        val keys = tracks.getOrNull(clip) ?: return 0f
        if (keys.isEmpty() || duration <= 0f) return 0f
        if (keys.size == 1) return keys[0]
        val wrapped = ((time % duration) + duration) % duration
        val t = (wrapped / duration) * keys.lastIndex
        val i = t.toInt().coerceIn(0, keys.lastIndex - 1)
        return keys[i] + (keys[i + 1] - keys[i]) * (t - i)
    }
}

class GlbData(
    val joints: Array<GlbJoint>,
    val durations: FloatArray,
    val animationNames: Set<String>,
    val binBytes: ByteArray,
    val binStart: Int,
    val binLength: Int
) {
    val totalTriangles: Int
        get() {
            var sum = 0
            for (j in joints) sum += j.vertexCount / 3
            return sum
        }

    val hasTexCoords: Boolean
        get() = joints.isNotEmpty() && joints.all { it.hasTexCoords }

    companion object {
        private const val GLB_MAGIC = 0x46546c67
        private const val GLB_VERSION = 2
        private const val CLIP_NAMES_0 = "Idle"
        private const val CLIP_NAMES_1 = "Walk"
        private const val CLIP_NAMES_2 = "Attack"

        fun parse(bytes: ByteArray): GlbData {
            check(bytes.size >= 28) { "GLB too small: ${bytes.size}" }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            check(buf.getInt(0) == GLB_MAGIC) { "Invalid GLB magic" }
            check(buf.getInt(4) == GLB_VERSION) { "Unsupported GLB version: ${buf.getInt(4)}" }
            val jsonLength = buf.getInt(12)
            val binStart = 28 + jsonLength
            check(binStart <= bytes.size) { "GLB JSON chunk overflows file" }

            val jsonText = String(bytes, 20, jsonLength, Charsets.UTF_8)
            @Suppress("UNCHECKED_CAST")
            val doc = MiniJson.parse(jsonText) as Map<String, Any?>

            @Suppress("UNCHECKED_CAST")
            val accessors = doc["accessors"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val bufferViews = doc["bufferViews"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val meshes = doc["meshes"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val nodes = doc["nodes"] as List<Map<String, Any?>>

            val joints = Array(nodes.size) { i ->
                val node = nodes[i]
                val name = node["name"] as String
                @Suppress("UNCHECKED_CAST")
                val pivot = node["translation"] as List<Double>
                val meshIndex = (node["mesh"] as Double).toInt()
                @Suppress("UNCHECKED_CAST")
                val prims = meshes[meshIndex]["primitives"] as List<Map<String, Any?>>
                val prim = prims[0]
                check(!prim.containsKey("indices")) { "Indexed primitives are not supported" }
                @Suppress("UNCHECKED_CAST")
                val attrs = prim["attributes"] as Map<String, Any?>
                val posAcc = accessors[(attrs["POSITION"] as Double).toInt()]
                val posView = bufferViews[(posAcc["bufferView"] as Double).toInt()]
                val stride = (posView["byteStride"] as Double).toInt()
                val hasUv = attrs.containsKey("TEXCOORD_0")
                check(stride == 28 || (stride == 36 && hasUv)) {
                    "Expected 28-byte (no UV) or 36-byte (with TEXCOORD_0) vertex stride, got stride=$stride hasUv=$hasUv"
                }
                val offset = (posView["byteOffset"] as Double).toInt()
                val count = (posAcc["count"] as Double).toInt()
                GlbJoint(
                    name = name,
                    byteOffset = offset,
                    vertexCount = count,
                    byteStride = stride,
                    hasTexCoords = hasUv,
                    pivotX = pivot[0].toFloat(),
                    pivotY = pivot[1].toFloat(),
                    pivotZ = pivot[2].toFloat()
                )
            }

            val durations = FloatArray(3)
            val animNames = LinkedHashSet<String>()
            @Suppress("UNCHECKED_CAST")
            val animations = doc["animations"] as? List<Map<String, Any?>>
            if (animations != null) {
                for (anim in animations) {
                    val animName = anim["name"] as String
                    animNames.add(animName)
                    val clip = when (animName) {
                        CLIP_NAMES_0 -> 0
                        CLIP_NAMES_1 -> 1
                        CLIP_NAMES_2 -> 2
                        else -> continue
                    }
                    @Suppress("UNCHECKED_CAST")
                    val samplers = anim["samplers"] as List<Map<String, Any?>>
                    @Suppress("UNCHECKED_CAST")
                    val channels = anim["channels"] as List<Map<String, Any?>>
                    for (ch in channels) {
                        val sampler = samplers[(ch["sampler"] as Double).toInt()]
                        val inputAcc = accessors[(sampler["input"] as Double).toInt()]
                        @Suppress("UNCHECKED_CAST")
                        val maxList = inputAcc["max"] as List<Double>
                        durations[clip] = maxList[0].toFloat()

                        val outAcc = accessors[(sampler["output"] as Double).toInt()]
                        val outView = bufferViews[(outAcc["bufferView"] as Double).toInt()]
                        val keyCount = (outAcc["count"] as Double).toInt()
                        val offset = binStart + (outView["byteOffset"] as Double).toInt()

                        @Suppress("UNCHECKED_CAST")
                        val target = ch["target"] as Map<String, Any?>
                        val nodeIdx = (target["node"] as Double).toInt()
                        joints[nodeIdx].tracks[clip] = FloatArray(keyCount) { k ->
                            val p = offset + k * 16
                            val qz = buf.getFloat(p + 8)
                            val qw = buf.getFloat(p + 12)
                            2f * atan2(qz, qw) * 57.29578f
                        }
                    }
                }
            }

            return GlbData(
                joints = joints,
                durations = durations,
                animationNames = animNames,
                binBytes = bytes,
                binStart = binStart,
                binLength = bytes.size - binStart
            )
        }
    }
}

private class MiniJson(private val s: String) {
    private var i = 0

    private fun skipWs() {
        while (i < s.length && s[i] <= ' ') i++
    }

    private fun parseValue(): Any? {
        skipWs()
        if (i >= s.length) error("Unexpected end of JSON")
        return when (s[i]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> { i += 4; true }
            'f' -> { i += 5; false }
            'n' -> { i += 4; null }
            else -> parseNumber()
        }
    }

    private fun parseObject(): Map<String, Any?> {
        i++
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (s[i] == '}') { i++; return map }
        while (true) {
            skipWs()
            val key = parseString()
            skipWs()
            check(s[i] == ':')
            i++
            map[key] = parseValue()
            skipWs()
            when (s[i++]) {
                ',' -> continue
                '}' -> return map
                else -> error("Expected ',' or '}' in JSON object at $i")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        i++
        val list = ArrayList<Any?>()
        skipWs()
        if (s[i] == ']') { i++; return list }
        while (true) {
            list.add(parseValue())
            skipWs()
            when (s[i++]) {
                ',' -> continue
                ']' -> return list
                else -> error("Expected ',' or ']' in JSON array at $i")
            }
        }
    }

    private fun parseString(): String {
        i++
        val sb = StringBuilder()
        while (i < s.length) {
            val ch = s[i++]
            if (ch == '"') return sb.toString()
            if (ch == '\\') {
                val esc = s[i++]
                when (esc) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        val code = s.substring(i, i + 4).toInt(16)
                        sb.append(code.toChar())
                        i += 4
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        error("Unterminated JSON string")
    }

    private fun parseNumber(): Double {
        val start = i
        while (i < s.length) {
            val c = s[i]
            if (c in '0'..'9' || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') i++
            else break
        }
        return s.substring(start, i).toDouble()
    }

    companion object {
        fun parse(text: String): Any? = MiniJson(text).parseValue()
    }
}
