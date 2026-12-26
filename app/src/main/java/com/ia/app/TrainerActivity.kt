package com.ia.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.ia.core.NovaModel
import com.ia.core.TinyModel
import com.ia.memory.MemoryStore
import java.io.File
import kotlin.concurrent.thread

class TrainerActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("trainer", Context.MODE_PRIVATE) }
    private val file by lazy { File(filesDir, "modelo.nova") }
    private val memory by lazy { MemoryStore(applicationContext) }
    private lateinit var examples: EditText
    private lateinit var useMemory: CheckBox
    private lateinit var status: TextView
    private lateinit var question: EditText
    private var model: TinyModel? = null
    private var nova: NovaModel? = null
    private var useNova = false
    private val novaFile by lazy { File(filesDir, "nova.bin") }
    private val locked = ArrayList<Button>()

    @Volatile
    private var training = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        examples = EditText(this).apply {
            hint = "Un ejemplo por línea:\nhola = hola, ¿cómo estás?\nquién eres = soy tu asistente"
            minLines = 5
            setText(prefs.getString("examples", ""))
        }
        useMemory = CheckBox(this).apply { text = "Usar también la memoria de Nova" }
        status = TextView(this).apply { textSize = 16f; setTextIsSelectable(true) }
        question = EditText(this).apply { hint = "Habla con tu modelo" }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(examples)
            addView(useMemory)
            addView(button("Entrenar") { train() })
            addView(button("Detener", false) { training = false })
            addView(question)
            addView(button("Preguntar") { ask() })
            addView(button("Importar nova.bin") { pick(Intent.ACTION_OPEN_DOCUMENT, 3) })
            addView(button("Exportar modelo") { pick(Intent.ACTION_CREATE_DOCUMENT, 1) })
            addView(button("Importar modelo") { pick(Intent.ACTION_OPEN_DOCUMENT, 2) })
            addView(button("Borrar modelo") { confirmDelete() })
            addView(status)
        }
        setContentView(ScrollView(this).apply {
            addView(content)
            setOnApplyWindowInsetsListener { view, insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                }
                insets
            }
        })
        if (file.exists()) {
            runCatching { model = file.inputStream().use { TinyModel.load(it) } }
                .onSuccess { say("Modelo cargado.") }
                .onFailure { say("No se pudo cargar el modelo: ${it.message}") }
        }
        if (novaFile.exists()) loadNova(null)
    }

    private fun loadNova(uri: Uri?) {
        busy(true)
        say("Cargando nova.bin...")
        thread {
            val result = runCatching {
                if (uri == null) {
                    novaFile.inputStream().use { NovaModel.load(it) }
                } else {
                    val temporary = File(filesDir, "nova.tmp")
                    contentResolver.openInputStream(uri)!!.use { input ->
                        temporary.outputStream().use { input.copyTo(it) }
                    }
                    val loaded = temporary.inputStream().use { NovaModel.load(it) }
                    check(temporary.renameTo(novaFile)) { "No se pudo guardar" }
                    loaded
                }
            }
            runOnUiThread {
                busy(false)
                result.onSuccess {
                    nova = it
                    useNova = true
                    say("Nova cargada. Ya puedes preguntarle.")
                }.onFailure { say("Error: ${it.message}") }
            }
        }
    }

    override fun onPause() {
        prefs.edit().putString("examples", examples.text.toString()).apply()
        super.onPause()
    }

    override fun onDestroy() {
        training = false
        super.onDestroy()
    }

    private fun button(label: String, lock: Boolean = true, action: () -> Unit): Button {
        val button = Button(this).apply { text = label; setOnClickListener { action() } }
        if (lock) locked.add(button)
        return button
    }

    private fun say(text: String) {
        status.text = "$text\n\n${status.text}".take(3000)
    }

    private fun busy(value: Boolean) {
        locked.forEach { it.isEnabled = !value }
        if (value) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun material(): String {
        val lines = examples.text.toString().lines().filter { "=" in it }.map {
            "Tú: ${it.substringBefore("=").trim()}\nNova: ${it.substringAfter("=").trim()}\n"
        }
        val saved = if (!useMemory.isChecked) emptyList() else memory.recentMessages(500).map {
            val author = if (it.role == "user") "Tú" else "Nova"
            "$author: ${it.text.replace("\n", " ")}\n"
        }
        return (lines + saved).joinToString("")
    }

    private fun train() {
        val text = material()
        if (text.length < 40) {
            say("Escribe al menos dos ejemplos con el signo =")
            return
        }
        val current = model ?: TinyModel.create(text)
        model = current
        useNova = false
        training = true
        busy(true)
        say("Entrenando...")
        thread {
            val result = runCatching {
                current.train(text, 3000) { step, loss ->
                    runOnUiThread { status.text = "Paso $step de 3000. Error: ${"%.4f".format(loss)}" }
                    training
                }
                save(current)
            }
            runOnUiThread {
                training = false
                busy(false)
                result.onSuccess { say("Listo. Modelo guardado.") }
                    .onFailure { say("Error: ${it.message}") }
            }
        }
    }

    private fun save(current: TinyModel) {
        val temporary = File(filesDir, "modelo.tmp")
        temporary.outputStream().use { current.save(it) }
        check(temporary.renameTo(file)) { "No se pudo guardar" }
    }

    private fun ask() {
        val own = model
        val imported = if (useNova) nova else null
        val text = question.text.toString().trim()
        if (own == null && imported == null) {
            say("Primero entrena o importa un modelo.")
            return
        }
        if (text.isEmpty()) return
        question.text.clear()
        busy(true)
        say("Tú: $text")
        thread {
            val result = runCatching { imported?.answer(text) ?: own!!.answer(text) }
            runOnUiThread {
                busy(false)
                result.onSuccess { say("${if (imported != null) "Nova" else "Tu IA"}: $it") }
                    .onFailure { say("Error: ${it.message}") }
            }
        }
    }

    private fun pick(action: String, code: Int) {
        if (code == 1 && model == null) {
            say("No hay modelo para exportar.")
            return
        }
        val intent = Intent(action)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (code == 1) "application/octet-stream" else "*/*")
            .putExtra(Intent.EXTRA_TITLE, "mi-ia.nova")
        startActivityForResult(intent, code)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri: Uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == 3) {
            loadNova(uri)
            return
        }
        runCatching {
            if (requestCode == 1) {
                contentResolver.openOutputStream(uri, "wt")!!.use { model!!.save(it) }
                "Modelo exportado."
            } else {
                val loaded = contentResolver.openInputStream(uri)!!.use { TinyModel.load(it) }
                save(loaded)
                model = loaded
                useNova = false
                "Modelo importado."
            }
        }.onSuccess { say(it) }.onFailure { say("Error: ${it.message}") }
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setMessage("¿Borrar tu modelo?")
            .setPositiveButton("Borrar") { _, _ ->
                file.delete()
                novaFile.delete()
                model = null
                nova = null
                useNova = false
                say("Modelo borrado.")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
