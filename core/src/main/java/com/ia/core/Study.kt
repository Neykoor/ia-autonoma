package com.ia.core

data class Lesson(val answers: List<Pair<String, String>>, val facts: List<String>)

object Study {
    const val system = "Eres el maestro de una asistente. Sobre el tema o pregunta que recibas, enseña datos " +
        "estables y seguros. Responde solo con líneas en estos dos formatos, sin Markdown ni texto extra:\n" +
        "P: pregunta corta | R: respuesta corta en una línea\n" +
        "H: X es un Y\n" +
        "Da hasta 5 líneas P relacionadas y hasta 5 líneas H. No incluyas datos que cambien con el tiempo, " +
        "datos sobre el usuario ni cosas de las que no estés seguro."

    fun parse(reply: String): Lesson {
        val lines = reply.lines().map { it.trim().removePrefix("- ").replace("**", "") }
        val answers = lines
            .filter { it.startsWith("P:") && "| R:" in it }
            .map { it.substringAfter("P:").substringBefore("| R:").trim() to it.substringAfter("| R:").trim() }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
            .take(5)
        val facts = lines
            .filter { it.startsWith("H:") }
            .map { it.substringAfter("H:").trim() }
            .filter { " es un " in it || " es una " in it }
            .take(5)
        return Lesson(answers, facts)
    }
}
