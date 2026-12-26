package com.ia.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowInsets
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import org.json.JSONArray

class BrowserActivity : Activity() {
    private lateinit var web: WebView
    private val handler = Handler(Looper.getMainLooper())
    private val pending = ArrayDeque<String>()
    private val urls = ArrayList<String>()
    private val titles = ArrayList<String>()
    private val texts = ArrayList<String>()
    private var searching = false
    private var automatic = true
    private val step = Runnable { if (automatic) advance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                request.url.scheme != "https"

            override fun onPageFinished(view: WebView, url: String) {
                planNext(2500)
            }
        }
        web.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                automatic = false
                handler.removeCallbacks(step)
            }
            false
        }
        val save = Button(this).apply { text = "Guardar esta página"; setOnClickListener { capture {} } }
        val done = Button(this).apply { text = "Terminar"; setOnClickListener { deliver() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(LinearLayout(context).apply { addView(save); addView(done) })
            addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
            setOnApplyWindowInsetsListener { view, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                }
                insets
            }
        })
        val address = intent.getStringExtra("url")
        if (address != null) {
            open(address)
        } else {
            searching = true
            open("https://duckduckgo.com/?q=" + Uri.encode(intent.getStringExtra("query").orEmpty()))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(step)
        web.destroy()
        super.onDestroy()
    }

    private fun open(address: String) {
        web.loadUrl(address)
        planNext(20000)
    }

    private fun planNext(millis: Long) {
        handler.removeCallbacks(step)
        if (automatic) handler.postDelayed(step, millis)
    }

    private fun advance() {
        if (searching) {
            val script = """Array.from(document.querySelectorAll('a[data-testid="result-title-a"]'))
                .map(a => a.href).filter(h => h.startsWith('https://') && !h.includes('duckduckgo.com'))
                .slice(0, 3)"""
            web.evaluateJavascript(script) { result ->
                searching = false
                val links = runCatching { JSONArray(result) }.getOrDefault(JSONArray())
                for (index in 0 until links.length()) pending.add(links.getString(index))
                if (pending.isEmpty()) {
                    automatic = false
                    Toast.makeText(this, "Abre un resultado y pulsa Guardar esta página", Toast.LENGTH_LONG).show()
                } else {
                    open(pending.removeFirst())
                }
            }
        } else {
            capture {
                if (pending.isEmpty()) deliver() else open(pending.removeFirst())
            }
        }
    }

    private fun capture(after: () -> Unit) {
        val address = web.url.orEmpty()
        web.evaluateJavascript("[document.title, document.body.innerText.slice(0, 6000)]") { result ->
            val page = runCatching { JSONArray(result) }.getOrNull()
            val text = page?.optString(1).orEmpty().trim()
            if (text.isNotEmpty() && address !in urls) {
                urls.add(address)
                titles.add(page?.optString(0).orEmpty())
                texts.add(text)
                Toast.makeText(this, "Página guardada", Toast.LENGTH_SHORT).show()
            }
            after()
        }
    }

    private fun deliver() {
        handler.removeCallbacks(step)
        automatic = false
        val data = Intent()
            .putStringArrayListExtra("urls", urls)
            .putStringArrayListExtra("titles", titles)
            .putStringArrayListExtra("texts", texts)
            .putExtra("command", intent.getStringExtra("command"))
        setResult(RESULT_OK, data)
        finish()
    }
}
