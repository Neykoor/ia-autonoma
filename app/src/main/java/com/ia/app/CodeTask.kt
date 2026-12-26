package com.ia.app

import android.app.Activity
import android.app.AlertDialog
import com.ia.core.Brain
import com.ia.core.Message
import com.ia.memory.MemoryStore
import com.ia.sandbox.JsSandbox
import kotlin.concurrent.thread

class CodeTask(
    private val activity: Activity,
    private val memory: MemoryStore,
    private val report: (String) -> Unit,
    private val busy: (Boolean) -> Unit
) {
    private val system = "Escribe solo JavaScript puro, sin explicaciones, sin comentarios, sin Markdown, " +
        "sin red, DOM ni módulos. La última expresión debe ser el resultado como texto. " +
        "Incluye comprobaciones que lancen un error si el resultado es incorrecto."

    private val programs = activity.getSharedPreferences("programs", Activity.MODE_PRIVATE)

    private fun key(task: String) = task.trim().lowercase().replace(Regex("\\s+"), " ")

    fun solve(task: String, brain: Brain, previous: String = "", attempt: Int = 1) {
        val saved = if (previous.isEmpty()) programs.getString(key(task), null) else null
        if (saved != null) {
            report("Usando el programa que ya tengo guardado.")
            execute(saved) {
                programs.edit().remove(key(task)).apply()
                solve(task, brain)
            }
            return
        }
        busy(true)
        report("Escribiendo código (intento $attempt de 3)...")
        thread {
            val prompt = if (previous.isEmpty()) task else "$task\n\nCorrige este intento fallido:\n$previous"
            val result = runCatching {
                brain.reply(system, listOf(Message("user", prompt)))
                    .substringAfter("</think>")
                    .trim()
                    .removePrefix("```javascript")
                    .removePrefix("```js")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            }
            activity.runOnUiThread {
                busy(false)
                result.onSuccess { code ->
                    execute(code, task) { error ->
                        if (attempt < 3) solve(task, brain, "$code\nError: $error", attempt + 1)
                    }
                }.onFailure { report("Error: ${it.message}") }
            }
        }
    }

    fun execute(code: String, task: String? = null, onError: (String) -> Unit = {}) {
        AlertDialog.Builder(activity)
            .setTitle("¿Ejecutar este código?")
            .setMessage(code)
            .setPositiveButton("Ejecutar") { _, _ ->
                busy(true)
                thread {
                    val result = runCatching { JsSandbox(activity.applicationContext).run(code) }
                    activity.runOnUiThread {
                        busy(false)
                        result.onSuccess {
                            memory.learnNew("Código que funcionó:\n$code", "código")
                            if (task != null) programs.edit().putString(key(task), code).apply()
                            report("Resultado: $it")
                        }.onFailure {
                            val error = it.message.orEmpty().ifEmpty { "Tiempo agotado" }.take(600)
                            report("Error: $error")
                            onError(error)
                        }
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
