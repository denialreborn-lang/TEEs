package com.example.keyboxstudio.ui.profiles

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keyboxstudio.data.ProfileStorage
import com.example.keyboxstudio.model.ConfigProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.util.UUID

class ProfilesViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = ProfileStorage(application)

    val profiles: StateFlow<List<ConfigProfile>> = storage.profilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun addProfile(name: String, osPatchLevel: String, vendorPatchLevel: String, rawPackages: String) {
        viewModelScope.launch {
            val current = storage.profilesFlow.first()
            val cleanedPackages = rawPackages
                .lines()
                .flatMap { it.split(",") }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

            val newProfile = ConfigProfile(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifEmpty { "Profil ${current.size + 1}" },
                osPatchLevel = osPatchLevel.trim(),
                vendorPatchLevel = vendorPatchLevel.trim(),
                targetPackages = cleanedPackages,
                isActive = current.isEmpty()
            )
            storage.saveProfiles(current + newProfile)
        }
    }

    fun setActiveProfile(profileId: String) {
        viewModelScope.launch {
            val updated = storage.profilesFlow.first().map { profile ->
                profile.copy(isActive = profile.id == profileId)
            }
            storage.saveProfiles(updated)
        }
    }

    fun addPackageToProfile(profileId: String, packageName: String) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty()) return

        viewModelScope.launch {
            val updated = storage.profilesFlow.first().map { profile ->
                if (profile.id == profileId && cleanPkg !in profile.targetPackages) {
                    profile.copy(targetPackages = profile.targetPackages + cleanPkg)
                } else {
                    profile
                }
            }
            storage.saveProfiles(updated)
        }
    }

    fun replaceProfilePackages(profileId: String, packages: Collection<String>) {
        val cleaned = packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        viewModelScope.launch {
            val updated = storage.profilesFlow.first().map { profile ->
                if (profile.id == profileId) {
                    profile.copy(targetPackages = cleaned)
                } else {
                    profile
                }
            }
            storage.saveProfiles(updated)
        }
    }

    fun removePackageFromProfile(profileId: String, packageName: String) {
        viewModelScope.launch {
            val updated = storage.profilesFlow.first().map { profile ->
                if (profile.id == profileId) {
                    profile.copy(targetPackages = profile.targetPackages - packageName)
                } else {
                    profile
                }
            }
            storage.saveProfiles(updated)
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            val filtered = storage.profilesFlow.first().filterNot { it.id == profileId }
            storage.saveProfiles(filtered)
        }
    }

    fun exportProfilesToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val current = storage.profilesFlow.first()
                if (current.isEmpty()) {
                    _statusMessage.value = "Tidak ada profil untuk diekspor."
                    return@launch
                }
                val jsonString = storage.encodeProfiles(current)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonString.toByteArray(StandardCharsets.UTF_8))
                } ?: throw IllegalStateException("Gagal membuka stream tulis file.")
                _statusMessage.value = "Berhasil mengekspor ${current.size} profil."
            } catch (e: Exception) {
                _statusMessage.value = "Gagal ekspor: ${e.message}"
            }
        }
    }

    fun importProfilesFromUri(uri: Uri, replaceExisting: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val rawText = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(StandardCharsets.UTF_8).readText()
                } ?: throw IllegalStateException("Gagal membaca file JSON.")

                val imported = storage.decodeProfiles(rawText)
                if (imported.isEmpty()) {
                    _statusMessage.value = "File JSON tidak berisi profil yang valid."
                    return@launch
                }

                val finalProfiles = if (replaceExisting) {
                    imported
                } else {
                    val existing = storage.profilesFlow.first()
                    val existingIds = existing.map { it.id }.toSet()
                    val normalizedNew = imported.map { profile ->
                        val safeId = if (profile.id in existingIds) UUID.randomUUID().toString() else profile.id
                        val keepActive = if (existing.any { it.isActive }) false else profile.isActive
                        profile.copy(id = safeId, isActive = keepActive)
                    }
                    existing + normalizedNew
                }

                storage.saveProfiles(finalProfiles)
                _statusMessage.value = "Berhasil mengimpor ${imported.size} profil."
            } catch (e: Exception) {
                _statusMessage.value = "Gagal impor: ${e.message}"
            }
        }
    }
}