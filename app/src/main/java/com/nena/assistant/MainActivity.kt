package com.nena.assistant

import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    @Volatile private var modelReady = false

    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) copyAndLoadModel(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(NenaBridge(), "NenaNative")
        webView.loadUrl("file:///android_asset/index.html")
        loadPreviouslySelectedModel()
    }

    inner class NenaBridge {
        @JavascriptInterface fun isModelReady(): Boolean = modelReady

        @JavascriptInterface fun chooseModel() {
            runOnUiThread { modelPicker.launch(arrayOf("*/*")) }
        }

        @JavascriptInterface fun ask(question: String, memory: String) {
            lifecycleScope.launch {
                val answer = withContext(Dispatchers.IO) {
                    try {
                        val chat = conversation ?: return@withContext
                            "Please load a compatible .litertlm model first."
                        val prompt = buildString {
                            append(question.take(3000))
                            if (memory.isNotBlank()) {
                                append("\n\nPersonal notes remembered on this device (use only when relevant): ")
                                append(memory.take(2500))
                            }
                        }
                        chat.sendMessage(prompt).text.ifBlank { "I could not form a reply. Please try again." }
                    } catch (e: Exception) {
                        "The offline model returned an error: ${e.message ?: "unknown error"}"
                    }
                }
                val js = "window.nenaNativeReply(${JSONObject.quote(answer)})"
                webView.post { webView.evaluateJavascript(js, null) }
            }
        }
    }

    private fun copyAndLoadModel(uri: Uri) {
        lifecycleScope.launch {
            updatePage("Copying the selected model into NENA's private storage…")
            val modelFile = withContext(Dispatchers.IO) {
                val target = File(filesDir, "nena-model.litertlm")
                contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read the selected file")
                target
            }
            initializeModel(modelFile)
        }
    }

    private fun loadPreviouslySelectedModel() {
        val modelFile = File(filesDir, "nena-model.litertlm")
        if (modelFile.exists() && modelFile.length() > 0) {
            lifecycleScope.launch { initializeModel(modelFile) }
        }
    }

    private suspend fun initializeModel(file: File) {
        updatePage("Loading the offline AI brain. This may take a little while…")
        val result = withContext(Dispatchers.IO) {
            try {
                conversation?.close()
                engine?.close()
                val newEngine = Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = cacheDir.absolutePath
                    )
                )
                newEngine.initialize()
                val newConversation = newEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "You are NENA, a warm, friendly female personal assistant. " +
                            "Speak naturally and clearly. Be honest when uncertain. " +
                            "Do not claim to have performed actions unless the app confirms them. " +
                            "You are running fully on this device without an online AI service."
                        )
                    )
                )
                engine = newEngine
                conversation = newConversation
                modelReady = true
                "Offline AI brain loaded. You can now chat with NENA without an online AI service."
            } catch (e: Exception) {
                modelReady = false
                "Could not load this model. Please choose a LiteRT-LM-compatible .litertlm file. Details: ${e.message}"
            }
        }
        updatePage(result)
    }

    private fun updatePage(message: String) {
        val js = "window.nenaNativeModelStatus(${JSONObject.quote(message)})"
        webView.post { webView.evaluateJavascript(js, null) }
    }

    override fun onDestroy() {
        modelReady = false
        conversation?.close()
        engine?.close()
        webView.destroy()
        super.onDestroy()
    }
}