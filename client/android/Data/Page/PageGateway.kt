package app.mobiling.client.data.page

import app.mobiling.client.contract.page.MobilePageAcceptancePayload
import app.mobiling.client.contract.page.MobilePagePayload
import app.mobiling.client.contract.page.MobilePageSummary

interface PageGateway {
    suspend fun listPages(): List<MobilePageSummary>

    suspend fun loadPage(slug: String): MobilePagePayload

    suspend fun acceptPage(slug: String, revisionNumber: Int, checksum: String): MobilePageAcceptancePayload
}
