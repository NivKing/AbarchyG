package com.gutman.Anarchyg.zim

import android.content.Context
import android.util.Log
import org.kiwix.libzim.Archive
import org.kiwix.libzim.Searcher
import org.kiwix.libzim.Query
import java.io.File
import java.net.URLDecoder

data class ZimSearchResult(val title: String, val path: String)

class ZimManager(private val context: Context) {
    private var activeArchive: Archive? = null
    private var activeSearcher: Searcher? = null

    fun loadZimFile(file: File): Boolean {
        return try {
            if (!file.exists()) {
                Log.e("ZimManager", "ZIM file does not exist: ${file.absolutePath}")
                return false
            }
            // Close previous archive if possible (SWIG wrappers often have delete() or close() methods)
            try {
                // Try SWIG's delete() or close() if they exist
                activeArchive?.let {
                    val deleteMethod = it.javaClass.getMethod("delete")
                    deleteMethod.invoke(it)
                }
            } catch (e: Exception) {
                // Ignore if not present
            }

            val archive = Archive(file.absolutePath)
            activeArchive = archive
            activeSearcher = Searcher(archive)
            Log.d("ZimManager", "Successfully loaded ZIM file: ${file.name}")
            true
        } catch (e: Exception) {
            Log.e("ZimManager", "Failed to load ZIM file: ${file.name}", e)
            false
        }
    }

    fun isLoaded(): Boolean = activeArchive != null

    fun search(queryStr: String, limit: Int = 10): List<ZimSearchResult> {
        val searcher = activeSearcher ?: return emptyList()
        val archive = activeArchive ?: return emptyList()
        return try {
            val query = Query().setQuery(queryStr)
            val search = searcher.search(query)
            val results = search.getResults(0, limit)
            results.mapNotNull { path ->
                try {
                    val entry = archive.getEntryByPath(path)
                    ZimSearchResult(entry.title, path)
                } catch (e: Exception) {
                    ZimSearchResult(path, path)
                }
            }
        } catch (e: Exception) {
            Log.e("ZimManager", "Search failed for query: $queryStr", e)
            emptyList()
        }
    }

    fun readArticleText(path: String): String {
        val archive = activeArchive ?: return "No active database loaded."
        return try {
            val decodedPath = URLDecoder.decode(path, "UTF-8")
            val entry = archive.getEntryByPath(decodedPath)
            val item = entry.getItem(true)
            
            // Extract content data. In SWIG wrappers, getData() typically returns a byte[] or ByteBuffer.
            // If data property is not accessible, we can try to retrieve it dynamically.
            val dataBytes = try {
                item.data
            } catch (e: NoSuchMethodError) {
                // Try getData() if synthetic property fails
                val getDataMethod = item.javaClass.getMethod("getData")
                getDataMethod.invoke(item) as ByteArray
            }

            val rawHtml = String(dataBytes, Charsets.UTF_8)
            cleanHtml(rawHtml)
        } catch (e: Exception) {
            Log.e("ZimManager", "Failed to read article at path: $path", e)
            "Article not found: $path"
        }
    }

    private fun cleanHtml(html: String): String {
        // Strip out HTML tags and extra spacing to save context size
        return html.replace(Regex("<script[^>]*?>[\\s\\S]*?</script>"), "")
            .replace(Regex("<style[^>]*?>[\\s\\S]*?</style>"), "")
            .replace(Regex("<[^>]*>"), "")
            .replace(Regex("&nbsp;"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
