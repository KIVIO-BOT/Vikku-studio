package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ModProfileEntity
import com.example.core.data.ProjectEntity
import com.example.core.data.StudioRepository
import com.example.core.model.AccentPreset
import com.example.core.model.PetType
import com.example.core.model.StorageStats
import com.example.core.model.StudioSettings
import com.example.core.model.ThemePreference
import com.example.core.signing.KeystoreInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class StudioMainViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    val settings: StateFlow<StudioSettings> = repository.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    val allProjects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentProjects: StateFlow<List<ProjectEntity>> = repository.recentProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modProfiles: StateFlow<List<ModProfileEntity>> = repository.modProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(
        StorageStats(0L, 0L, 0L, 0L, 0L, 0)
    )
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _keystoreInfo = MutableStateFlow(
        KeystoreInfo("vikku_dev", "Loading...", "—", "—", 2048, false)
    )
    val keystoreInfo: StateFlow<KeystoreInfo> = _keystoreInfo.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfilesIfEmpty()
            refreshStorageStats()
            refreshKeystoreInfo()
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun refreshKeystoreInfo() {
        viewModelScope.launch {
            val alias = settings.value.keystoreAlias
            _keystoreInfo.value = withContext(Dispatchers.IO) {
                repository.apkSigner.getKeystoreInfo(alias)
            }
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.deleteProject(project)
            refreshStorageStats()
            _toastMessage.value = "Deleted '${project.name}' from local workspace."
        }
    }

    fun duplicateProject(project: ProjectEntity) {
        viewModelScope.launch {
            val copy = repository.duplicateProject(project)
            refreshStorageStats()
            _toastMessage.value = "Created backup copy '${copy.name}'."
        }
    }

    fun exportProjectZip(project: ProjectEntity, destUri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.exportWorkspaceToZipUri(project, destUri)
            }.onSuccess { bytes ->
                _toastMessage.value = "Backed up '${project.name}' (${bytes / 1024} KB)."
            }.onFailure { err ->
                _toastMessage.value = "Backup failed: ${err.message}"
            }
        }
    }

    fun saveModProfile(
        name: String,
        description: String,
        targetAppName: String,
        cleanMetadata: Boolean,
        signV1: Boolean,
        signV2: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repository.saveModProfile(
                ModProfileEntity(
                    id = "prof_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim().ifBlank { "Custom Profile" },
                    description = description.trim().ifBlank { "Reusable local modification preset" },
                    targetAppName = targetAppName.trim(),
                    cleanMetadata = cleanMetadata,
                    stripUnusedLocales = false,
                    signV1 = signV1,
                    signV2 = signV2,
                    createdAt = now,
                    lastUsedAt = now
                )
            )
            _toastMessage.value = "Saved modification profile '$name'."
        }
    }

    fun deleteModProfile(id: String) {
        viewModelScope.launch {
            repository.deleteModProfile(id)
            _toastMessage.value = "Deleted modification profile."
        }
    }

    // Settings actions
    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { repository.settingsStore.setThemePreference(pref) }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { repository.settingsStore.setAccentPreset(preset) }
    }

    fun setPetType(pet: PetType) {
        viewModelScope.launch { repository.settingsStore.setPetType(pet) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setAnimationsEnabled(enabled) }
    }

    fun setParticlesEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setParticlesEnabled(enabled) }
    }

    fun setAutosaveEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setAutosaveEnabled(enabled) }
    }

    fun setShowLineNumbers(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setShowLineNumbers(enabled) }
    }

    fun setEditorFontSize(sizeSp: Int) {
        viewModelScope.launch { repository.settingsStore.setEditorFontSize(sizeSp) }
    }

    fun regenerateKeystore(alias: String, cn: String) {
        viewModelScope.launch {
            repository.settingsStore.setKeystoreIdentity(alias, cn)
            val info = withContext(Dispatchers.IO) {
                repository.apkSigner.regenerateKeystore(
                    alias.ifBlank { "vikku_dev" },
                    cn.ifBlank { "VIKKU Studio Local" }
                )
            }
            _keystoreInfo.value = info
            _toastMessage.value = "Generated new 2048-bit RSA local signing certificate."
        }
    }

    fun clearCaches() {
        viewModelScope.launch {
            val freed = repository.clearAppCaches()
            refreshStorageStats()
            _toastMessage.value = "Cleared ${freed / 1024} KB of temporary cache."
        }
    }

    class Factory(private val context: Context, private val repository: StudioRepository) :
        ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioMainViewModel(repository) as T
        }
    }
}
