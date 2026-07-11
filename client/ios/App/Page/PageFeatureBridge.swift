public struct PageFeatureBridge: Sendable {
    private let gateway: PageGateway

    public init(gateway: PageGateway) { self.gateway = gateway }

    public func list() async throws -> [MobilePageSummary] { try await gateway.listPages() }

    public func view(slug: String) async throws -> MobilePagePayload { try await gateway.loadPage(slug: slug) }

    public func accept(slug: String, revisionNumber: Int, checksum: String) async throws -> MobilePageAcceptancePayload { try await gateway.acceptPage(slug: slug, revisionNumber: revisionNumber, checksum: checksum) }
}
