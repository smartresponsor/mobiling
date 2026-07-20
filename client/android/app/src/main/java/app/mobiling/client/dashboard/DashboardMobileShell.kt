package app.mobiling.client.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mobiling.client.attachment.AttachmentFeatureBridge
import app.mobiling.client.attachment.AttachmentMobileScreen
import app.mobiling.client.cart.CartCheckoutResultScreen
import app.mobiling.client.cart.CartFeatureBridge
import app.mobiling.client.catalog.CatalogFeatureBridge
import app.mobiling.client.catalog.CatalogMobileScreen
import app.mobiling.client.cart.CartMobileScreen
import app.mobiling.client.contract.navigation.shell.NavigationMobileItemPayload
import app.mobiling.client.data.navigation.shell.NavigationShellGateway
import app.mobiling.client.data.vendor.payout.VendorPayoutGateway
import app.mobiling.client.data.vendor.profile.VendorProfileGateway
import app.mobiling.client.data.vendor.runtime.VendorRuntimeGateway
import app.mobiling.client.data.vendor.statement.VendorStatementGateway
import app.mobiling.client.data.vendor.summary.VendorSummaryGateway
import app.mobiling.client.data.vendor.transaction.VendorTransactionGateway
import app.mobiling.client.ui.navigation.shell.NavigationMobileShellScreenContract
import app.mobiling.client.navigation.MobileRouteResolver
import app.mobiling.client.page.PageFeatureBridge
import app.mobiling.client.page.PageMobileScreen
import app.mobiling.client.usecase.navigation.shell.NavigationLoadShellUseCase
import app.mobiling.client.vendor.VendorMobilePayoutScreen
import app.mobiling.client.vendor.VendorMobileProfileScreen
import app.mobiling.client.vendor.VendorMobileRuntimeScreen
import app.mobiling.client.vendor.VendorMobileStatementScreen
import app.mobiling.client.vendor.VendorMobileSummaryScreen
import app.mobiling.client.vendor.VendorMobileTransactionScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardMobileShell(
    navigationShellGateway: NavigationShellGateway?,
    cartFeatureBridge: CartFeatureBridge? = null,
    catalogFeatureBridge: CatalogFeatureBridge? = null,
    attachmentFeatureBridge: AttachmentFeatureBridge? = null,
    pageFeatureBridge: PageFeatureBridge? = null,
    vendorId: String? = null,
    vendorProfileGateway: VendorProfileGateway? = null,
    vendorRuntimeGateway: VendorRuntimeGateway? = null,
    vendorSummaryGateway: VendorSummaryGateway? = null,
    vendorStatementGateway: VendorStatementGateway? = null,
    vendorPayoutGateway: VendorPayoutGateway? = null,
    vendorTransactionGateway: VendorTransactionGateway? = null,
    onCreatePasskey: () -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedRoute by remember { mutableStateOf("dashboard") }
    var accountOpen by remember { mutableStateOf(false) }
    var shell by remember { mutableStateOf(fallbackShell()) }

    LaunchedEffect(navigationShellGateway) {
        if (navigationShellGateway != null) {
            shell = try {
                NavigationMobileShellScreenContract.from(NavigationLoadShellUseCase(navigationShellGateway).invoke())
            } catch (_: Exception) {
                fallbackShell()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SmartResponsor", fontWeight = FontWeight.SemiBold)
                        Text("Mobile dashboard")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { accountOpen = true },
                        modifier = Modifier.testTag("dashboard.account"),
                    ) {
                        Text("Account")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                shell.bottomPrimary.filter { it.visible }.forEach { item ->
                    NavigationBarItem(
                        selected = selectedRoute == item.route,
                        onClick = {
                            if (item.enabled && isHandledRoute(item.route)) {
                                selectedRoute = item.route ?: item.key
                            }
                        },
                        icon = { Text(iconLabel(item)) },
                        label = { Text(item.label) },
                        enabled = item.enabled,
                    )
                }
            }
        },
    ) { padding ->
        DashboardContent(
            selectedRoute = selectedRoute,
            shell = shell,
            cartFeatureBridge = cartFeatureBridge,
            catalogFeatureBridge = catalogFeatureBridge,
            attachmentFeatureBridge = attachmentFeatureBridge,
            pageFeatureBridge = pageFeatureBridge,
            vendorId = vendorId,
            vendorProfileGateway = vendorProfileGateway,
            vendorRuntimeGateway = vendorRuntimeGateway,
            vendorSummaryGateway = vendorSummaryGateway,
            vendorStatementGateway = vendorStatementGateway,
            vendorPayoutGateway = vendorPayoutGateway,
            vendorTransactionGateway = vendorTransactionGateway,
            onRouteSelected = { route -> if (isHandledRoute(route)) selectedRoute = route },
            padding = padding,
        )
    }

    if (accountOpen) {
        ModalBottomSheet(onDismissRequest = { accountOpen = false }) {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    accountOpen = false
                    onCreatePasskey()
                },
            ) {
                Text("Create passkey")
            }
            TextButton(
                modifier = Modifier.fillMaxWidth().testTag("dashboard.signout"),
                onClick = onSignOut,
            ) {
                Text("Sign Out")
            }
            ShellSection(
                title = "Account",
                items = shell.accountQuick,
                onItemClick = { item ->
                    when {
                        MobileRouteResolver.isSignOutAction(item.action, item.route) -> onSignOut()
                        item.enabled && isHandledRoute(item.route) -> selectedRoute = MobileRouteResolver.normalizeRoute(item.route)
                        else -> Unit
                    }
                    accountOpen = false
                },
            )
        }
    }
}

