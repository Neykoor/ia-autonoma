package com.ia.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

private const val CONTEXT = 24
private const val DIM = 16
private const val HIDDEN = 160
private const val INPUT = CONTEXT * DIM
private const val MAGIC = 0x4E4F5641

class TinyModel private constructor(private val letters: String) {
    private val size = letters.length
    private val numbers = letters.withIndex().associate { it.value to it.index }
    private val embedding = FloatArray(size * DIM)
    private val first = FloatArray(HIDDEN * INPUT)
    private val firstBias = FloatArray(HIDDEN)
    private val second = FloatArray(size * HIDDEN)
    private val secondBias = FloatArray(size)
    private val weights = listOf(embedding, first, firstBias, second, secondBias)

    private fun number(letter: Char): Int = numbers[letter] ?: numbers.getValue(' ')

    private fun forward(window: IntArray, input: FloatArray, hidden: FloatArray, output: FloatArray) {
        for (i in 0 until CONTEXT) {
            embedding.copyInto(input, i * DIM, window[i] * DIM, window[i] * DIM + DIM)
        }
        for (h in 0 until HIDDEN) {
            var sum = firstBias[h]
            val row = h * INPUT
            for (i in 0 until INPUT) sum += first[row + i] * input[i]
            hidden[h] = tanh(sum)
        }
        var top = Float.NEGATIVE_INFINITY
        for (o in 0 until size) {
            var sum = secondBias[o]
            val row = o * HIDDEN
            for (h in 0 until HIDDEN) sum += second[row + h] * hidden[h]
            output[o] = sum
            top = max(top, sum)
        }
        var total = 0f
        for (o in 0 until size) {
            output[o] = exp(output[o] - top)
            total += output[o]
        }
        for (o in 0 until size) output[o] /= total
    }

    fun train(text: String, steps: Int, progress: (Int, Float) -> Boolean) {
        require(text.length > CONTEXT) { "Falta texto para entrenar" }
        val data = IntArray(text.length) { number(text[it]) }
        val gradients = weights.map { FloatArray(it.size) }
        val (dEmbedding, dFirst, dFirstBias, dSecond, dSecondBias) = gradients
        val means = weights.map { FloatArray(it.size) }
        val squares = weights.map { FloatArray(it.size) }
        val input = FloatArray(INPUT)
        val hidden = FloatArray(HIDDEN)
        val output = FloatArray(size)
        val dHidden = FloatArray(HIDDEN)
        val dInput = FloatArray(INPUT)
        val window = IntArray(CONTEXT)
        val space = number(' ')
        val batch = 16
        var meanDecay = 1f
        var squareDecay = 1f
        for (step in 1..steps) {
            gradients.forEach { it.fill(0f) }
            var loss = 0f
            repeat(batch) {
                val position = Random.nextInt(data.size)
                for (i in 0 until CONTEXT) {
                    val at = position - CONTEXT + i
                    window[i] = if (at < 0) space else data[at]
                }
                forward(window, input, hidden, output)
                val target = data[position]
                loss -= ln(max(output[target], 1e-9f))
                output[target] -= 1f
                dHidden.fill(0f)
                for (o in 0 until size) {
                    val error = output[o] / batch
                    dSecondBias[o] += error
                    val row = o * HIDDEN
                    for (h in 0 until HIDDEN) {
                        dSecond[row + h] += error * hidden[h]
                        dHidden[h] += error * second[row + h]
                    }
                }
                dInput.fill(0f)
                for (h in 0 until HIDDEN) {
                    val error = dHidden[h] * (1f - hidden[h] * hidden[h])
                    dFirstBias[h] += error
                    val row = h * INPUT
                    for (i in 0 until INPUT) {
                        dFirst[row + i] += error * input[i]
                        dInput[i] += error * first[row + i]
                    }
                }
                for (i in 0 until CONTEXT) {
                    val row = window[i] * DIM
                    for (d in 0 until DIM) dEmbedding[row + d] += dInput[i * DIM + d]
                }
            }
            meanDecay *= 0.9f
            squareDecay *= 0.999f
            val rate = 0.004f * sqrt(1f - squareDecay) / (1f - meanDecay)
            for (group in weights.indices) {
                val weight = weights[group]
                val gradient = gradients[group]
                val mean = means[group]
                val square = squares[group]
                for (i in weight.indices) {
                    mean[i] = 0.9f * mean[i] + 0.1f * gradient[i]
                    square[i] = 0.999f * square[i] + 0.001f * gradient[i] * gradient[i]
                    weight[i] -= rate * mean[i] / (sqrt(square[i]) + 1e-7f)
                }
            }
            if ((step % 100 == 0 || step == steps) && !progress(step, loss / batch)) return
        }
    }

    fun answer(question: String, length: Int = 200, temperature: Float = 0.4f): String {
        val window = IntArray(CONTEXT) { number(' ') }
        fun push(value: Int) {
            window.copyInto(window, 0, 1, CONTEXT)
            window[CONTEXT - 1] = value
        }
        "\nTú: $question\nNova: ".forEach { push(number(it)) }
        val input = FloatArray(INPUT)
        val hidden = FloatArray(HIDDEN)
        val output = FloatArray(size)
        val result = StringBuilder()
        while (result.length < length) {
            forward(window, input, hidden, output)
            var total = 0.0
            val chances = DoubleArray(size) {
                val chance = Math.pow(output[it].toDouble(), 1.0 / temperature)
                total += chance
                chance
            }
            var pick = Random.nextDouble() * total
            var chosen = 0
            while (chosen < size - 1 && pick >= chances[chosen]) {
                pick -= chances[chosen]
                chosen++
            }
            if (letters[chosen] == '\n') break
            result.append(letters[chosen])
            push(chosen)
        }
        return result.toString().trim()
    }

    fun save(stream: OutputStream) {
        val out = DataOutputStream(stream.buffered())
        out.writeInt(MAGIC)
        out.writeUTF(letters)
        weights.forEach { group -> group.forEach { out.writeFloat(it) } }
        out.flush()
    }

    companion object {
        fun create(text: String): TinyModel {
            val frequent = text.groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }
                .take(150)
                .map { it.key }
            val model = TinyModel((frequent + listOf(' ', '\n') + "Tú: Nova".toList()).distinct().joinToString(""))
            listOf(model.embedding to 0.5f, model.first to 0.08f, model.second to 0.05f).forEach { (group, scale) ->
                for (i in group.indices) group[i] = (Random.nextFloat() * 2f - 1f) * scale
            }
            return model
        }

        fun load(stream: InputStream): TinyModel {
            val input = DataInputStream(stream.buffered())
            require(input.readInt() == MAGIC) { "No es un modelo de Nova" }
            val letters = input.readUTF()
            require(letters.length in 2..200 && ' ' in letters) { "Modelo dañado" }
            val model = TinyModel(letters)
            model.weights.forEach { group -> for (i in group.indices) group[i] = input.readFloat() }
            return model
        }
    }
}
