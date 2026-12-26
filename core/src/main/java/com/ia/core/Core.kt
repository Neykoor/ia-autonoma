package com.ia.core

import java.text.Normalizer

data class Message(val role: String, val text: String)

interface Brain {
    fun reply(system: String, messages: List<Message>): String
}

object SearchQuery {
    fun build(text: String): String = text.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length > 3 }
        .distinct()
        .take(8)
        .joinToString(" OR ")
}

object Question {
    private val skip = ("que como cual cuales cuando donde quien quienes porque para pero sobre dime explica explicame " +
        "sabes puedes quiero saber esta estas este esto estos tiene tienes hace favor hola por con los las del una uno " +
        "son mis sus hay fue ser es el la de en mi tu un me se lo al ya si no su te yo").split(" ").toSet()

    private val openers = ("que como cual cuales cuando donde quien quienes cuanto cuanta cuantos cuantas " +
        "dime explica explicame sabes").split(" ").toSet()

    private fun words(text: String): List<String> = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotEmpty() }

    fun keywords(text: String): Set<String> = words(text).filter { it.length > 1 && it !in skip }.toSet()

    fun asks(text: String): Boolean {
        val words = words(text)
        return '?' in text || words.firstOrNull() in openers || words.take(2) == listOf("por", "que")
    }

    fun personal(text: String): Boolean = words(text).any { it == "mi" || it == "mis" }
}