@Composable
private fun DashboardContent(
    selectedRoute: String,
    shell: NavigationMobileShellScreenContract,
    cartFeatureBridge: CartFeatureBridge?,
    catalogFeatureBridge: CatalogFeatureBridge?,
    attachmentFeatureBridge: AttachmentFeatureBridge?,
    pageFeatureBridge: PageFeatureBridge?,
    vendorId: String?,
    vendorProfileGateway: VendorProfileGateway?,
    vendorRuntimeGateway: VendorRuntimeGateway?,
    vendorSummaryGateway: VendorSummaryGateway?,
    vendorStatementGateway: VendorStatementGateway?,
    vendorPayoutGateway: VendorPayoutGateway?,
    vendorTransactionGateway: VendorTransactionGateway?,
    onRouteSelected: (String) -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = when (selectedRoute) {
                    "attachment" -> "Attachment"
                    "cart" -> "Cart"
                    "catalog" -> "Catalog"
                    "catalog/browse" -> "Catalog"
                    "catalog/search" -> "Catalog Search"
                    "page" -> "Pages"
                    "vendor" -> "Vendor"
                    "vendor/profile" -> "My Profile"
                    "vendor/summary" -> "Vendor Summary"
                    "vendor/runtime" -> "Runtime Dashboard"
                    "vendor/statement" -> "Vendor Statement"
                    "vendor/payout" -> "Vendor Payout"
                    "vendor/transaction" -> "Vendor Transaction"
                    "more" -> "More"
                    else -> "Dashboard"
                },
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("dashboard.title"),
            )
        }

        item {
            Text("Root shell is loaded from Navigating publication. Inactive modules stay visible as Coming soon.")
        }

        when (selectedRoute) {
            "attachment" -> item {
                AttachmentMobileScreen(vendorId = vendorId, attachmentFeatureBridge = attachmentFeatureBridge)
            }
            "cart", "cart/checkout" -> item {
                CartMobileScreen(
                    cartFeatureBridge = cartFeatureBridge,
                    onCheckoutPrepared = { handoffId -> onRouteSelected("cart/checkout/result/$handoffId") },
                )
            }
            "catalog" -> item {
                CatalogMobileScreen(catalogFeatureBridge = catalogFeatureBridge)
            }
            "catalog/browse" -> item {
                CatalogMobileScreen(catalogFeatureBridge = catalogFeatureBridge)
            }
            "catalog/search" -> item {
                CatalogMobileScreen(catalogFeatureBridge = catalogFeatureBridge, searchText = "")
            }
            "page" -> item {
                PageMobileScreen(pageFeatureBridge = pageFeatureBridge)
            }
            "vendor" -> item {
                ShellSection(title = "Vendor", items = shell.vendorContext, onItemClick = { item ->
                    item.route?.let(onRouteSelected)
                })
            }
            "vendor/profile" -> item {
                VendorMobileProfileScreen(vendorId = vendorId, vendorProfileGateway = vendorProfileGateway)
            }
            "vendor/summary" -> item {
                VendorMobileSummaryScreen(vendorId = vendorId, vendorSummaryGateway = vendorSummaryGateway)
            }
            "vendor/runtime" -> item {
                VendorMobileRuntimeScreen(vendorId = vendorId, vendorRuntimeGateway = vendorRuntimeGateway)
            }
            "vendor/statement" -> item {
                VendorMobileStatementScreen(vendorId = vendorId, vendorStatementGateway = vendorStatementGateway)
            }
            "vendor/payout" -> item {
                VendorMobilePayoutScreen(vendorId = vendorId, vendorPayoutGateway = vendorPayoutGateway)
            }
            "vendor/transaction" -> item {
                VendorMobileTransactionScreen(vendorId = vendorId, vendorTransactionGateway = vendorTransactionGateway)
            }
            "more" -> item {
                ShellSection(title = "More", items = shell.moreDrawer, onItemClick = { item ->
                    item.route?.let(onRouteSelected)
                })
            }
            else -> if (selectedRoute.startsWith("catalog/node/")) {
                item {
                    CatalogMobileScreen(
                        catalogFeatureBridge = catalogFeatureBridge,
                        catalogNodeId = selectedRoute.removePrefix("catalog/node/").takeIf { it.isNotBlank() },
                    )
                }
            } else if (selectedRoute.startsWith("cart/checkout/result/")) {
                item {
                    CartCheckoutResultScreen(
                        handoffId = selectedRoute.removePrefix("cart/checkout/result/"),
                        onReturnToCart = { onRouteSelected("cart") },
                    )
                }
            } else if (selectedRoute.startsWith("page/")) {
                item {
                    PageMobileScreen(
                        pageFeatureBridge = pageFeatureBridge,
                        slug = selectedRoute.removePrefix("page/").substringBefore("/revision/").takeIf { it.isNotBlank() },
                    )
                }
            } else item {
                ShellSection(title = "Primary", items = shell.bottomPrimary)
            }
        }
    }
}

