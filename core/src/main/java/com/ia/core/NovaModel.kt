package com.ia.core

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

private const val MAGIC = 0x4E4F5643

class NovaModel private constructor(
    private val block: Int,
    private val width: Int,
    private val heads: Int,
    private val letters: IntArray,
    private val letterTable: FloatArray,
    private val positionTable: FloatArray,
    private val layers: List<Layer>,
    private val finalScale: FloatArray,
    private val finalShift: FloatArray,
    private val outWeight: FloatArray,
    private val outBias: FloatArray
) {
    private class Layer(
        val scale1: FloatArray,
        val shift1: FloatArray,
        val inWeight: FloatArray,
        val inBias: FloatArray,
        val outWeight: FloatArray,
        val outBias: FloatArray,
        val scale2: FloatArray,
        val shift2: FloatArray,
        val upWeight: FloatArray,
        val upBias: FloatArray,
        val downWeight: FloatArray,
        val downBias: FloatArray
    )

    private class Cache(size: Int) {
        val keys = FloatArray(size)
        val values = FloatArray(size)
    }

    private val numbers = HashMap<Int, Int>().apply { letters.forEachIndexed { i, letter -> put(letter, i) } }

    private fun linear(x: FloatArray, weight: FloatArray, bias: FloatArray, from: Int = 0, count: Int = bias.size): FloatArray {
        val columns = x.size
        return FloatArray(count) { o ->
            val row = (from + o) * columns
            var sum = bias[from + o]
            for (i in 0 until columns) sum += weight[row + i] * x[i]
            sum
        }
    }

    private fun normalize(x: FloatArray, scale: FloatArray, shift: FloatArray): FloatArray {
        var mean = 0f
        for (value in x) mean += value
        mean /= x.size
        var variance = 0f
        for (value in x) variance += (value - mean) * (value - mean)
        val deviation = sqrt(variance / x.size + 1e-5f)
        return FloatArray(x.size) { (x[it] - mean) / deviation * scale[it] + shift[it] }
    }

    private fun attend(layer: Layer, cache: Cache, x: FloatArray, position: Int): FloatArray {
        val query = linear(x, layer.inWeight, layer.inBias, 0, width)
        linear(x, layer.inWeight, layer.inBias, width, width).copyInto(cache.keys, position * width)
        linear(x, layer.inWeight, layer.inBias, 2 * width, width).copyInto(cache.values, position * width)
        val size = width / heads
        val mixed = FloatArray(width)
        val scores = FloatArray(position + 1)
        for (head in 0 until heads) {
            val start = head * size
            var top = Float.NEGATIVE_INFINITY
            for (t in 0..position) {
                var sum = 0f
                val row = t * width + start
                for (i in 0 until size) sum += query[start + i] * cache.keys[row + i]
                scores[t] = sum / sqrt(size.toFloat())
                if (scores[t] > top) top = scores[t]
            }
            var total = 0f
            for (t in 0..position) {
                scores[t] = exp(scores[t] - top)
                total += scores[t]
            }
            for (t in 0..position) {
                val share = scores[t] / total
                val row = t * width + start
                for (i in 0 until size) mixed[start + i] += share * cache.values[row + i]
            }
        }
        return linear(mixed, layer.outWeight, layer.outBias)
    }

    private fun gelu(x: Float): Float = 0.5f * x * (1f + tanh(0.7978846f * (x + 0.044715f * x * x * x)))

    private fun step(letter: Int, position: Int, caches: List<Cache>): FloatArray {
        val x = FloatArray(width) { letterTable[letter * width + it] + positionTable[position * width + it] }
        for ((index, layer) in layers.withIndex()) {
            val attention = attend(layer, caches[index], normalize(x, layer.scale1, layer.shift1), position)
            for (i in 0 until width) x[i] += attention[i]
            val wide = linear(normalize(x, layer.scale2, layer.shift2), layer.upWeight, layer.upBias)
            for (i in wide.indices) wide[i] = gelu(wide[i])
            val narrow = linear(wide, layer.downWeight, layer.downBias)
            for (i in 0 until width) x[i] += narrow[i]
        }
        return linear(normalize(x, finalScale, finalShift), outWeight, outBias)
    }

    private fun caches(): List<Cache> = layers.map { Cache(block * width) }

    private fun encode(text: String): List<Int> =
        text.codePoints().toArray().toList().mapNotNull { numbers[it] }

    fun scores(text: String): FloatArray {
        val caches = caches()
        var result = FloatArray(0)
        encode(text).take(block).forEachIndexed { position, letter -> result = step(letter, position, caches) }
        return result
    }

    private fun pick(scores: FloatArray, temperature: Float): Int {
        val best = scores.indices.sortedByDescending { scores[it] }.take(20)
        val top = scores[best.first()]
        val chances = best.map { exp((scores[it] - top) / temperature) }
        var point = Random.nextFloat() * chances.sum()
        for (i in best.indices) {
            point -= chances[i]
            if (point <= 0f) return best[i]
        }
        return best.last()
    }

    fun answer(question: String, temperature: Float = 0.2f): String {
        val prompt = encode("Tú: ${question.take(100)}\nNova: ")
        if (prompt.isEmpty()) return ""
        val caches = caches()
        var scores = FloatArray(0)
        prompt.forEachIndexed { position, letter -> scores = step(letter, position, caches) }
        val result = StringBuilder()
        var position = prompt.size
        while (position < block) {
            val letter = pick(scores, temperature)
            result.appendCodePoint(letters[letter])
            if ("Tú:" in result) break
            scores = step(letter, position, caches)
            position++
        }
        return result.toString().substringBefore("Tú:").trim()
    }

    companion object {
        fun load(stream: InputStream): NovaModel {
            val input = DataInputStream(stream.buffered(65536))
            require(input.readInt() == MAGIC) { "No es un archivo nova.bin" }
            val block = input.readInt()
            val width = input.readInt()
            val heads = input.readInt()
            val count = input.readInt()
            val size = input.readInt()
            val bytes = input.readInt()
            require(
                block in 16..1024 && width in 8..512 && heads in 1..16 && width % heads == 0 &&
                    count in 1..12 && size in 2..5000 && bytes in 2..20000
            ) { "Modelo dañado" }
            val text = ByteArray(bytes).also { input.readFully(it) }
            val letters = String(text, Charsets.UTF_8).codePoints().toArray()
            require(letters.size == size) { "Modelo dañado" }
            fun read(length: Int): FloatArray {
                val raw = ByteArray(length * 4).also { input.readFully(it) }
                val result = FloatArray(length)
                ByteBuffer.wrap(raw).asFloatBuffer().get(result)
                return result
            }
            val letterTable = read(size * width)
            val positionTable = read(block * width)
            val layers = List(count) {
                Layer(
                    read(width), read(width),
                    read(3 * width * width), read(3 * width),
                    read(width * width), read(width),
                    read(width), read(width),
                    read(4 * width * width), read(4 * width),
                    read(4 * width * width), read(width)
                )
            }
            return NovaModel(
                block, width, heads, letters, letterTable, positionTable, layers,
                read(width), read(width), read(size * width), read(size)
            )
        }
    }
}
