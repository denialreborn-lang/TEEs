package com.example.keyboxstudio.ui.inspector

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.keyboxstudio.crypto.AttestationExtensionParser
import com.example.keyboxstudio.crypto.CertificateInspector
import com.example.keyboxstudio.crypto.KeyboxXmlParser
import com.example.keyboxstudio.crypto.RootAuthorityClassifier
import com.example.keyboxstudio.model.AttestationExtensionInfo
import com.example.keyboxstudio.model.ChainInspectionResult
import com.example.keyboxstudio.util.KeystoreTestHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InspectorUiState(
    val isLoading: Boolean = false,
    val sourceLabel: String = "",
    val deviceId: String? = null,
    val chains: List<ChainInspectionResult> = emptyList(),
    val attestationInfo: AttestationExtensionInfo? = null,
    val errorMessage: String? = null
)

class InspectorViewModel : ViewModel() {

    private val xmlParser = KeyboxXmlParser()
    private val authorityClassifier = RootAuthorityClassifier()
    private val certInspector = CertificateInspector(authorityClassifier)
    private val attestationParser = AttestationExtensionParser()
    private val testHelper = KeystoreTestHelper(certInspector, attestationParser)

    private val _uiState = MutableStateFlow(InspectorUiState())
    val uiState: StateFlow<InspectorUiState> = _uiState.asStateFlow()

    fun inspectKeyboxFromUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = InspectorUiState(isLoading = true)
            try {
                val parsed = context.contentResolver.openInputStream(uri)?.use { stream ->
                    xmlParser.parse(stream)
                } ?: throw IllegalStateException("Gagal membuka file XML.")

                if (parsed.keys.isEmpty()) {
                    throw IllegalArgumentException("Tidak ditemukan tag <Key> valid di dalam XML.")
                }

                val inspectedChains = parsed.keys.map { keyEntry ->
                    certInspector.inspect(keyEntry)
                }

                val firstLeaf = parsed.keys.firstOrNull()?.certificates?.firstOrNull()
                val attInfo = firstLeaf?.let { attestationParser.parse(it) }

                _uiState.value = InspectorUiState(
                    isLoading = false,
                    sourceLabel = "File Keybox XML",
                    deviceId = parsed.deviceId,
                    chains = inspectedChains,
                    attestationInfo = attInfo
                )
            } catch (e: Exception) {
                _uiState.value = InspectorUiState(
                    isLoading = false,
                    errorMessage = e.message ?: "Terjadi kesalahan saat membaca file."
                )
            }
        }
    }

    fun runLiveDeviceTest(useEcdsa: Boolean = true, preferStrongBox: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = InspectorUiState(isLoading = true)
            testHelper.runDeviceAttestationTest(useEcdsa, preferStrongBox)
                .onSuccess { result ->
                    _uiState.value = InspectorUiState(
                        isLoading = false,
                        sourceLabel = if (result.usedStrongBox) "Device StrongBox" else "Device TEE",
                        chains = listOf(result.chainResult),
                        attestationInfo = result.attestationInfo
                    )
                }
                .onFailure { error ->
                    _uiState.value = InspectorUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Gagal menjalankan tes perangkat."
                    )
                }
        }
    }
}