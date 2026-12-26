package com.ia.local

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.ia.core.Brain
import com.ia.core.Message
import com.google.ai.edge.litertlm.Message as LiteMessage

class LocalBrain(private val modelPath: String, private val cacheDir: String) : Brain {

    override fun reply(system: String, messages: List<Message>): String = synchronized(Companion) {
        val history = messages.dropLast(1).takeLast(6).map {
            if (it.role == "user") LiteMessage.user(it.text) else LiteMessage.model(it.text)
        }
        val config = ConversationConfig(
            systemInstruction = Contents.of(system),
            initialMessages = history
        )
        load().createConversation(config).use { it.sendMessage(messages.last().text).toString() }
    }

    private fun load(): Engine {
        engine?.let { if (loadedPath == modelPath) return it }
        engine?.close()
        engine = null
        val created = Engine(EngineConfig(modelPath = modelPath, backend = Backend.CPU(), cacheDir = cacheDir))
        created.initialize()
        engine = created
        loadedPath = modelPath
        return created
    }

    companion object {
        private var engine: Engine? = null
        private var loadedPath = ""
    }
}
