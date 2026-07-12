public struct AuthSessionPayload {
    public let status: String
    public let sessionId: String?
    public let vendorId: String?
    public let accessToken: String?
    public let refreshToken: String?
    public let expiresAt: String?
    public let pendingToken: String?
    public let authenticated: Bool
    public let requiresVerification: Bool
    public let requiresSecondFactor: Bool

    public init(status: String, sessionId: String?, vendorId: String?, accessToken: String?, refreshToken: String?, expiresAt: String?, pendingToken: String?, authenticated: Bool, requiresVerification: Bool, requiresSecondFactor: Bool) {
        self.status = status
        self.sessionId = sessionId
        self.vendorId = vendorId
        self.accessToken = accessToken
        self.refreshToken = refreshToken
        self.expiresAt = expiresAt
        self.pendingToken = pendingToken
        self.authenticated = authenticated
        self.requiresVerification = requiresVerification
        self.requiresSecondFactor = requiresSecondFactor
    }
}
