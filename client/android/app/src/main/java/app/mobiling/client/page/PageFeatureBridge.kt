package app.mobiling.client.page

import app.mobiling.client.contract.page.MobilePageAcceptancePayload
import app.mobiling.client.contract.page.MobilePagePayload
import app.mobiling.client.contract.page.MobilePageSummary
import app.mobiling.client.data.page.PageGateway

class PageFeatureBridge(private val pageGateway: PageGateway) {
    suspend fun list(): List<MobilePageSummary> = pageGateway.listPages()

    suspend fun view(slug: String): MobilePagePayload = pageGateway.loadPage(slug)

    suspend fun accept(slug: String, revisionNumber: Int, checksum: String): MobilePageAcceptancePayload =
        pageGateway.acceptPage(slug, revisionNumber, checksum)
}
