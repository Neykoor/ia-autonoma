package com.ia.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import com.ia.control.ScreenService
import java.io.File
import java.util.Date

class PhoneControl(private val activity: Activity, private val report: (String) -> Unit) {
    private val log get() = File(activity.filesDir, "actions.log")

    fun handle(command: String): Boolean {
        val name = command.substringBefore(" ")
        val argument = command.substringAfter(" ", "").trim()
        when (name) {
            "/pantalla" -> onScreen(command) { it.read().ifEmpty { "No hay texto legible." } }
            "/tocar" -> onScreen(command) { done(argument.isNotEmpty() && it.tap(argument)) }
            "/escribir" -> onScreen(command) { done(it.write(argument)) }
            "/bajar" -> onScreen(command) { done(it.scroll(true)) }
            "/subir" -> onScreen(command) { done(it.scroll(false)) }
            "/atras" -> onScreen(command) { done(it.back()) }
            "/inicio" -> confirm(command) {
                finish(command, done(ScreenService.instance?.home() == true))
            }
            "/abrir" -> confirm(command) { finish(command, open(argument)) }
            "/registro" -> report(
                if (log.exists()) log.readLines().takeLast(20).joinToString("\n") else "Sin acciones."
            )
            else -> return false
        }
        return true
    }

    private fun done(success: Boolean) = if (success) "Hecho." else "No se pudo realizar."

    private fun finish(command: String, result: String) {
        val status = if (command == "/pantalla") "leída" else result
        log.appendText("${Date()} | $command | $status\n")
        report(result)
    }

    private fun confirm(command: String, action: () -> Unit) {
        AlertDialog.Builder(activity)
            .setTitle("¿Permitir esta acción?")
            .setMessage(command)
            .setPositiveButton("Permitir") { _, _ -> action() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun onScreen(command: String, action: (ScreenService) -> String) {
        if (ScreenService.instance == null) {
            report("Activa \"Control de Mi IA\" en Accesibilidad y repite la orden.")
            activity.startActivity(Intent(ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        confirm(command) {
            activity.moveTaskToBack(true)
            Handler(Looper.getMainLooper()).postDelayed({
                val service = ScreenService.instance
                val result =
                    if (service == null || service.isOwnWindow()) "No hay otra app en pantalla."
                    else action(service)
                finish(command, result)
            }, 1500)
        }
    }

    private fun open(name: String): String {
        if (name.isEmpty()) return "Indica el nombre de la app."
        val manager = activity.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = manager.queryIntentActivities(query, 0)
        val app = apps.firstOrNull { it.loadLabel(manager).toString().equals(name, true) }
            ?: apps.firstOrNull { it.loadLabel(manager).toString().contains(name, true) }
            ?: return "No encontré esa app."
        val intent = manager.getLaunchIntentForPackage(app.activityInfo.packageName)
            ?: return "No se puede abrir."
        activity.startActivity(intent)
        return "Hecho."
    }
}
