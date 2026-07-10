package app.mobiling.client.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mobiling.client.contract.catalog.browse.CatalogListNodeQuery
import app.mobiling.client.contract.catalog.browse.CatalogNodeSummary
import app.mobiling.client.contract.catalog.detail.CatalogNodeDetailPayload

@Composable
fun CatalogMobileScreen(
    catalogFeatureBridge: CatalogFeatureBridge?,
    parentNodeId: String? = null,
    searchText: String? = null,
    catalogNodeId: String? = null,
) {
    var activeParentNodeId by remember { mutableStateOf(parentNodeId) }
    var activeCatalogNodeId by remember { mutableStateOf(catalogNodeId) }
    var searchDraft by remember { mutableStateOf(searchText.orEmpty()) }
    var activeSearchText by remember { mutableStateOf(searchText) }
    var nodes by remember { mutableStateOf<List<CatalogNodeSummary>>(emptyList()) }
    var detail by remember { mutableStateOf<CatalogNodeDetailPayload?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(catalogFeatureBridge, activeParentNodeId, activeCatalogNodeId, activeSearchText) {
        if (catalogFeatureBridge == null) {
            errorText = "Catalog bridge is not configured."
            return@LaunchedEffect
        }

        isLoading = true
        try {
            detail = activeCatalogNodeId?.let { catalogFeatureBridge.detail(it) }
            nodes = catalogFeatureBridge.list(
                CatalogListNodeQuery(
                    parentNodeId = activeCatalogNodeId ?: activeParentNodeId,
                    searchText = activeSearchText,
                    includeEmptyNodes = true,
                ),
            )
            errorText = null
        } catch (exception: Exception) {
            nodes = emptyList()
            detail = null
            errorText = exception.message ?: "Catalog could not be loaded."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Catalog", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
        Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchDraft,
                onValueChange = { searchDraft = it },
                label = { Text("Search catalog") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                activeCatalogNodeId = null
                activeParentNodeId = null
                activeSearchText = searchDraft.trim().takeIf { it.isNotEmpty() }
            }) {
                Text("Search")
            }
        }
        Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                activeCatalogNodeId = null
                activeParentNodeId = null
                activeSearchText = null
                searchDraft = ""
            }) { Text("Root") }
            if (activeCatalogNodeId != null || activeParentNodeId != null || activeSearchText != null) {
                TextButton(onClick = {
                    activeCatalogNodeId = null
                    activeParentNodeId = null
                    activeSearchText = null
                }) { Text("Back to catalog") }
            }
        }
        if (isLoading) {
            Text("Loading catalog…", modifier = Modifier.padding(horizontal = 16.dp))
        }
        val currentError = errorText
        if (currentError != null) {
            Text(currentError, modifier = Modifier.padding(horizontal = 16.dp))
        }
        detail?.let { payload ->
            Text(payload.node.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
            payload.description?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
            if (payload.breadcrumbLabels.isNotEmpty()) {
                Text(payload.breadcrumbLabels.joinToString(" / "), modifier = Modifier.padding(horizontal = 16.dp))
            }
            if (payload.featuredProductIds.isNotEmpty()) {
                Text("Featured products: ${payload.featuredProductIds.joinToString(", ")}", modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
        if (nodes.isEmpty() && detail == null && currentError == null && !isLoading) {
            Text("No catalog nodes are available.", modifier = Modifier.padding(horizontal = 16.dp))
        }
        nodes.forEach { node ->
            ListItem(
                headlineContent = { Text(node.title) },
                supportingContent = { Text(node.slug ?: node.nodeId) },
                trailingContent = { Text("${node.childCount} / ${node.productCount ?: 0}") },
                modifier = Modifier.clickable {
                    activeCatalogNodeId = node.nodeId
                    activeSearchText = null
                },
            )
        }
    }
}
