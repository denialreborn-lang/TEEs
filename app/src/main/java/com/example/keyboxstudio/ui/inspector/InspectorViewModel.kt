package com.example.keyboxstudio.ui.inspector

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keyboxstudio.crypto.AttestationExtensionParser
import com.example.keyboxstudio.crypto.CertificateInspector
import com.example.keyboxstudio.crypto.KeyboxXmlParser
import com.example.keyboxstudio.crypto.RootAuthorityClassifier
import com.example.keyboxstudio.data.KeyboxRepository
import com.example.keyboxstudio.model.AttestationExtensionInfo
import com.example.keyboxstudio.model.ChainInspectionResult
import com.example.keyboxstudio.util.KeystoreTestHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class InspectorUiState(
    val isLoading: Boolean = false,
    val sourceLabel: String = "Siap memindai",
    val deviceId: String? = null,
    val hasSavedKeybox: Boolean = false,
    val chains: List<ChainInspectionResult> = emptyList(),
    val attestationInfo: AttestationExtensionInfo? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class InspectorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = KeyboxRepository(application)
    private val xmlParser = KeyboxXmlParser()
    private val authorityClassifier = RootAuthorityClassifier()
    private val certInspector = CertificateInspector(authorityClassifier)
    private val attestationParser = AttestationExtensionParser()
    private val testHelper = KeystoreTestHelper(certInspector, attestationParser)

    private val _uiState = MutableStateFlow(
        InspectorUiState(hasSavedKeybox = repository.hasSavedKeybox())
    )
    val uiState: StateFlow<InspectorUiState> = _uiState.asStateFlow()

    init {
        // Otomatis muat keybox tersimpan saat aplikasi dibuka
        repository.getSavedKeyboxFile()?.let { savedFile ->
            inspectFile(savedFile, "Keybox Tersimpan")
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, infoMessage = null)
    }

    fun inspectAndSaveKeyboxFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val savedFile = repository.importFromUri(uri)
                inspectFile(savedFile, "Keybox Diimpor & Tersimpan", "Keybox berhasil diimpor dan disimpan!")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal mengimpor file XML."
                )
            }
        }
    }

    fun updateKeyboxFromUrl(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val savedFile = repository.downloadAndSaveFromUrl(url)
                inspectFile(savedFile, "Auto-Update Keybox", "Keybox berhasil diperbarui dari URL!")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal update otomatis: ${e.message}"
                )
            }
        }
    }

    private fun inspectFile(file: File, label: String, toastMsg: String? = null) {
        try {
            val parsed = file.inputStream().use { stream -> xmlParser.parse(stream) }
            if (parsed.keys.isEmpty()) {
                throw IllegalArgumentException("Tidak ditemukan tag <Key> valid di dalam XML.")
            }

            val inspectedChains = parsed.keys.map { certInspector.inspect(it) }
            val firstLeaf = parsed.keys.firstOrNull()?.certificates?.firstOrNull()
            val attInfo = firstLeaf?.let { attestationParser.parse(it) }

            _uiState.value = InspectorUiState(
                isLoading = false,
                sourceLabel = label,
                deviceId = parsed.deviceId,
                hasSavedKeybox = true,
                chains = inspectedChains,
                attestationInfo = attInfo,
                infoMessage = toastMsg
            )
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                errorMessage = e.message ?: "Gagal membaca struktur XML."
            )
        }
    }

    fun runLiveDeviceTest(useEcdsa: Boolean = true, preferStrongBox: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            testHelper.runDeviceAttestationTest(useEcdsa, preferStrongBox)
                .onSuccess { result ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        sourceLabel = if (result.usedStrongBox) "Hardware StrongBox" else "Device TEE",
                        chains = listOf(result.chainResult),
                        attestationInfo = result.attestationInfo
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Gagal menjalankan tes perangkat."
                    )
                }
        }
    }
}
