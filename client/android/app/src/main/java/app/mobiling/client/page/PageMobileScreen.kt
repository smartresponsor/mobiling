package app.mobiling.client.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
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
import app.mobiling.client.contract.page.MobilePagePayload
import kotlinx.coroutines.launch
import app.mobiling.client.contract.page.MobilePageSummary

@Composable
fun PageMobileScreen(
    pageFeatureBridge: PageFeatureBridge?,
    slug: String? = null,
) {
    var activeSlug by remember { mutableStateOf(slug) }
    var pages by remember { mutableStateOf<List<MobilePageSummary>>(emptyList()) }
    var page by remember { mutableStateOf<MobilePagePayload?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var acceptedText by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pageFeatureBridge, activeSlug) {
        if (pageFeatureBridge == null) {
            errorText = "Page bridge is not configured."
            return@LaunchedEffect
        }
        isLoading = true
        try {
            if (activeSlug == null) {
                pages = pageFeatureBridge.list()
                page = null
            } else {
                page = pageFeatureBridge.view(activeSlug ?: "")
                pages = emptyList()
            }
            errorText = null
        } catch (exception: Exception) {
            errorText = exception.message ?: "Page could not be loaded."
        } finally {
            isLoading = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pages", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
        if (activeSlug != null) Button(onClick = { activeSlug = null }) { Text("All pages") }
        if (isLoading) Text("Loading page…", modifier = Modifier.padding(horizontal = 16.dp))
        errorText?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
        acceptedText?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
        page?.let { currentPage ->
            Text(currentPage.title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            Text(currentPage.bodyText.ifBlank { currentPage.bodyHtml ?: "No page content." }, modifier = Modifier.padding(horizontal = 16.dp))
            if (currentPage.acceptanceRequired && !currentPage.accepted) {
                Text("Acceptance required", modifier = Modifier.padding(horizontal = 16.dp))
                Button(onClick = {
                    val revisionNumber = currentPage.revisionNumber
                    val checksum = currentPage.checksum
                    if (revisionNumber != null && checksum != null && pageFeatureBridge != null) {
                        coroutineScope.launch {
                            try {
                                pageFeatureBridge.accept(currentPage.slug, revisionNumber, checksum)
                                page = currentPage.copy(accepted = true)
                                acceptedText = "Page accepted."
                                errorText = null
                            } catch (exception: Exception) {
                                errorText = exception.message ?: "Page acceptance failed."
                            }
                        }
                    } else {
                        errorText = "Page revision is not ready for acceptance."
                    }
                }, modifier = Modifier.padding(horizontal = 16.dp)) { Text("Accept") }
            }
        }
        pages.forEach { item ->
            ListItem(
                headlineContent = { Text(item.title) },
                supportingContent = { Text(item.slug) },
                modifier = Modifier.clickable { activeSlug = item.slug },
            )
        }
    }
}
