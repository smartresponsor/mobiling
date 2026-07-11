public protocol PageGateway: Sendable {
    func listPages() async throws -> [MobilePageSummary]
    func loadPage(slug: String) async throws -> MobilePagePayload
    func acceptPage(slug: String, revisionNumber: Int, checksum: String) async throws -> MobilePageAcceptancePayload
}
