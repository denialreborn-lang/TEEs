package com.example.keyboxstudio.ui.inspector

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keyboxstudio.ui.components.AuthorityBadge

@Composable
fun InspectorScreen(viewModel: InspectorViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.inspectKeyboxFromUri(context, it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { filePickerLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) }) {
                Text("Pilih Keybox XML")
            }
            OutlinedButton(onClick = { viewModel.runLiveDeviceTest(useEcdsa = true) }) {
                Text("Tes Device")
            }
        }

        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        state.errorMessage?.let { error ->
            Text(text = "Error: $error", color = MaterialTheme.colorScheme.error)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.attestationInfo?.let { info ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Attestation Extension", style = MaterialTheme.typography.titleMedium)
                            Text("Security Level: ${info.attestationSecurityLevel.label}")
                            Text("Boot State: ${info.verifiedBootState.label}")
                            Text("Device Locked: ${info.deviceLocked ?: "N/A"}")
                            Text("OS Patch: ${info.osPatchLevel ?: "N/A"}")
                        }
                    }
                }
            }

            items(state.chains) { chain ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kunci ${chain.algorithm.uppercase()}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            AuthorityBadge(authority = chain.rootAuthority)
                        }

                        Text(
                            text = if (chain.isChainIntact && !chain.hasExpiredCert) {
                                "Status Rantai: Valid & Aktif"
                            } else {
                                "Status Rantai: Perlu Perhatian (Valid=${chain.isChainIntact}, Expired=${chain.hasExpiredCert})"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )

                        chain.certificates.forEach { cert ->
                            Text("• [${cert.index}] ${cert.subject}", style = MaterialTheme.typography.bodySmall)
                            Text("  Berlaku s/d: ${cert.notAfter}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}