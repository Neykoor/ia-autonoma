package com.ia.app

import android.content.Context
import com.ia.core.Dialogue
import com.ia.core.NovaModel
import com.ia.core.TinyModel
import java.io.File

class LocalBrain(private val context: Context) {
    private var nova: NovaModel? = null
    private var novaDate = 0L

    @Synchronized
    fun answer(question: String): Pair<String, String>? {
        val wanted = Dialogue.key(question)
        val examples = context.getSharedPreferences("trainer", Context.MODE_PRIVATE)
            .getString("examples", "").orEmpty()
        val example = examples.lines().firstOrNull {
            "=" in it && Dialogue.key(it.substringBefore("=")) == wanted
        }
        if (example != null) return example.substringAfter("=").trim() to "tus ejemplos"
        val own = File(context.filesDir, "modelo.nova")
        if (own.exists()) {
            val reply = runCatching { own.inputStream().use { TinyModel.load(it) }.answer(question) }.getOrNull()
            if (!reply.isNullOrBlank()) return reply to "tu modelo"
        }
        val file = File(context.filesDir, "nova.bin")
        if (!file.exists()) return null
        val reply = runCatching {
            if (nova == null || novaDate != file.lastModified()) {
                nova = file.inputStream().use { NovaModel.load(it) }
                novaDate = file.lastModified()
            }
            nova!!.answer(question)
        }.getOrNull()
        return if (reply.isNullOrBlank()) null else reply to "nova.bin"
    }
}
