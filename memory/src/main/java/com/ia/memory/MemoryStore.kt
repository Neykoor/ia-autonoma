package com.ia.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ia.core.Message
import com.ia.core.Question
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MemoryStore(context: Context) : SQLiteOpenHelper(context, "memory.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY, role TEXT, text TEXT, created INTEGER)")
        db.execSQL("CREATE VIRTUAL TABLE knowledge USING fts4(content, source, created, tokenize=unicode61)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun addMessage(message: Message) {
        writableDatabase.insert("messages", null, ContentValues().apply {
            put("role", message.role)
            put("text", message.text)
            put("created", System.currentTimeMillis())
        })
    }

    fun recentMessages(limit: Int): List<Message> =
        readableDatabase.rawQuery("SELECT role, text FROM messages ORDER BY id DESC LIMIT $limit", null).use {
            buildList { while (it.moveToNext()) add(Message(it.getString(0), it.getString(1))) }.reversed()
        }

    fun learn(content: String, source: String) {
        writableDatabase.insert("knowledge", null, ContentValues().apply {
            put("content", content)
            put("source", source)
            put("created", System.currentTimeMillis())
        })
    }

    fun learnNew(content: String, source: String): Boolean {
        val known = readableDatabase.rawQuery(
            "SELECT 1 FROM knowledge WHERE content = ? AND source = ? LIMIT 1",
            arrayOf(content, source)
        ).use { it.moveToFirst() }
        if (!known) learn(content, source)
        return !known
    }

    fun recall(text: String): List<String> {
        val query = Question.keywords(text).filter { it.length > 2 }.take(8).joinToString(" OR ")
        if (query.isEmpty()) return emptyList()
        return readableDatabase.rawQuery(
            "SELECT content, source, created FROM knowledge WHERE knowledge MATCH ? ORDER BY created DESC LIMIT 5",
            arrayOf(query)
        ).use {
            buildList {
                while (it.moveToNext()) add(describe(it.getString(0), it.getString(1), it.getLong(2)))
            }
        }
    }

    fun facts(): List<String> =
        readableDatabase.rawQuery("SELECT content FROM knowledge WHERE source IN ('usuario', 'maestro') ORDER BY source = 'maestro'", null).use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }

    fun learned(source: String): List<String> =
        readableDatabase.rawQuery("SELECT content FROM knowledge WHERE source = ?", arrayOf(source)).use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }

    fun known(text: String): String? {
        val wanted = Question.keywords(text)
        if (!Question.asks(text) || wanted.isEmpty()) return null
        val rows = readableDatabase.rawQuery(
            "SELECT content, source, created FROM knowledge ORDER BY created DESC", null
        ).use {
            buildList { while (it.moveToNext()) add(Triple(it.getString(0), it.getString(1), it.getLong(2))) }
        }
        val fact = rows.firstOrNull { (content, source, _) ->
            source == "usuario" && wanted.size >= 2 && Question.keywords(content).containsAll(wanted)
        }
        if (fact != null) return "Me dijiste: ${fact.first}"
        val answer = rows.firstOrNull { (content, source, _) ->
            val title = content.substringBefore("\n").removePrefix("/investiga ")
            (source == "gemini" || source == "síntesis") && "\n" in content && Question.keywords(title) == wanted
        } ?: return null
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(answer.third))
        return answer.first.substringAfter("\n") +
            "\n\nGuardado el $date. Para buscarlo de nuevo usa /investiga y el tema."
    }

    private fun describe(content: String, source: String, created: Long): String {
        val confidence = when {
            source == "usuario" -> "alta"
            source == "gemini" || "wikipedia.org" in source -> "media"
            else -> "baja"
        }
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(created))
        return "[fuente: $source | fecha: $date | confianza: $confidence] $content"
    }

    fun sources(text: String): List<String> = recall(text).map { it.take(220) }

    fun forget(word: String): Int =
        writableDatabase.delete("knowledge", "content LIKE ?", arrayOf("%$word%"))

    fun export(): String = JSONObject()
        .put("version", 1)
        .put("messages", dump("SELECT role, text, created FROM messages ORDER BY id"))
        .put("knowledge", dump("SELECT content, source, created FROM knowledge"))
        .toString()

    fun restore(backup: String): Int {
        val json = JSONObject(backup)
        require(json.getInt("version") == 1) { "Copia no compatible" }
        val db = writableDatabase
        var total = 0
        db.beginTransaction()
        try {
            clear()
            listOf("messages", "knowledge").forEach { table ->
                val rows = json.getJSONArray(table)
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val values = ContentValues()
                    row.keys().forEach {
                        if (it == "created") values.put(it, row.getLong(it)) else values.put(it, row.getString(it))
                    }
                    db.insertOrThrow(table, null, values)
                    total++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return total
    }

    private fun dump(query: String): JSONArray = readableDatabase.rawQuery(query, null).use {
        val rows = JSONArray()
        while (it.moveToNext()) {
            val row = JSONObject()
            for (column in 0 until it.columnCount) row.put(it.getColumnName(column), it.getString(column))
            rows.put(row)
        }
        rows
    }

    fun clear() {
        writableDatabase.delete("messages", null, null)
        writableDatabase.delete("knowledge", null, null)
    }
}
