package com.example.feature.apkstudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.apk.ApkAnalysisResult
import com.example.core.apk.ApkRebuildResult
import com.example.core.apk.ApkZipEntryInfo
import com.example.core.apk.StagedApkMod
import com.example.core.data.ModProfileEntity
import com.example.core.data.ProjectEntity
import com.example.core.data.StudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ApkStudioTab(val label: String) {
    ANALYZER("Analyzer"),
    BRANDING("Branding"),
    RESOURCES("Resources"),
    VIEWER("Code & XML"),
    BUILD("Build & Sign")
}

data class ApkStudioUiState(
    val activeProject: ProjectEntity? = null,
    val analysis: ApkAnalysisResult? = null,
    val selectedTab: ApkStudioTab = ApkStudioTab.ANALYZER,
    val stagedMod: StagedApkMod = StagedApkMod(),
    val isLoading: Boolean = false,
    val progress: Float = 0f,
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val previewEntry: ApkZipEntryInfo? = null,
    val previewText: String? = null,
    val previewBitmap: Bitmap? = null,
    val rebuildResult: ApkRebuildResult? = null,
    val resourceSearchQuery: String = "",
    val stringSearchQuery: String = "",
    val signV1: Boolean = true,
    val signV2: Boolean = true
)

class ApkStudioViewModel(
    private val context: Context,
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ApkStudioUiState())
    val uiState: StateFlow<ApkStudioUiState> = _uiState.asStateFlow()

    fun selectTab(tab: ApkStudioTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun importApk(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    progress = 0.25f,
                    progressMessage = "Copying & analyzing APK safely...",
                    errorMessage = null,
                    rebuildResult = null
                )
            }
            runCatching {
                repository.importApkFromUri(uri)
            }.onSuccess { (project, analysis) ->
                _uiState.update {
                    it.copy(
                        activeProject = project,
                        analysis = analysis,
                        stagedMod = StagedApkMod(originalAppName = analysis.appLabel),
                        isLoading = false,
                        progress = 1f,
                        progressMessage = "",
                        statusBanner = "Imported '${analysis.appLabel}' (${analysis.entries.size} entries). Original APK preserved."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        progress = 0f,
                        errorMessage = "APK import failed: ${err.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun loadProject(project: ProjectEntity) {
        viewModelScope.launch {
            val originalApk = File(project.workspacePath, "original.apk")
            if (!originalApk.exists()) {
                _uiState.update { it.copy(errorMessage = "Workspace original.apk is missing for ${project.name}.") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isLoading = true,
                    progress = 0.3f,
                    progressMessage = "Analyzing ${project.name}...",
                    errorMessage = null,
                    rebuildResult = null
                )
            }
            repository.touchProject(project.id)
            runCatching {
                repository.apkAnalyzer.analyze(project.id, originalApk)
            }.onSuccess { analysis ->
                _uiState.update {
                    it.copy(
                        activeProject = project,
                        analysis = analysis,
                        stagedMod = StagedApkMod(originalAppName = analysis.appLabel),
                        isLoading = false,
                        progress = 1f,
                        progressMessage = ""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to analyze APK: ${err.message}"
                    )
                }
            }
        }
    }

    fun stageAppName(newName: String) {
        val current = _uiState.value
        val updated = current.stagedMod.copy(
            newAppName = newName.trim().ifBlank { null }
        )
        _uiState.update { it.copy(stagedMod = updated) }
        syncStagedCount(updated.totalEditsCount)
    }

    fun stageArscString(index: Int, newValue: String) {
        val current = _uiState.value
        val map = current.stagedMod.arscStringPatches.toMutableMap()
        map[index] = newValue
        val updated = current.stagedMod.copy(arscStringPatches = map)
        _uiState.update {
            it.copy(
                stagedMod = updated,
                statusBanner = "Staged string #$index update."
            )
        }
        syncStagedCount(updated.totalEditsCount)
    }

    fun stageImageReplacement(entryPath: String, imageUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        val analysis = _uiState.value.analysis ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val originalBmp = repository.apkAnalyzer.readEntryBitmap(analysis.apkFile, entryPath)
                    val inputBmp = context.contentResolver.openInputStream(imageUri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: throw IllegalStateException("Unable to decode selected image.")

                    val targetW = (originalBmp?.width ?: inputBmp.width).coerceIn(32, 1024)
                    val targetH = (originalBmp?.height ?: inputBmp.height).coerceIn(32, 1024)
                    val scaled = if (inputBmp.width != targetW || inputBmp.height != targetH) {
                        Bitmap.createScaledBitmap(inputBmp, targetW, targetH, true)
                    } else {
                        inputBmp
                    }

                    val stagedDir = File(project.workspacePath, "staged").apply { mkdirs() }
                    val safeFile = File(stagedDir, entryPath.replace('/', '_'))
                    val format = if (entryPath.lowercase().endsWith(".jpg") || entryPath.lowercase().endsWith(".jpeg")) {
                        Bitmap.CompressFormat.JPEG
                    } else {
                        Bitmap.CompressFormat.PNG
                    }
                    safeFile.outputStream().use { out ->
                        scaled.compress(format, 95, out)
                    }
                    safeFile
                }
            }.onSuccess { stagedFile ->
                val map = _uiState.value.stagedMod.replacedFiles.toMutableMap()
                map[entryPath] = stagedFile
                val updated = _uiState.value.stagedMod.copy(replacedFiles = map)
                _uiState.update {
                    it.copy(
                        stagedMod = updated,
                        statusBanner = "Staged image replacement for ${entryPath.substringAfterLast('/')}"
                    )
                }
                syncStagedCount(updated.totalEditsCount)
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Image staging failed: ${err.message}") }
            }
        }
    }

    fun stageIconReplacementForAllMipmaps(imageUri: Uri) {
        val analysis = _uiState.value.analysis ?: return
        val iconEntries = analysis.entries.filter {
            it.isImage && (it.path.contains("ic_launcher") && !it.path.contains("background"))
        }
        if (iconEntries.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "No raster ic_launcher PNG/WEBP entries found. Select a specific image in Resources tab.")
            }
            return
        }
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val srcBmp = context.contentResolver.openInputStream(imageUri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: throw IllegalStateException("Cannot decode selected icon image.")
                    val stagedDir = File(project.workspacePath, "staged").apply { mkdirs() }
                    val replacements = mutableMapOf<String, File>()
                    for (entry in iconEntries) {
                        val orig = repository.apkAnalyzer.readEntryBitmap(analysis.apkFile, entry.path)
                        val w = (orig?.width ?: 192).coerceIn(48, 512)
                        val h = (orig?.height ?: 192).coerceIn(48, 512)
                        val scaled = Bitmap.createScaledBitmap(srcBmp, w, h, true)
                        val outFile = File(stagedDir, entry.path.replace('/', '_'))
                        outFile.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 95, it) }
                        replacements[entry.path] = outFile
                    }
                    replacements
                }
            }.onSuccess { replacements ->
                val map = _uiState.value.stagedMod.replacedFiles.toMutableMap().apply { putAll(replacements) }
                val updated = _uiState.value.stagedMod.copy(replacedFiles = map)
                _uiState.update {
                    it.copy(
                        stagedMod = updated,
                        statusBanner = "Staged replacement across ${replacements.size} launcher icon asset(s)."
                    )
                }
                syncStagedCount(updated.totalEditsCount)
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Icon replacement failed: ${err.message}") }
            }
        }
    }

    fun stageTextReplacement(entryPath: String, newText: String) {
        val map = _uiState.value.stagedMod.replacedTextEntries.toMutableMap()
        map[entryPath] = newText
        val updated = _uiState.value.stagedMod.copy(replacedTextEntries = map)
        _uiState.update {
            it.copy(
                stagedMod = updated,
                previewText = newText,
                statusBanner = "Staged text edit for ${entryPath.substringAfterLast('/')}"
            )
        }
        syncStagedCount(updated.totalEditsCount)
    }

    fun toggleCleanupEntry(entryPath: String) {
        val set = _uiState.value.stagedMod.removedEntries.toMutableSet()
        if (!set.add(entryPath)) set.remove(entryPath)
        val updated = _uiState.value.stagedMod.copy(removedEntries = set)
        _uiState.update { it.copy(stagedMod = updated) }
        syncStagedCount(updated.totalEditsCount)
    }

    fun stageAllCleanupCandidates() {
        val candidates = _uiState.value.analysis?.cleanupCandidates ?: return
        val set = _uiState.value.stagedMod.removedEntries.toMutableSet()
        candidates.forEach { set.add(it.path) }
        val updated = _uiState.value.stagedMod.copy(removedEntries = set)
        _uiState.update {
            it.copy(
                stagedMod = updated,
                statusBanner = "Staged ${candidates.size} redundant metadata/debug entries for cleanup."
            )
        }
        syncStagedCount(updated.totalEditsCount)
    }

    fun applyModProfile(profile: ModProfileEntity) {
        val analysis = _uiState.value.analysis ?: return
        var updated = _uiState.value.stagedMod
        if (profile.targetAppName.isNotBlank()) {
            updated = updated.copy(newAppName = profile.targetAppName)
        }
        if (profile.cleanMetadata) {
            val cleanSet = updated.removedEntries.toMutableSet()
            analysis.cleanupCandidates.forEach { cleanSet.add(it.path) }
            updated = updated.copy(removedEntries = cleanSet)
        }
        _uiState.update {
            it.copy(
                stagedMod = updated,
                signV1 = profile.signV1,
                signV2 = profile.signV2,
                statusBanner = "Applied profile '${profile.name}' to current APK workspace."
            )
        }
        syncStagedCount(updated.totalEditsCount)
    }

    fun restoreOriginal() {
        val project = _uiState.value.activeProject ?: return
        val analysis = _uiState.value.analysis ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(project.workspacePath, "staged").deleteRecursively()
                File(project.workspacePath, "staged").mkdirs()
            }
            val reset = StagedApkMod(originalAppName = analysis.appLabel)
            _uiState.update {
                it.copy(
                    stagedMod = reset,
                    rebuildResult = null,
                    statusBanner = "Restored original resources. All staged edits cleared."
                )
            }
            syncStagedCount(0)
        }
    }

    fun openEntryPreview(entry: ApkZipEntryInfo) {
        val analysis = _uiState.value.analysis ?: return
        viewModelScope.launch {
            val stagedFile = _uiState.value.stagedMod.replacedFiles[entry.path]
            val stagedText = _uiState.value.stagedMod.replacedTextEntries[entry.path]
            when {
                entry.isImage -> {
                    val bmp = withContext(Dispatchers.IO) {
                        if (stagedFile != null && stagedFile.exists()) {
                            BitmapFactory.decodeFile(stagedFile.absolutePath)
                        } else {
                            repository.apkAnalyzer.readEntryBitmap(analysis.apkFile, entry.path)
                        }
                    }
                    _uiState.update {
                        it.copy(previewEntry = entry, previewBitmap = bmp, previewText = null)
                    }
                }
                entry.isTextOrXml -> {
                    val txt = stagedText ?: repository.apkAnalyzer.readEntryPreviewText(analysis.apkFile, entry.path)
                    _uiState.update {
                        it.copy(previewEntry = entry, previewText = txt, previewBitmap = null)
                    }
                }
                else -> {
                    _uiState.update {
                        it.copy(
                            previewEntry = entry,
                            previewText = "Binary entry: ${entry.path}\nCompressed: ${entry.compressedSize} B\nUncompressed: ${entry.uncompressedSize} B\nCRC32: 0x${entry.crc.toString(16)}",
                            previewBitmap = null
                        )
                    }
                }
            }
        }
    }

    fun closeEntryPreview() {
        _uiState.update { it.copy(previewEntry = null, previewText = null, previewBitmap = null) }
    }

    fun updateSearchQueries(resourceQuery: String? = null, stringQuery: String? = null) {
        _uiState.update {
            it.copy(
                resourceSearchQuery = resourceQuery ?: it.resourceSearchQuery,
                stringSearchQuery = stringQuery ?: it.stringSearchQuery
            )
        }
    }

    fun setSigningOptions(v1: Boolean, v2: Boolean) {
        _uiState.update { it.copy(signV1 = v1, signV2 = v2) }
    }

    fun rebuildAndSignApk() {
        val project = _uiState.value.activeProject ?: return
        val analysis = _uiState.value.analysis ?: return
        val state = _uiState.value
        if (!state.signV1 && !state.signV2) {
            _uiState.update { it.copy(errorMessage = "Enable at least v1 or v2 signature scheme before signing.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    progress = 0.05f,
                    progressMessage = "Preparing APK rebuild...",
                    errorMessage = null
                )
            }
            val settings = repository.settingsStore.settingsFlow.first()
            runCatching {
                repository.apkRebuilder.rebuildAndSign(
                    originalApk = analysis.apkFile,
                    workspaceDir = File(project.workspacePath),
                    stagedMod = state.stagedMod,
                    keystoreAlias = settings.keystoreAlias,
                    keystoreCn = settings.keystoreCn,
                    signV1 = state.signV1,
                    signV2 = state.signV2,
                    onProgress = { p, msg ->
                        _uiState.update { it.copy(progress = p, progressMessage = msg) }
                    }
                )
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        progress = 1f,
                        progressMessage = "",
                        rebuildResult = res,
                        statusBanner = "Built & signed ${res.outputApk.name} (${res.modificationsApplied} edits applied)."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        progress = 0f,
                        errorMessage = "Rebuild failed: ${err.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun exportRebuiltApk(destUri: Uri) {
        val outputApk = _uiState.value.rebuildResult?.outputApk ?: return
        viewModelScope.launch {
            runCatching {
                repository.exportFileToUri(outputApk, destUri)
            }.onSuccess { bytes ->
                _uiState.update {
                    it.copy(statusBanner = "Exported signed APK (${bytes / 1024} KB) successfully!")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Export failed: ${err.message}") }
            }
        }
    }

    private fun syncStagedCount(count: Int) {
        val projectId = _uiState.value.activeProject?.id ?: return
        viewModelScope.launch {
            repository.updateProjectStagedCount(projectId, count)
        }
    }

    class Factory(
        private val context: Context,
        private val repository: StudioRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ApkStudioViewModel(context.applicationContext, repository) as T
        }
    }
}
