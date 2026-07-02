package com.gutman.Anarchyg.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gutman.Anarchyg.llm.LlamaState
import com.gutman.Anarchyg.viewmodel.AppViewModel
import java.io.File

private data class ModelCatalogEntry(
    val name: String,
    val quantization: String,
    val sizeMb: Int,
    val minRamMb: Long,
    val url: String,
    val fileName: String
)

private val MODEL_CATALOG = listOf(
    ModelCatalogEntry(
        name = "Llama 3.2 1B Instruct",
        quantization = "Q4_K_M",
        sizeMb = 750,
        minRamMb = 4000,
        url = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
        fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: AppViewModel = viewModel()) {
    val deviceProfile by viewModel.deviceProfile.collectAsState()
    val llamaState by viewModel.llamaManager.state.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val modelsDir = remember { viewModel.getModelsDir() }
    var localModels by remember { mutableStateOf(listLocalModels(modelsDir)) }

    LaunchedEffect(downloadProgress?.isComplete) {
        if (downloadProgress?.isComplete == true) {
            localModels = listLocalModels(modelsDir)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Hardware & Settings") },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            // ── Device profile ───────────────────────────────────────
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Memory, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Device Profile", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(12.dp))

                        deviceProfile?.let { dp ->
                            ProfileRow("Total RAM", "${dp.totalRamMb} MB")
                            ProfileRow("Available RAM", "${dp.availableRamMb} MB")
                            ProfileRow("Recommended Quantization", dp.recommendedQuantization)
                        } ?: run {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // ── LLM Status ──────────────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when (llamaState) {
                            is LlamaState.Ready -> MaterialTheme.colorScheme.primaryContainer
                            is LlamaState.Error -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            when (llamaState) {
                                is LlamaState.Ready -> Icons.Default.CheckCircle
                                is LlamaState.Loading -> Icons.Default.HourglassTop
                                is LlamaState.Generating -> Icons.Default.AutoAwesome
                                is LlamaState.Error -> Icons.Default.Error
                                else -> Icons.Default.SmartToy
                            },
                            null
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            when (val s = llamaState) {
                                is LlamaState.Idle -> "No model loaded"
                                is LlamaState.Loading -> s.progress
                                is LlamaState.Ready -> "Model ready: ${s.modelName}"
                                is LlamaState.Generating -> "Generating… (${s.tokenCount} tokens)"
                                is LlamaState.Error -> "Error: ${s.message}"
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }

            // ── Downloaded models ────────────────────────────────────
            item {
                Text("Downloaded Models", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }

            if (localModels.isEmpty()) {
                item {
                    Text(
                        "No models downloaded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(localModels) { file ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.nameWithoutExtension, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${file.length() / (1024 * 1024)} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val isCurrentlyLoaded = (llamaState as? LlamaState.Ready)?.modelName == file.nameWithoutExtension
                            Button(
                                onClick = { viewModel.loadModel(file) },
                                enabled = !isCurrentlyLoaded
                            ) {
                                Text(if (isCurrentlyLoaded) "Loaded" else "Load")
                            }
                        }
                    }
                }
            }

            // ── Model catalog ────────────────────────────────────────
            item {
                Text("Available Models", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }

            items(MODEL_CATALOG) { entry ->
                val eligible = (deviceProfile?.totalRamMb ?: 0) >= entry.minRamMb

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(entry.name, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AssistChip(
                                onClick = {},
                                label = { Text(entry.quantization) },
                                leadingIcon = { Icon(Icons.Default.Tune, null, modifier = Modifier.size(16.dp)) }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text("~${entry.sizeMb} MB") },
                                leadingIcon = { Icon(Icons.Default.Storage, null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        Spacer(Modifier.height(4.dp))

                        if (!eligible) {
                            Text(
                                "⚠️ Requires ${entry.minRamMb} MB RAM",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(4.dp))
                        }

                        val isDownloading = downloadProgress?.fileName == entry.fileName && downloadProgress?.isComplete != true && downloadProgress?.error == null

                        if (isDownloading) {
                            val prog = downloadProgress!!
                            val pct = if (prog.totalBytes > 0) (prog.bytesDownloaded.toFloat() / prog.totalBytes) else 0f
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${prog.bytesDownloaded / (1024 * 1024)} / ${prog.totalBytes / (1024 * 1024)} MB",
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            Button(
                                onClick = {
                                    viewModel.downloadFile(entry.url, modelsDir, entry.fileName)
                                },
                                enabled = eligible
                            ) {
                                Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download")
                            }
                        }

                        downloadProgress?.let { prog ->
                            if (prog.fileName == entry.fileName && prog.error != null) {
                                Text(
                                    "❌ ${prog.error}",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // ── About ────────────────────────────────────────────────
            item {
                Spacer(Modifier.height(8.dp))
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("About AnarchyG", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Sovereign AI medical assistant. All inference runs on-device using llama.cpp. " +
                            "Medical knowledge via offline WikiMed ZIM database. No data leaves your phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun listLocalModels(dir: File): List<File> {
    return dir.listFiles { f -> f.extension == "gguf" }?.toList() ?: emptyList()
}
