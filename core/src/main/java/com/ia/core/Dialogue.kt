package com.ia.core

import java.text.Normalizer

data class Turn(
    val spoken: String,
    val facts: List<String>,
    val meaning: Pair<String, String>?,
    val response: Pair<String, String>?
)

class Dialogue(
    private val topic: String,
    replies: Map<String, String>,
    meanings: List<String>
) {
    private val replies = replies.toMutableMap()
    private val known = (meanings.map { key(it) } + replies.keys).toMutableSet()
    private var explaining: String? = null
    private var last = ""

    fun open(): String = if (topic.isEmpty()) "Hola" else "Hola, quiero aprender sobre $topic"

    fun hear(reply: String): Turn {
        val lines = reply.replace("**", "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val facts = lines.filter { it.startsWith("H:") }
            .map { it.substringAfter("H:").trim().trimEnd('.') }
            .filter { " es un " in it || " es una " in it }
            .take(3)
        val suggested = lines.firstOrNull { it.startsWith("C:") }?.substringAfter("C:")?.trim().orEmpty()
        last = lines.filterNot { it.startsWith("H:") || it.startsWith("C:") }.joinToString(" ")
        val phrase = explaining
        val meaning = phrase?.let { it to last }
        val response = if (phrase != null && suggested.isNotEmpty()) phrase to suggested else null
        if (response != null) replies[key(response.first)] = response.second
        return Turn(last, facts, meaning, response)
    }

    fun next(): String {
        val phrase = explaining
        explaining = null
        if (phrase != null) replies[key(phrase)]?.let { return it }
        val question = Regex("¿([^?¿]+)\\?").find(last)?.groupValues?.get(1)?.trim()?.lowercase()
        if (question != null) {
            replies[key(question)]?.let { return it }
            if (known.add(key(question))) return ask(question)
        }
        val word = last.lowercase()
            .split(Regex("[^\\p{L}]+"))
            .firstOrNull { it.length > 6 && key(it) !in common && key(it) !in known }
        if (word != null) {
            known.add(key(word))
            return ask(word)
        }
        return if (topic.isEmpty()) "Enséñame algo que deba saber" else "Enséñame algo más sobre $topic"
    }

    private fun ask(phrase: String): String {
        explaining = phrase
        return "¿Qué significa «$phrase»?"
    }

    companion object {
        private val common = ("gracias también porque cuando entonces puedes quieres tienes estamos estás " +
            "ayudarte ayudar aprender aprendiendo pregunta preguntas respuesta significa ejemplo alguien " +
            "cualquier siempre además después durante encantado encantada").split(" ").map { key(it) }.toSet()

        const val system = "Platicas en español con Nova, una asistente que está aprendiendo a conversar. " +
            "Habla en frases cortas y sencillas, máximo 2, sin Markdown. Cuando pregunte qué significa algo, " +
            "explícalo; si es un saludo o una pregunta que le pueden hacer, agrega una línea " +
            "'C: ' con lo que ella puede contestar. Cuando enseñes un dato seguro agrega una línea 'H: X es un Y'."

        fun key(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^\\p{L}\\p{N} ]"), "")
            .trim()
    }
}
