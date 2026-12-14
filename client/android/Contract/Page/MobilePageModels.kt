package app.mobiling.client.contract.page

/**
 * Marketing America Corp. Oleksandr Tishchenko
 */
data class MobilePageSummary(
    val code: String,
    val slug: String,
    val title: String,
    val kind: String?,
    val status: String?,
    val updatedAt: String?,
)

data class MobilePageAction(
    val key: String,
    val label: String,
    val enabled: Boolean,
    val route: String?,
    val action: String?,
)

data class MobilePagePayload(
    val code: String,
    val slug: String,
    val title: String,
    val kind: String?,
    val status: String?,
    val revisionNumber: Int?,
    val bodyHtml: String?,
    val bodyText: String,
    val checksum: String?,
    val publishedAt: String?,
    val updatedAt: String?,
    val acceptanceRequired: Boolean,
    val accepted: Boolean,
    val actions: List<MobilePageAction>,
)

data class MobilePageAcceptancePayload(
    val status: String,
    val slug: String,
    val accepted: Boolean,
    val acceptedAt: String?,
)
