package com.ia.core

import java.math.BigDecimal
import java.math.MathContext
import java.text.Normalizer

object Reasoner {
    private val article = "(?:(?:todos los|todas las|un|una|el|la|los|las) )?"
    private val statement = Regex("^$article(.+?) (?:es|son) $article(.+)$")
    private val yesNo = Regex("^$article(.+?) (?:es (?:un|una)|son) (.+)$")
    private val whatIs = Regex("^(?:que|quien) (?:es|son) $article(.+)$")

    fun solve(text: String, facts: List<String>): String? = calculate(text) ?: deduce(text, facts)

    private fun clean(text: String): String = text.lowercase()
        .replace(Regex("[¿?¡!]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd('.')

    private fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

    private fun calculate(text: String): String? {
        val question = plain(clean(text))
            .replace(Regex("^(cuanto es|cuanto son|cuanto da|calcula|resuelve) "), "")
        val range = Regex("^(?:la )?suma (?:de los numeros )?(?:del|de) (\\d{1,9}) (?:al|a|hasta) (\\d{1,9})$")
            .find(question)
        if (range != null) {
            val first = range.groupValues[1].toBigInteger()
            val last = range.groupValues[2].toBigInteger()
            if (last < first) return null
            val count = last - first + 1.toBigInteger()
            val total = (first + last) * count / 2.toBigInteger()
            return "Son $count números. El primero más el último es ${first + last}, " +
                "así que ($first + $last) × $count ÷ 2 = $total."
        }
        val expression = question
            .replace(Regex("(\\d),(\\d)"), "$1.$2")
            .replace(Regex("(\\d+(?:\\.\\d+)?) ?(?:%|por ciento) de (\\d+(?:\\.\\d+)?)"), "($1/100*$2)")
            .replace(" dividido entre ", "/")
            .replace(" dividido por ", "/")
            .replace(" entre ", "/")
            .replace(" por ", "*")
            .replace(" mas ", "+")
            .replace(" menos ", "-")
            .replace(Regex("(?<=\\d) ?x ?(?=\\d)"), "*")
            .replace(" ", "")
        if (!Regex("[0-9+\\-*/().]+").matches(expression) || !Regex("[0-9)][+\\-*/]").containsMatchIn(expression)) {
            return null
        }
        return try {
            val value = Parser(expression).parse()
            "Resultado: ${value.round(MathContext(12)).stripTrailingZeros().toPlainString()}"
        } catch (error: ArithmeticException) {
            "No se puede dividir entre cero."
        } catch (error: IllegalArgumentException) {
            null
        }
    }

    private class Parser(private val input: String) {
        private var position = 0
        private var depth = 0

        fun parse(): BigDecimal {
            val value = sum()
            require(position == input.length)
            return value
        }

        private fun take(symbol: Char): Boolean {
            if (position < input.length && input[position] == symbol) {
                position++
                return true
            }
            return false
        }

        private fun sum(): BigDecimal {
            var value = product()
            while (true) {
                value = when {
                    take('+') -> value.add(product(), MathContext.DECIMAL64)
                    take('-') -> value.subtract(product(), MathContext.DECIMAL64)
                    else -> return value
                }
            }
        }

        private fun product(): BigDecimal {
            var value = factor()
            while (true) {
                value = when {
                    take('*') -> value.multiply(factor(), MathContext.DECIMAL64)
                    take('/') -> value.divide(factor(), MathContext.DECIMAL64)
                    else -> return value
                }
            }
        }

        private fun factor(): BigDecimal {
            require(++depth < 100)
            val value = when {
                take('-') -> factor().negate()
                take('(') -> sum().also { require(take(')')) }
                else -> {
                    val start = position
                    while (position < input.length && (input[position].isDigit() || input[position] == '.')) position++
                    input.substring(start, position).toBigDecimal()
                }
            }
            depth--
            return value
        }
    }

    private fun key(term: String): String = singular(plain(term))

    private fun singular(term: String): String = term.split(" ").joinToString(" ") { word ->
        when {
            word.length > 4 && word.endsWith("es") && word[word.length - 3] in "lnrdz" -> word.dropLast(2)
            word.length > 3 && word.endsWith("s") -> word.dropLast(1)
            else -> word
        }
    }

    private fun relations(facts: List<String>): Map<String, List<Pair<String, String>>> = facts
        .flatMap { it.split(Regex("[.\\n;]")) }
        .map { clean(it) }
        .filter { " no " !in " ${plain(it)} " }
        .mapNotNull { fact ->
            statement.find(fact)?.let {
                val (subject, category) = it.destructured
                if (" son " in fact) singular(subject) to singular(category) else subject to category
            }
        }
        .groupBy { key(it.first) }

    private fun chains(start: String, known: Map<String, List<Pair<String, String>>>): List<List<Pair<String, String>>> {
        val seen = mutableSetOf(key(start))
        val queue = ArrayDeque<List<Pair<String, String>>>()
        val found = mutableListOf<List<Pair<String, String>>>()
        known[key(start)].orEmpty().forEach { queue.add(listOf(it)) }
        while (queue.isNotEmpty() && found.size < 20) {
            val chain = queue.removeFirst()
            val next = key(chain.last().second)
            if (!seen.add(next)) continue
            found.add(chain)
            known[next].orEmpty().forEach { queue.add(chain + it) }
        }
        return found
    }

    private fun explain(chain: List<Pair<String, String>>): String =
        chain.joinToString(", y ") { "${it.first} es ${it.second}" }

    private fun deduce(text: String, facts: List<String>): String? {
        val question = clean(text)
        val known = relations(facts)
        val what = whatIs.find(plain(question))
        if (what != null) {
            val found = chains(what.groupValues[1], known)
            if (found.isEmpty()) return null
            return "Por lo que me enseñaste:\n" + found.joinToString("\n") { chain ->
                if (chain.size == 1) "- ${explain(chain)}."
                else "- ${explain(chain)}; por lo tanto, ${chain.first().first} es ${chain.last().second}."
            }
        }
        if ('?' !in text) return null
        val asked = yesNo.find(question) ?: return null
        val subject = asked.groupValues[1]
        val target = key(asked.groupValues[2])
        val chain = chains(subject, known).firstOrNull { key(it.last().second) == target } ?: return null
        return if (chain.size == 1) "Sí: ${explain(chain)}."
        else "Sí. ${explain(chain)}. Por lo tanto, ${chain.first().first} es ${chain.last().second}."
    }
}
