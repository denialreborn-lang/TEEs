package com.example.keyboxstudio.ui.profiles

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keyboxstudio.model.ConfigProfile
import com.example.keyboxstudio.ui.components.GlassHeaderToolbar
import com.example.keyboxstudio.ui.components.PackagePickerDialog

@Composable
fun ProfilesScreen(viewModel: ProfilesViewModel = viewModel()) {
    val profiles by viewModel.profiles.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportProfilesToUri(it) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importProfilesFromUri(it, replaceExisting = false) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassHeaderToolbar(
                title = "Profil Konfigurasi",
                subtitle = "${profiles.size} profil tersimpan",
                actions = {
                    IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = "Impor JSON", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        enabled = profiles.isNotEmpty(),
                        onClick = { exportLauncher.launch("keybox_profiles_backup.json") }
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Ekspor JSON", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah Profil", tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            )

            if (profiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada profil tersimpan. Ketuk ikon '+' di toolbar atas untuk membuat profil baru.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        ProfileCard(
                            profile = profile,
                            onSelectActive = { viewModel.setActiveProfile(profile.id) },
                            onAddPackage = { pkg -> viewModel.addPackageToProfile(profile.id, pkg) },
                            onReplacePackages = { pkgs -> viewModel.replaceProfilePackages(profile.id, pkgs) },
                            onRemovePackage = { pkg -> viewModel.removePackageFromProfile(profile.id, pkg) },
                            onDeleteProfile = { viewModel.deleteProfile(profile.id) }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
        )
    }

    if (showCreateDialog) {
        CreateProfileDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, osPatch, vendorPatch, packages ->
                viewModel.addProfile(name, osPatch, vendorPatch, packages)
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileCard(
    profile: ConfigProfile,
    onSelectActive: () -> Unit,
    onAddPackage: (String) -> Unit,
    onReplacePackages: (Collection<String>) -> Unit,
    onRemovePackage: (String) -> Unit,
    onDeleteProfile: () -> Unit
) {
    var newPackageInput by remember { mutableStateOf("") }
    var showPackagePicker by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = profile.isActive, onClick = onSelectActive)
                    Column {
                        Text(profile.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "OS Patch: ${profile.osPatchLevel.ifEmpty { "-" }} | Vendor: ${profile.vendorPatchLevel.ifEmpty { "-" }}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                TextButton(onClick = onDeleteProfile) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                profile.targetPackages.forEach { pkg ->
                    InputChip(
                        selected = false,
                        onClick = { onRemovePackage(pkg) },
                        label = { Text("$pkg  ×", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newPackageInput,
                    onValueChange = { newPackageInput = it },
                    placeholder = { Text("com.example.app") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        onAddPackage(newPackageInput)
                        newPackageInput = ""
                    }
                ) {
                    Text("Tambah")
                }
                OutlinedButton(onClick = { showPackagePicker = true }) {
                    Text("Pilih App")
                }
            }
        }
    }

    if (showPackagePicker) {
        PackagePickerDialog(
            alreadySelectedPackages = profile.targetPackages.toSet(),
            onDismiss = { showPackagePicker = false },
            onConfirmSelection = { updatedSet ->
                onReplacePackages(updatedSet)
                showPackagePicker = false
            }
        )
    }
}

@Composable
private fun CreateProfileDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, osPatch: String, vendorPatch: String, packages: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var osPatch by remember { mutableStateOf("2026-11") }
    var vendorPatch by remember { mutableStateOf("2026-11-01") }
    var packages by remember { mutableStateOf("com.google.android.gms") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Profil") }, singleLine = true)
                OutlinedTextField(value = osPatch, onValueChange = { osPatch = it }, label = { Text("OS Patch Level") }, singleLine = true)
                OutlinedTextField(value = vendorPatch, onValueChange = { vendorPatch = it }, label = { Text("Vendor Patch Level") }, singleLine = true)
                OutlinedTextField(value = packages, onValueChange = { packages = it }, label = { Text("Daftar Package (pisahkan baris/koma)") }, minLines = 3)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, osPatch, vendorPatch, packages) }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
