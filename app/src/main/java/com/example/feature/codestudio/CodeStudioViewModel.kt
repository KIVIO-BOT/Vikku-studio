package com.example.feature.codestudio

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.code.CodeValidator
import com.example.core.data.ProjectEntity
import com.example.core.data.StudioRepository
import com.example.core.model.BuildReport
import com.example.core.model.CodeLanguage
import com.example.core.model.ProjectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class CodeStudioUiState(
    val activeProject: ProjectEntity? = null,
    val files: List<File> = emptyList(),
    val activeFile: File? = null,
    val editorText: String = "",
    val activeLanguage: CodeLanguage = CodeLanguage.KOTLIN,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
    val isDirty: Boolean = false,
    val lastSavedLabel: String = "Saved",
    val showSearchBar: Boolean = false,
    val searchQuery: String = "",
    val replaceQuery: String = "",
    val isValidating: Boolean = false,
    val buildReport: BuildReport? = null,
    val showBuildLogsSheet: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null
)

class CodeStudioViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CodeStudioUiState())
    val uiState: StateFlow<CodeStudioUiState> = _uiState.asStateFlow()

    private var autosaveJob: Job? = null

    fun clearMessages() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null) }
    }

    fun createProject(name: String, type: ProjectType, packageName: String) {
        viewModelScope.launch {
            runCatching {
                repository.createCodingProject(name, type, packageName)
            }.onSuccess { entity ->
                openProject(entity)
                _uiState.update { it.copy(statusBanner = "Created ${type.label} project '${entity.name}'.") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Project creation failed: ${err.message}") }
            }
        }
    }

    fun openProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.touchProject(project.id)
            val files = repository.listWorkspaceFiles(project.workspacePath)
            val firstFile = files.firstOrNull {
                val lang = CodeLanguage.fromFileName(it.name)
                lang != CodeLanguage.PLAIN || it.name.endsWith(".md") || it.name.endsWith(".txt")
            } ?: files.firstOrNull()

            val text = firstFile?.let { f ->
                withContext(Dispatchers.IO) { runCatching { f.readText() }.getOrDefault("") }
            }.orEmpty()

            _uiState.update {
                it.copy(
                    activeProject = project,
                    files = files,
                    activeFile = firstFile,
                    editorText = text,
                    activeLanguage = firstFile?.let { f -> CodeLanguage.fromFileName(f.name) } ?: CodeLanguage.KOTLIN,
                    undoStack = emptyList(),
                    redoStack = emptyList(),
                    isDirty = false,
                    lastSavedLabel = "Loaded",
                    buildReport = null
                )
            }
        }
    }

    fun selectFile(file: File) {
        saveActiveFileNow(silent = true)
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { file.readText() }.getOrDefault("")
            }
            _uiState.update {
                it.copy(
                    activeFile = file,
                    editorText = text,
                    activeLanguage = CodeLanguage.fromFileName(file.name),
                    undoStack = emptyList(),
                    redoStack = emptyList(),
                    isDirty = false,
                    lastSavedLabel = "Saved"
                )
            }
        }
    }

    fun updateEditorText(newText: String) {
        val current = _uiState.value
        if (newText == current.editorText) return

        val nextUndo = (current.undoStack + current.editorText).takeLast(40)
        _uiState.update {
            it.copy(
                editorText = newText,
                undoStack = nextUndo,
                redoStack = emptyList(),
                isDirty = true,
                lastSavedLabel = "Unsaved edits"
            )
        }

        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            val settings = repository.settingsStore.settingsFlow.first()
            if (settings.autosaveEnabled) {
                delay(750L)
                saveActiveFileNow(silent = true)
            }
        }
    }

    fun undo() {
        val current = _uiState.value
        val previous = current.undoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                editorText = previous,
                undoStack = it.undoStack.dropLast(1),
                redoStack = (it.redoStack + current.editorText).takeLast(40),
                isDirty = true,
                lastSavedLabel = "Undo applied"
            )
        }
    }

    fun redo() {
        val current = _uiState.value
        val next = current.redoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                editorText = next,
                redoStack = it.redoStack.dropLast(1),
                undoStack = (it.undoStack + current.editorText).takeLast(40),
                isDirty = true,
                lastSavedLabel = "Redo applied"
            )
        }
    }

    fun saveActiveFileNow(silent: Boolean = false) {
        val file = _uiState.value.activeFile ?: return
        val content = _uiState.value.editorText
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }
            _uiState.update {
                it.copy(
                    isDirty = false,
                    lastSavedLabel = "Autosaved",
                    statusBanner = if (!silent) "Saved ${file.name}" else it.statusBanner
                )
            }
        }
    }

    fun createNewFile(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/').replace("..", "")
        if (clean.isBlank()) return
        viewModelScope.launch {
            val root = File(project.workspacePath)
            val target = File(root, clean)
            withContext(Dispatchers.IO) {
                target.parentFile?.mkdirs()
                if (!target.exists()) {
                    target.writeText(defaultSnippetFor(clean))
                }
            }
            val updatedFiles = repository.listWorkspaceFiles(project.workspacePath)
            _uiState.update { it.copy(files = updatedFiles) }
            selectFile(target)
        }
    }

    fun deleteFile(file: File) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            val updatedFiles = repository.listWorkspaceFiles(project.workspacePath)
            _uiState.update { state ->
                val nextActive = if (state.activeFile == file) updatedFiles.firstOrNull() else state.activeFile
                state.copy(
                    files = updatedFiles,
                    activeFile = nextActive,
                    editorText = if (state.activeFile == file) "" else state.editorText,
                    statusBanner = "Deleted ${file.name}"
                )
            }
            _uiState.value.activeFile?.let { selectFile(it) }
        }
    }

    fun toggleSearchBar() {
        _uiState.update { it.copy(showSearchBar = !it.showSearchBar) }
    }

    fun updateSearch(query: String, replace: String) {
        _uiState.update { it.copy(searchQuery = query, replaceQuery = replace) }
    }

    fun replaceNext() {
        val state = _uiState.value
        if (state.searchQuery.isEmpty()) return
        val idx = state.editorText.indexOf(state.searchQuery, ignoreCase = false)
        if (idx >= 0) {
            val replaced = state.editorText.replaceRange(idx, idx + state.searchQuery.length, state.replaceQuery)
            updateEditorText(replaced)
        }
    }

    fun replaceAll() {
        val state = _uiState.value
        if (state.searchQuery.isEmpty()) return
        val replaced = state.editorText.replace(state.searchQuery, state.replaceQuery)
        if (replaced != state.editorText) {
            updateEditorText(replaced)
            _uiState.update { it.copy(statusBanner = "Replaced all matches of '${state.searchQuery}'.") }
        }
    }

    fun runLocalValidationAndBuildCheck() {
        val project = _uiState.value.activeProject ?: return
        saveActiveFileNow(silent = true)
        viewModelScope.launch {
            _uiState.update { it.copy(isValidating = true) }
            val report = CodeValidator.validateProject(project.name, File(project.workspacePath))
            _uiState.update {
                it.copy(
                    isValidating = false,
                    buildReport = report,
                    showBuildLogsSheet = true
                )
            }
        }
    }

    fun setBuildLogsVisible(visible: Boolean) {
        _uiState.update { it.copy(showBuildLogsSheet = visible) }
    }

    fun exportProjectZip(destUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        saveActiveFileNow(silent = true)
        viewModelScope.launch {
            runCatching {
                repository.exportWorkspaceToZipUri(project, destUri)
            }.onSuccess { bytes ->
                _uiState.update {
                    it.copy(statusBanner = "Exported source project ZIP (${bytes / 1024} KB).")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "ZIP export failed: ${err.message}") }
            }
        }
    }

    private fun defaultSnippetFor(fileName: String): String {
        return when (CodeLanguage.fromFileName(fileName)) {
            CodeLanguage.KOTLIN -> "package com.vikku.project\n\nfun hello() = println(\"VIKKU Studio\")\n"
            CodeLanguage.JAVA -> "public class NewClass {\n    public static void main(String[] args) {}\n}\n"
            CodeLanguage.XML -> "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n"
            CodeLanguage.HTML -> "<!DOCTYPE html>\n<html>\n<body>\n  <h1>VIKKU Studio</h1>\n</body>\n</html>\n"
            CodeLanguage.CSS -> "body {\n  margin: 0;\n  background: #07090e;\n}\n"
            CodeLanguage.JAVASCRIPT -> "console.log(\"VIKKU Studio ready\");\n"
            CodeLanguage.JSON -> "{\n  \"status\": \"ok\"\n}\n"
            CodeLanguage.MARKDOWN -> "# Notes\n\nWritten in VIKKU Studio.\n"
            CodeLanguage.SMALI -> ".class public LStudioPatch;\n.super Ljava/lang/Object;\n"
            CodeLanguage.PLAIN -> ""
        }
    }

    class Factory(private val repository: StudioRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CodeStudioViewModel(repository) as T
        }
    }
}
