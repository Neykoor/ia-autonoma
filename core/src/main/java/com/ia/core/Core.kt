package com.ia.core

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
