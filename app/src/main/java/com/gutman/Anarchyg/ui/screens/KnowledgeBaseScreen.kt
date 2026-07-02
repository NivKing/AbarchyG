package com.gutman.Anarchyg.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gutman.Anarchyg.viewmodel.AppViewModel
import java.io.File

private data class ZimCatalogEntry(
    val name: String,
    val description: String,
    val url: String,
    val fileName: String,
    val sizeMb: Int
)

private val ZIM_CATALOG = listOf(
    ZimCatalogEntry(
        name = "WikiMed Medical Encyclopedia",
        description = "Offline medical encyclopedia based on Wikipedia's medical content. ~70k articles.",
        url = "https://download.kiwix.org/zim/other/mdwiki_en_all_maxi_2024-06.zim",
        fileName = "wikimed_en.zim",
        sizeMb = 1800
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeBaseScreen(viewModel: AppViewModel = viewModel()) {
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val zimDir = remember { viewModel.getZimDir() }
    var localFiles by remember { mutableStateOf(listLocalZims(zimDir)) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val isZimLoaded = viewModel.zimManager.isLoaded()

    // Refresh local files when download completes
    LaunchedEffect(downloadProgress?.isComplete) {
        if (downloadProgress?.isComplete == true) {
            localFiles = listLocalZims(zimDir)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Knowledge Base") },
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
            // ── Status card ──────────────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isZimLoaded) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isZimLoaded) Icons.Default.CheckCircle else Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = if (isZimLoaded) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (isZimLoaded) "Database loaded and ready"
                            else "No database loaded",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }

            // ── Search box (only if loaded) ──────────────────────────
            if (isZimLoaded) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search articles…") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                }

                item {
                    Button(
                        onClick = {
                            val results = viewModel.zimManager.search(searchQuery)
                            searchResults = results.map { it.title to it.path }
                        },
                        enabled = searchQuery.isNotBlank()
                    ) {
                        Text("Search")
                    }
                }

                if (searchResults.isNotEmpty()) {
                    items(searchResults) { (title, path) ->
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { /* could show article preview */ }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // ── Local ZIM files ──────────────────────────────────────
            item {
                Text(
                    "Downloaded Files",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (localFiles.isEmpty()) {
                item {
                    Text(
                        "No ZIM files downloaded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(localFiles) { file ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${file.length() / (1024 * 1024)} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(onClick = { viewModel.loadZimFile(file) }) {
                                Text("Load")
                            }
                        }
                    }
                }
            }

            // ── Download catalog ─────────────────────────────────────
            item {
                Text(
                    "Available Databases",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            items(ZIM_CATALOG) { entry ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(entry.name, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            entry.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Size: ~${entry.sizeMb} MB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))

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
                                    viewModel.downloadFile(entry.url, zimDir, entry.fileName)
                                }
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
        }
    }
}

private fun listLocalZims(dir: File): List<File> {
    return dir.listFiles { f -> f.extension == "zim" }?.toList() ?: emptyList()
}
