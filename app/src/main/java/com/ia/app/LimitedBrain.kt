package com.ia.app

import android.content.Context
import com.ia.core.Brain
import com.ia.core.Message
import java.time.LocalDate

class ApiQuota(context: Context) {
    private val prefs = context.getSharedPreferences("quota", Context.MODE_PRIVATE)

    var limit: Int
        get() = prefs.getInt("limit", 50)
        set(value) = prefs.edit().putInt("limit", value).apply()

    val used: Int
        get() = if (prefs.getString("day", "") == LocalDate.now().toString()) prefs.getInt("used", 0) else 0

    @Synchronized
    fun consume() {
        val current = used
        check(current < limit) { "Límite diario de Gemini alcanzado ($limit)" }
        prefs.edit().putString("day", LocalDate.now().toString()).putInt("used", current + 1).apply()
    }
}

class LimitedBrain(private val brain: Brain, private val quota: ApiQuota) : Brain {
    override fun reply(system: String, messages: List<Message>): String {
        quota.consume()
        return brain.reply(system, messages)
    }
}
