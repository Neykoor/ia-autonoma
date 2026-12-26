package com.ia.sandbox

import android.content.Context
import androidx.javascriptengine.JavaScriptSandbox
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class JsSandbox(private val context: Context) {

    fun run(code: String): String {
        check(JavaScriptSandbox.isSupported()) { "Actualiza Android System WebView para ejecutar código" }
        val sandbox = JavaScriptSandbox.createConnectedInstanceAsync(context).get(10, TimeUnit.SECONDS)
        try {
            val isolate = sandbox.createIsolate()
            try {
                val script = "String(eval(${JSONObject.quote(code)}))"
                return isolate.evaluateJavaScriptAsync(script).get(10, TimeUnit.SECONDS).take(4000)
            } finally {
                isolate.close()
            }
        } finally {
            sandbox.close()
        }
    }
}
