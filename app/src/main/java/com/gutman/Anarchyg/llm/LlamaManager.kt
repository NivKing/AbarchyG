package com.gutman.Anarchyg.llm

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import org.codeshipping.llama.LlamaModel
import java.io.File

data class DeviceProfile(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val recommendedQuantization: String
)

sealed class LlamaState {
    object Idle : LlamaState()
    data class Loading(val progress: String) : LlamaState()
    data class Ready(val modelName: String) : LlamaState()
    data class Generating(val tokenCount: Int) : LlamaState()
    data class Error(val message: String) : LlamaState()
}

class LlamaManager(private val context: Context) {

    private var model: LlamaModel? = null

    private val _state = MutableStateFlow<LlamaState>(LlamaState.Idle)
    val state: StateFlow<LlamaState> = _state

    private val _loadedModelName = MutableStateFlow<String?>(null)
    val loadedModelName: StateFlow<String?> = _loadedModelName

    // ── Device profiling ──────────────────────────────────────────────

    fun profileDevice(): DeviceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024 * 1024)
        val availMb = memInfo.availMem / (1024 * 1024)

        val quant = when {
            totalMb >= 12_000 -> "Q8_0"
            totalMb >= 8_000  -> "Q5_K_M"
            totalMb >= 6_000  -> "Q4_K_M"
            else              -> "Q4_0"
        }

        return DeviceProfile(totalMb, availMb, quant)
    }

    // ── Model loading ─────────────────────────────────────────────────

    fun getModelsDir(): File {
        val dir = File(context.getExternalFilesDir(null), "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listDownloadedModels(): List<File> {
        return getModelsDir().listFiles { f -> f.extension == "gguf" }?.toList() ?: emptyList()
    }

    suspend fun loadModel(file: File, contextSize: Int = 2048, threads: Int = 4): Boolean {
        return try {
            _state.value = LlamaState.Loading("Loading ${file.name}…")
            unloadModel()

            val loaded = LlamaModel.load(file.absolutePath) {
                this.contextSize = contextSize
                this.threads = threads
                this.temperature = 0.7f
            }
            model = loaded
            _loadedModelName.value = file.nameWithoutExtension
            _state.value = LlamaState.Ready(file.nameWithoutExtension)
            Log.d("LlamaManager", "Model loaded: ${file.name}")
            true
        } catch (e: Exception) {
            Log.e("LlamaManager", "Failed to load model", e)
            _state.value = LlamaState.Error("Load failed: ${e.message}")
            false
        }
    }

    fun unloadModel() {
        try {
            model?.close()
        } catch (_: Exception) {}
        model = null
        _loadedModelName.value = null
        _state.value = LlamaState.Idle
    }

    fun isModelLoaded(): Boolean = model != null

    // ── Inference ─────────────────────────────────────────────────────

    fun generateStream(prompt: String): Flow<String> = flow {
        val m = model ?: throw IllegalStateException("No model loaded")
        _state.value = LlamaState.Generating(0)
        var tokenCount = 0

        try {
            m.generateStream(prompt).collect { token ->
                tokenCount++
                _state.value = LlamaState.Generating(tokenCount)
                emit(token)
            }
        } catch (e: CancellationException) {
            Log.d("LlamaManager", "Generation cancelled at $tokenCount tokens")
            throw e
        } finally {
            _state.value = _loadedModelName.value?.let { LlamaState.Ready(it) } ?: LlamaState.Idle
        }
    }
}
