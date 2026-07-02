package com.gutman.Anarchyg.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gutman.Anarchyg.agent.ChatMessage
import com.gutman.Anarchyg.agent.ReActAgent
import com.gutman.Anarchyg.llm.DeviceProfile
import com.gutman.Anarchyg.llm.LlamaManager
import com.gutman.Anarchyg.llm.LlamaState
import com.gutman.Anarchyg.zim.ZimManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class DownloadProgress(
    val fileName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val isComplete: Boolean = false,
    val error: String? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val zimManager = ZimManager(application)
    val llamaManager = LlamaManager(application)
    private val agent = ReActAgent(llamaManager, zimManager)

    // ── Chat state ────────────────────────────────────────────────────
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating

    private var generationJob: Job? = null

    // ── Download state ────────────────────────────────────────────────
    private val _downloadProgress = MutableStateFlow<DownloadProgress?>(null)
    val downloadProgress: StateFlow<DownloadProgress?> = _downloadProgress

    // ── Device profile ────────────────────────────────────────────────
    private val _deviceProfile = MutableStateFlow<DeviceProfile?>(null)
    val deviceProfile: StateFlow<DeviceProfile?> = _deviceProfile

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _deviceProfile.value = llamaManager.profileDevice()
            autoLoadResources()
        }
    }

    // ── Chat ──────────────────────────────────────────────────────────

    fun sendMessage(text: String) {
        if (text.isBlank() || _isGenerating.value) return
        if (!llamaManager.isModelLoaded()) {
            _messages.value = _messages.value + ChatMessage("system", "⚠️ No model loaded. Go to Settings to download and load a model.")
            return
        }
        if (!zimManager.isLoaded()) {
            _messages.value = _messages.value + ChatMessage("system", "⚠️ No knowledge base loaded. Go to Knowledge Base to download a ZIM file.")
            return
        }

        _isGenerating.value = true
        val currentHistory = _messages.value

        generationJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                agent.chat(currentHistory, text).collect { msg ->
                    // Replace the last assistant message with the latest streaming update
                    val updated = currentHistory.toMutableList()
                    updated.add(ChatMessage("user", text))

                    // Remove previous partial assistant messages
                    val existing = _messages.value.toMutableList()
                    if (existing.lastOrNull()?.role == "assistant" || existing.lastOrNull()?.role == "tool") {
                        // Keep all until the user message we just sent
                        val base = currentHistory.toMutableList()
                        base.add(ChatMessage("user", text))
                        base.add(msg)
                        _messages.value = base
                    } else {
                        _messages.value = _messages.value + msg
                    }
                }
            } catch (e: Exception) {
                Log.e("AppViewModel", "Generation error", e)
                _messages.value = _messages.value + ChatMessage("system", "❌ Error: ${e.message}")
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        _isGenerating.value = false
    }

    fun clearChat() {
        cancelGeneration()
        _messages.value = emptyList()
    }

    // ── Downloads ─────────────────────────────────────────────────────

    fun downloadFile(url: String, targetDir: File, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _downloadProgress.value = DownloadProgress(fileName, 0, -1)
                val targetFile = File(targetDir, fileName)
                if (targetFile.exists()) {
                    _downloadProgress.value = DownloadProgress(fileName, targetFile.length(), targetFile.length(), isComplete = true)
                    return@launch
                }

                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 30_000
                conn.readTimeout = 30_000
                conn.connect()

                val totalBytes = conn.contentLengthLong
                val input = conn.inputStream
                val output = targetFile.outputStream()

                val buffer = ByteArray(8192)
                var downloaded = 0L

                input.use { inp ->
                    output.use { out ->
                        var read: Int
                        while (inp.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                            downloaded += read
                            _downloadProgress.value = DownloadProgress(fileName, downloaded, totalBytes)
                        }
                    }
                }

                _downloadProgress.value = DownloadProgress(fileName, downloaded, totalBytes, isComplete = true)
                Log.d("AppViewModel", "Download complete: $fileName")
            } catch (e: Exception) {
                Log.e("AppViewModel", "Download failed: $fileName", e)
                _downloadProgress.value = DownloadProgress(fileName, 0, -1, error = e.message)
            }
        }
    }

    // ── Model management ──────────────────────────────────────────────

    fun loadModel(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            llamaManager.loadModel(file)
        }
    }

    fun getModelsDir(): File = llamaManager.getModelsDir()
    fun getZimDir(): File {
        val dir = File(getApplication<Application>().getExternalFilesDir(null), "zim")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun loadZimFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            zimManager.loadZimFile(file)
        }
    }

    // ── Auto-load ─────────────────────────────────────────────────────

    private suspend fun autoLoadResources() {
        // Auto-load first available GGUF model
        val models = llamaManager.listDownloadedModels()
        if (models.isNotEmpty()) {
            llamaManager.loadModel(models.first())
        }

        // Auto-load first available ZIM file
        val zimDir = File(getApplication<Application>().getExternalFilesDir(null), "zim")
        val zimFiles = zimDir.listFiles { f -> f.extension == "zim" }?.toList() ?: emptyList()
        if (zimFiles.isNotEmpty()) {
            zimManager.loadZimFile(zimFiles.first())
        }
    }
}
