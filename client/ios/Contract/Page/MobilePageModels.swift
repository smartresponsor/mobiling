import Foundation

public struct MobilePageSummary: Sendable, Equatable, Identifiable {
    public var id: String { slug }
    public let code: String
    public let slug: String
    public let title: String
    public let kind: String?
    public let status: String?
    public let updatedAt: String?
}

public struct MobilePagePayload: Sendable, Equatable {
    public let code: String; public let slug: String; public let title: String
    public let kind: String?; public let status: String?; public let revisionNumber: Int?
    public let bodyHtml: String?; public let bodyText: String; public let checksum: String?
    public let publishedAt: String?; public let updatedAt: String?
    public let acceptanceRequired: Bool; public let accepted: Bool
}

public struct MobilePageAcceptancePayload: Sendable, Equatable {
    public let status: String
    public let slug: String
    public let accepted: Bool
    public let acceptedAt: String?
}

