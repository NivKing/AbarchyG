package com.gutman.Anarchyg.agent

import android.util.Log
import com.gutman.Anarchyg.llm.LlamaManager
import com.gutman.Anarchyg.zim.ZimManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class ChatMessage(
    val role: String,      // "user", "assistant", "system", "tool"
    val content: String,
    val isThinking: Boolean = false
)

class ReActAgent(
    private val llamaManager: LlamaManager,
    private val zimManager: ZimManager
) {
    companion object {
        private const val TAG = "ReActAgent"
        private const val MAX_TOOL_ROUNDS = 5
        private const val MAX_ARTICLE_CHARS = 3000

        private val SEARCH_PATTERN = Regex("""\[SEARCH:\s*(.+?)\s*]""")
        private val READ_PATTERN   = Regex("""\[READ:\s*(.+?)\s*]""")

        private const val SYSTEM_PROMPT = """You are a medical knowledge assistant running entirely on-device. You have access to an offline WikiMed database through two tools:

1. [SEARCH: <query>] — Search the medical database. Returns a list of article paths.
2. [READ: <path>] — Read a specific article. Returns the article text.

When answering medical questions:
- First use [SEARCH: <relevant terms>] to find articles.
- Then use [READ: <path>] to read the most relevant article.
- Cite the article title in your answer.
- If the database has no relevant results, say so honestly.

Important: You are NOT a doctor. Always remind users to consult a healthcare professional.

Respond conversationally and clearly."""
    }

    /**
     * Run a full ReAct loop: build prompt → generate → detect tool calls → inject results → repeat.
     * Emits partial ChatMessage objects for streaming UI updates.
     */
    fun chat(
        conversationHistory: List<ChatMessage>,
        userMessage: String
    ): Flow<ChatMessage> = flow {
        val history = conversationHistory.toMutableList()
        history.add(ChatMessage("user", userMessage))

        var rounds = 0

        while (rounds < MAX_TOOL_ROUNDS) {
            rounds++
            val prompt = buildPrompt(history)

            // Collect full response from this generation round
            val responseBuilder = StringBuilder()
            llamaManager.generateStream(prompt).collect { token ->
                responseBuilder.append(token)
                // Emit partial assistant message for live streaming
                emit(ChatMessage("assistant", responseBuilder.toString(), isThinking = false))
            }

            val fullResponse = responseBuilder.toString().trim()
            if (fullResponse.isEmpty()) break

            // Check for tool calls
            val searchMatch = SEARCH_PATTERN.find(fullResponse)
            val readMatch = READ_PATTERN.find(fullResponse)

            if (searchMatch != null) {
                val query = searchMatch.groupValues[1]
                Log.d(TAG, "Tool call: SEARCH '$query'")

                // Add assistant's response (up to and including the tool call) to history
                history.add(ChatMessage("assistant", fullResponse))

                // Execute search
                val results = zimManager.search(query)
                val toolResult = if (results.isEmpty()) {
                    "No results found for '$query'."
                } else {
                    results.joinToString("\n") { "• ${it.title} → ${it.path}" }
                }

                emit(ChatMessage("tool", "🔍 Searched: $query\n$toolResult", isThinking = true))
                history.add(ChatMessage("tool", "Search results for '$query':\n$toolResult"))

                // Continue to next round — model will see the search results
                continue

            } else if (readMatch != null) {
                val path = readMatch.groupValues[1]
                Log.d(TAG, "Tool call: READ '$path'")

                history.add(ChatMessage("assistant", fullResponse))

                // Execute read
                val articleText = zimManager.readArticleText(path)
                val truncated = if (articleText.length > MAX_ARTICLE_CHARS) {
                    articleText.take(MAX_ARTICLE_CHARS) + "… [truncated]"
                } else {
                    articleText
                }

                emit(ChatMessage("tool", "📖 Reading article…", isThinking = true))
                history.add(ChatMessage("tool", "Article content:\n$truncated"))

                // Continue to next round — model will incorporate article text
                continue

            } else {
                // No tool calls — final answer
                history.add(ChatMessage("assistant", fullResponse))
                break
            }
        }
    }

    private fun buildPrompt(history: List<ChatMessage>): String {
        val sb = StringBuilder()
        sb.appendLine("<|begin_of_text|><|start_header_id|>system<|end_header_id|>")
        sb.appendLine(SYSTEM_PROMPT)
        sb.appendLine("<|eot_id|>")

        for (msg in history) {
            when (msg.role) {
                "user" -> {
                    sb.appendLine("<|start_header_id|>user<|end_header_id|>")
                    sb.appendLine(msg.content)
                    sb.appendLine("<|eot_id|>")
                }
                "assistant" -> {
                    sb.appendLine("<|start_header_id|>assistant<|end_header_id|>")
                    sb.appendLine(msg.content)
                    sb.appendLine("<|eot_id|>")
                }
                "tool" -> {
                    sb.appendLine("<|start_header_id|>tool<|end_header_id|>")
                    sb.appendLine(msg.content)
                    sb.appendLine("<|eot_id|>")
                }
            }
        }

        // Prompt the assistant to generate
        sb.appendLine("<|start_header_id|>assistant<|end_header_id|>")
        return sb.toString()
    }
}