@Composable
private fun ShellSection(
    title: String,
    items: List<NavigationMobileItemPayload>,
    onItemClick: (NavigationMobileItemPayload) -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
        items.filter { it.visible }.forEach { item ->
            ListItem(
                headlineContent = { Text(item.label) },
                supportingContent = { Text(item.badge ?: item.route ?: item.key) },
                leadingContent = { Text(iconLabel(item)) },
                trailingContent = {
                    if (!item.enabled) {
                        AssistChip(
                            onClick = {},
                            label = { Text(item.badge ?: "Coming soon") },
                        )
                    }
                },
                modifier = Modifier
                    .testTag("navigation.${item.key}")
                    .clickable(enabled = item.enabled) { onItemClick(item) },
            )
        }
    }
}

private fun iconLabel(item: NavigationMobileItemPayload): String =
    when (item.icon) {
        "cart" -> "🛒"
        "store" -> "🏬"
        "person" -> "👤"
        "attachment" -> "📎"
        "message" -> "💬"
        "catalog" -> "🛍"
        "page" -> "📄"
        "key" -> "🔑"
        "logout" -> "↩"
        "summary" -> "📊"
        "statement" -> "🧾"
        "payout" -> "💵"
        "receipt" -> "🧾"
        "menu" -> "☰"
        else -> "⌂"
    }

private fun fallbackShell(): NavigationMobileShellScreenContract = NavigationMobileShellScreenContract(
    bottomPrimary = listOf(
        item("dashboard", "Dashboard", "dashboard", true, "dashboard"),
        item("cart", "Cart", "cart", false, "cart"),
        item("vendor", "Vendor", "store", true, "vendor"),
        item("more", "More", "menu", true, "more"),
    ),
    accountQuick = listOf(
        item("vendor_profile", "My Profile", "person", true, "vendor/profile"),
        item("access_password", "Change Password", "key", false, "access/password"),
        item("access_verification", "Verification", "key", false, "access/verification"),
        item("vendor_attachment", "My Attachment", "attachment", true, "attachment"),
        item("access_sign_out", "Sign Out", "logout", true, "access/sign-out", action = "access.sign_out"),
    ),
    moreDrawer = listOf(
        item("dashboard", "Dashboard", "dashboard", true, "dashboard"),
        item("cart", "Cart", "cart", false, "cart"),
        item("vendor", "Vendor", "store", true, "vendor"),
        item("catalog", "Catalog", "catalog", false, "catalog"),
        item("page", "Pages", "page", true, "page"),
        item("message", "Message", "message", false, "message"),
        item("attachment", "Attachment", "attachment", true, "attachment"),
    ),
    vendorContext = listOf(
        item("vendor_overview", "My Vendor", "store", true, "vendor"),
        item("vendor_profile", "My Profile", "person", true, "vendor/profile"),
        item("vendor_summary", "Summary", "summary", true, "vendor/summary"),
        item("vendor_runtime", "Runtime", "summary", true, "vendor/runtime"),
        item("vendor_statement", "Statement", "statement", true, "vendor/statement"),
        item("vendor_payout", "Payout", "payout", true, "vendor/payout"),
        item("vendor_transaction", "Transaction", "receipt", true, "vendor/transaction"),
        item("vendor_attachment", "My Attachment", "attachment", true, "attachment"),
    ),
)

private fun item(
    key: String,
    label: String,
    icon: String,
    enabled: Boolean,
    route: String,
    action: String? = null,
): NavigationMobileItemPayload = NavigationMobileItemPayload(
    key = key,
    label = label,
    icon = icon,
    badge = if (enabled) null else "Coming soon",
    enabled = enabled,
    visible = true,
    status = if (enabled) "active" else "coming_soon",
    disabledReason = if (enabled) null else "component_disabled",
    requiredComponent = null,
    location = "mobile",
    group = "fallback",
    groupLabel = "Fallback",
    action = action,
    route = route,
)

private fun isHandledRoute(route: String?): Boolean = MobileRouteResolver.isCurrentlyRenderable(route)



