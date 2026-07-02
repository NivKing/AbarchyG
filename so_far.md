# AnarchyG — Progress Summary

## 1. Git Repository Setup ✅

- Initialized Git in `c:\Users\USER\Documents\AnarchyG`
- Created `main` branch
- Added remote origin → `https://github.com/NivKing/AbarchyG`
- Committed all 39 files and pushed successfully
- Existing `.gitignore` files (root, `app/`, `.idea/`) were already well-configured for Android/Gradle

---

## 2. Architecture Design (via /grill-me) ✅

Read `ArchitectureSummary.pdf` and resolved every design decision through interactive Q&A:

| Decision | Choice |
|---|---|
| **LLM Engine** | `llama.cpp` via the `llama-kotlin-android` library (Kotlin-first wrapper with `Flow<String>` streaming) |
| **ZIM Database** | `org.kiwix:libkiwix:2.6.0` from Maven Central (Java/Kotlin JNI binding for reading `.zim` offline archives) |
| **UI Framework** | Jetpack Compose with Material 3 (migrating away from the XML hello-world template) |
| **Navigation** | Tabbed navigation with 3 screens: **Chat**, **Knowledge Base**, **Hardware & Settings** |
| **File Storage** | `context.getExternalFilesDir(null)` — no runtime permissions needed, auto-cleared on uninstall |
| **Agent Tools** | Two-step ReAct process: `[SEARCH: <query>]` → list of article paths, then `[READ: <path>]` → inject article text |

