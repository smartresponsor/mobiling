package app.mobiling.client.vendor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mobiling.client.contract.vendor.profile.VendorMobileProfileUpdateRequest
import app.mobiling.client.data.vendor.profile.VendorProfileGateway
import app.mobiling.client.ui.vendor.profile.VendorMobileProfileScreenContract
import app.mobiling.client.usecase.vendor.profile.VendorLoadProfileUseCase
import app.mobiling.client.usecase.vendor.profile.VendorUpdateProfileUseCase
import kotlinx.coroutines.launch

@Composable
fun VendorMobileProfileScreen(
    vendorId: String?,
    vendorProfileGateway: VendorProfileGateway?,
) {
    var profile by remember { mutableStateOf<VendorMobileProfileScreenContract?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var displayName by remember { mutableStateOf("") }
    var brandName by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(vendorId, vendorProfileGateway) {
        profile = null
        errorMessage = null

        if (vendorId.isNullOrBlank()) {
            errorMessage = "Profile requires an active vendor session."
            return@LaunchedEffect
        }

        if (vendorProfileGateway == null) {
            errorMessage = "Vendor profile gateway is not available."
            return@LaunchedEffect
        }

        try {
            val loadedProfile = VendorMobileProfileScreenContract.from(
                VendorLoadProfileUseCase(vendorProfileGateway).invoke(vendorId),
            )
            profile = loadedProfile
            displayName = loadedProfile.title
            brandName = loadedProfile.brandName.orEmpty()
            about = loadedProfile.about.orEmpty()
            website = loadedProfile.website.orEmpty()
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Vendor profile is temporarily unavailable."
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("My Profile", fontWeight = FontWeight.Bold)
        }

        when {
            errorMessage != null -> item {
                Text(errorMessage ?: "Vendor profile is temporarily unavailable.")
            }

            profile == null -> item {
                Text("Loading vendor profile...")
            }

            else -> {
                val currentProfile = profile ?: return@LazyColumn

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(currentProfile.title, fontWeight = FontWeight.SemiBold)
                        ProfileField("Vendor ID", currentProfile.vendorId)
                        ProfileField("Brand", currentProfile.brandName)
                        ProfileField("Status", currentProfile.status)
                        ProfileField("Publication", currentProfile.publicationStatus)
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Completion: ${currentProfile.completionPercent}%")
                        LinearProgressIndicator(
                            progress = currentProfile.completionPercent / 100f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(if (currentProfile.readyForPublishing) "Ready for publishing" else "Not ready yet")
                            },
                        )
                    }
                }

                item {
                    ProfileField("Next action", currentProfile.nextAction)
                    ProfileField("About", currentProfile.about)
                    ProfileField("Website", currentProfile.website)
                    ProfileField("Avatar URL", currentProfile.avatarUrl)
                    ProfileField("Cover URL", currentProfile.coverUrl)
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Edit profile", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = brandName, onValueChange = { brandName = it }, label = { Text("Brand name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = about, onValueChange = { about = it }, label = { Text("About") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            enabled = !saving,
                            onClick = {
                                val activeVendorId = vendorId ?: return@Button
                                val gateway = vendorProfileGateway ?: return@Button
                                saving = true
                                saveMessage = null
                                coroutineScope.launch {
                                    try {
                                        val updated = VendorUpdateProfileUseCase(gateway).invoke(
                                            activeVendorId,
                                            VendorMobileProfileUpdateRequest(
                                                displayName = displayName,
                                                brandName = brandName,
                                                about = about,
                                                website = website,
                                                avatarUrl = currentProfile.avatarUrl,
                                                coverUrl = currentProfile.coverUrl,
                                            ),
                                        )
                                        profile = VendorMobileProfileScreenContract.from(updated)
                                        saveMessage = "Vendor profile saved."
                                    } catch (exception: Exception) {
                                        saveMessage = exception.message ?: "Vendor profile could not be saved."
                                    } finally {
                                        saving = false
                                    }
                                }
                            },
                        ) { Text(if (saving) "Saving..." else "Save profile") }
                        saveMessage?.let { Text(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String?) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Text(value?.takeIf { it.isNotBlank() } ?: "—")
    }
}
