package com.ia.brain

import com.ia.core.Brain
import com.ia.core.Message
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GeminiBrain(private val token: String, private val model: String) : Brain {

    override fun reply(system: String, messages: List<Message>): String {
        val body = JSONObject()
            .put("systemInstruction", content(null, system))
            .put("contents", JSONArray(messages.map { content(it.role, it.text) }))
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 90000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", token)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val ok = connection.responseCode in 200..299
            val stream = if (ok) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(ok) { "Gemini ${connection.responseCode}: ${response.take(300)}" }
            val parts = JSONObject(response).getJSONArray("candidates")
                .getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            return (0 until parts.length())
                .map { parts.getJSONObject(it) }
                .filterNot { it.optBoolean("thought") }
                .joinToString("") { it.optString("text") }
        } finally {
            connection.disconnect()
        }
    }

    private fun content(role: String?, text: String): JSONObject {
        val json = JSONObject().put("parts", JSONArray().put(JSONObject().put("text", text)))
        if (role != null) json.put("role", role)
        return json
    }
}