Full approved plan: [implementation_plan.md](file:///C:/Users/USER/.gemini/antigravity-ide/brain/c9daacd9-c8ba-4507-bd98-922a35409dd5/implementation_plan.md)

---

## 3. Build Configuration ✅

### [libs.versions.toml](file:///c:/Users/USER/Documents/AnarchyG/gradle/libs.versions.toml)
Added versions and library definitions for:
- **Jetpack Compose BOM** (`2024.06.00`) — UI, Graphics, Material3, Foundation, Tooling
- **Navigation Compose** (`2.7.7`)
- **Lifecycle ViewModel Compose** (`2.8.2`)
- **Activity Compose** (`1.8.0`)
- **Kotlinx Serialization JSON** (`1.6.3`) — for parsing model/ZIM manifests
- **libkiwix** (`2.6.0`) — Kiwix ZIM reader
- **llama-kotlin-android** (`0.1.0`) — llama.cpp Kotlin wrapper

### [build.gradle.kts (app)](file:///c:/Users/USER/Documents/AnarchyG/app/build.gradle.kts)
- Set `compileSdk = 35`, `targetSdk = 35`, `minSdk = 35`
- Upgraded Java compatibility from 11 → **17**
- Enabled `compose = true` in `buildFeatures`
- Set `kotlinCompilerExtensionVersion = "1.5.14"` in `composeOptions`
- Added all Compose, navigation, lifecycle, serialization, libkiwix, and llama dependencies
- Dry-run Gradle build passed ✅

### [AndroidManifest.xml](file:///c:/Users/USER/Documents/AnarchyG/app/src/main/AndroidManifest.xml)
- Added `INTERNET` and `ACCESS_NETWORK_STATE` permissions for downloading models and ZIM files

---

## 4. Core Logic — ZimManager ✅ (created, needs compile verification)

### [ZimManager.kt](file:///c:/Users/USER/Documents/AnarchyG/app/src/main/java/com/gutman/Anarchyg/zim/ZimManager.kt)

Manages offline ZIM database interaction:
- `loadZimFile(file: File): Boolean` — opens a `.zim` archive via `Archive(path)` and creates a `Searcher`
- `search(query: String, limit: Int): List<ZimSearchResult>` — full-text search using `Searcher` + `Query` + `getResults()`
- `readArticleText(path: String): String` — retrieves an entry via `getEntryByPath()`, gets the `Item` data, and strips HTML to plain text
- `cleanHtml(html: String): String` — removes `<script>`, `<style>`, all tags, normalizes whitespace

---

## 5. Research Conclusions from Web Searches

### libkiwix / libzim Java API (from ~20 searches)

The Java/Kotlin API for reading ZIM files is provided by `org.kiwix:libkiwix:2.6.0` (Maven Central). Key findings:

| Class | Package | Purpose |
|---|---|---|
| `Archive` | `org.kiwix.libzim` | Opens a `.zim` file. Methods: `getEntryByPath(path)`, `getEntryByTitle(title)`, `mainEntry` |
| `Entry` | `org.kiwix.libzim` | Represents a ZIM article. Methods: `getItem(followRedirect: Boolean)`, `title`, `path` |
| `Item` | `org.kiwix.libzim` | Represents article content. Property: `data` (returns `ByteArray`) |
| `Searcher` | `org.kiwix.libzim` | Full-text search engine (backed by Xapian). Constructor: `Searcher(archive)` |
| `Query` | `org.kiwix.libzim` | Search query builder. Method: `setQuery(string)` |
| `Search` | `org.kiwix.libzim` | Search results handle. Methods: `getResults(start, count)` returns list of paths, `getEstimatedMatches()` |

**Important notes:**
- `Archive` operations must run off the main thread (crashes otherwise)
- URL paths must be `URLDecoder.decode()`'d before calling `getEntryByPath()`
- The `java-libkiwix` wrapper historically used `JNIKiwixReader` but has since migrated to direct `Archive`/`Searcher` classes via SWIG bindings
- Search requires the ZIM file to contain a Xapian full-text index (most WikiMed ZIMs do)

### llama-kotlin-android (from ~5 searches)

| Artifact | `org.codeshipping:llama-kotlin-android:0.1.0` |
|---|---|
| Load model | `LlamaModel.load("/path/to/model.gguf") { contextSize = 2048; threads = 4; temperature = 0.7f }` |
| Stream tokens | `model.generateStream(prompt).collect { token -> ... }` (returns `Flow<String>`) |
| Cleanup | `model.close()` |
| Formats | Supports Q4_0, Q4_K_M, Q5_K_M, Q8_0 GGUF quantizations |

### Model & ZIM Download URLs

| Resource | URL |
|---|---|
| Llama 3.2 1B Instruct Q4_K_M | `https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf` |
| WikiMed ZIM | Available via [download.kiwix.org/zim/](https://download.kiwix.org/zim/) — search for `wikimed` in the `other/` subdirectory |

---

## 6. What Remains To Do

### Core Logic (not yet created)
- [ ] **LlamaManager.kt** — Load GGUF models, profile device RAM (`ActivityManager.MemoryInfo`), run inference via `LlamaModel.generateStream()`, expose pause/cancel
- [ ] **ReActAgent.kt** — Token interception loop: accumulate streaming tokens, detect `[SEARCH: ...]` or `[READ: ...]` patterns, pause stream, execute ZimManager tool, inject results, resume generation

### Jetpack Compose UI (not yet created)
- [ ] **MainApp.kt** — Bottom navigation bar with 3 tabs (Chat, Knowledge Base, Settings)
- [ ] **ChatScreen.kt** — Message list (user/assistant/system bubbles), text input, thinking animations
- [ ] **KnowledgeBaseScreen.kt** — ZIM catalog, download status, manual article browser
- [ ] **SettingsScreen.kt** — RAM/storage profiling, model download catalog with eligibility checks

### MainActivity Migration
- [ ] **MainActivity.kt** — Remove XML `setContentView`, set Compose content with `MainApp` theme

### Verification
- [ ] Full Gradle compile
- [ ] Tab navigation on emulator/device
- [ ] Model download and load
- [ ] ZIM download, load, search, and read
- [ ] End-to-end ReAct agent test (ask medical question → agent searches WikiMed → returns answer)
