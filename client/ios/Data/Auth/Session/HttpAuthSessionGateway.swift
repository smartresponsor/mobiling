import Foundation

public struct HttpAuthSessionGateway: AuthRecoverySessionGateway {
    private let baseUrl: String
    private let session: URLSession
    private let tokenStore: AccessTokenStore

    public init(baseUrl: String, session: URLSession = .shared, tokenStore: AccessTokenStore) {
        self.baseUrl = baseUrl
        self.session = session
        self.tokenStore = tokenStore
    }

    public func startAuth(request: StartAuthRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/signin",
            body: [
                "email": request.login,
                "password": request.password,
            ]
        )
    }

    public func registerAuth(request: RegisterAuthRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/register",
            body: [
                "displayName": request.displayName,
                "email": request.email,
                "password": request.password,
            ]
        )
    }

    public func restoreAuth() async throws -> AuthSessionPayload {
        let stored = tokenStore.read()
        if let pending = pendingPayload(stored) {
            return pending
        }

        if shouldRefresh(stored), let refreshToken = stored.refreshToken, !refreshToken.isEmpty {
            _ = try await sendSessionRequest(
                method: "POST",
                path: "/access/refresh",
                body: ["refreshToken": refreshToken],
                allowRefresh: false
            )
        }

        return try await sendSessionRequest(method: "GET", path: "/access/session", body: nil)
    }

    public func logoutAuth() async throws {
        defer { tokenStore.clear() }
        _ = try await sendSessionRequest(method: "POST", path: "/access/logout", body: nil)
    }

    public func resendVerification() async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/verification/resend",
            body: ["pendingToken": try requiredPendingToken()]
        )
    }

    public func confirmVerification(request: ConfirmVerificationRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/verification/confirm",
            body: ["code": request.code, "pendingToken": try requiredPendingToken()]
        )
    }

    public func challengeSecondFactor() async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/second-factor/challenge",
            body: ["pendingToken": try requiredPendingToken()]
        )
    }

    public func verifySecondFactor(request: VerifySecondFactorRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/second-factor/verify",
            body: ["code": request.code, "pendingToken": try requiredPendingToken()]
        )
    }

    public func requestPasskeyRegistrationOptions() async throws -> Data {
        try await sendRawRequest(path: "/access/passkeys/registration/options", body: nil)
    }

    public func completePasskeyRegistration(name: String, credentialJSON: Data) async throws {
        let credential = try JSONSerialization.jsonObject(with: credentialJSON)
        _ = try await sendRawRequest(
            path: "/access/passkeys/registration/complete",
            body: ["name": name, "credential": credential]
        )
    }

    public func requestPasskeyAuthenticationOptions() async throws -> Data {
        try await sendRawRequest(path: "/access/passkeys/authentication/options", body: nil)
    }

    public func completePasskeyAuthentication(credentialJSON: Data) async throws -> AuthSessionPayload {
        let credential = try JSONSerialization.jsonObject(with: credentialJSON)
        return try await sendSessionRequest(
            method: "POST",
            path: "/access/passkeys/authentication/complete",
            body: ["credential": credential]
        )
    }

    public func requestRecovery(request: RequestRecoveryRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/recovery/request",
            body: ["email": request.email]
        )
    }

    public func resetRecovery(request: ResetRecoveryRequest) async throws -> AuthSessionPayload {
        try await sendSessionRequest(
            method: "POST",
            path: "/access/recovery/reset",
            body: [
                "email": request.email,
                "code": request.code,
                "password": request.password,
            ]
        )
    }

    private func sendRawRequest(path: String, body: [String: Any]?) async throws -> Data {
        guard let url = URL(string: normalizedBaseUrl() + path) else {
            throw HttpAuthSessionGatewayError.invalidUrl
        }

        let stored = tokenStore.read()
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue("iOS", forHTTPHeaderField: "X-Device-Name")
        if let accessToken = stored.accessToken, !accessToken.isEmpty {
            request.setValue("Bearer \(accessToken)", forHTTPHeaderField: "Authorization")
        }
        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        } else {
            request.httpBody = Data()
        }

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw HttpAuthSessionGatewayError.invalidResponse
        }
        guard (200..<300).contains(httpResponse.statusCode) else {
            throw HttpAuthSessionGatewayError.requestFailed(errorMessage(data: data, statusCode: httpResponse.statusCode))
        }

        return data
    }

    private func sendSessionRequest(
        method: String,
        path: String,
        body: [String: Any]?,
        allowRefresh: Bool = true
    ) async throws -> AuthSessionPayload {
        guard let url = URL(string: normalizedBaseUrl() + path) else {
            throw HttpAuthSessionGatewayError.invalidUrl
        }

        let stored = tokenStore.read()
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue("iOS", forHTTPHeaderField: "X-Device-Name")
        if let accessToken = stored.accessToken, !accessToken.isEmpty {
            request.setValue("Bearer \(accessToken)", forHTTPHeaderField: "Authorization")
        }

        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        } else if method == "POST" {
            request.httpBody = Data()
        }

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw HttpAuthSessionGatewayError.invalidResponse
        }

        if httpResponse.statusCode == 401, allowRefresh, path != "/access/refresh",
           let refreshToken = stored.refreshToken, !refreshToken.isEmpty {
            _ = try await sendSessionRequest(
                method: "POST",
                path: "/access/refresh",
                body: ["refreshToken": refreshToken],
                allowRefresh: false
            )
            return try await sendSessionRequest(method: method, path: path, body: body, allowRefresh: false)
        }

        guard (200..<300).contains(httpResponse.statusCode) else {
            if httpResponse.statusCode == 401 { tokenStore.clear() }
            throw HttpAuthSessionGatewayError.requestFailed(errorMessage(data: data, statusCode: httpResponse.statusCode))
        }

        let payload = try payload(from: data)
        persist(payload)
        return payload
    }

    private func payload(from data: Data) throws -> AuthSessionPayload {
        if data.isEmpty {
            return AuthSessionPayload(
                status: "unauthenticated",
                sessionId: nil,
                vendorId: nil,
                accessToken: nil,
                refreshToken: nil,
                expiresAt: nil,
                pendingToken: nil,
                authenticated: false,
                requiresVerification: false,
                requiresSecondFactor: false
            )
        }

        let decoded = try JSONSerialization.jsonObject(with: data)
        guard let object = decoded as? [String: Any] else {
            throw HttpAuthSessionGatewayError.invalidPayload
        }

        let identity = object["identity"] as? [String: Any]
        let authenticated = identity != nil
        let vendorId = (identity?["vendorId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)

        return AuthSessionPayload(
            status: object["status"] as? String ?? (authenticated ? "authenticated" : "unauthenticated"),
            sessionId: nil,
            vendorId: vendorId?.isEmpty == false ? vendorId : nil,
            accessToken: nonEmptyString(object["accessToken"]),
            refreshToken: nonEmptyString(object["refreshToken"]),
            expiresAt: nonEmptyString(object["expiresAt"]),
            pendingToken: nonEmptyString(object["pendingToken"]),
            authenticated: authenticated,
            requiresVerification: object["requiresVerification"] as? Bool ?? false,
            requiresSecondFactor: object["requiresSecondFactor"] as? Bool ?? false
        )
    }

    private func persist(_ payload: AuthSessionPayload) {
        let previous = tokenStore.read()
        tokenStore.write(
            AccessStoredTokenState(
                status: payload.status,
                accessToken: payload.accessToken ?? previous.accessToken,
                refreshToken: payload.refreshToken ?? previous.refreshToken,
                expiresAt: payload.expiresAt ?? previous.expiresAt,
                pendingToken: payload.pendingToken
            )
        )
    }

    private func pendingPayload(_ stored: AccessStoredTokenState) -> AuthSessionPayload? {
        guard let pendingToken = stored.pendingToken, !pendingToken.isEmpty,
              let status = stored.status,
              status == "verification_pending" || status == "second_factor_pending",
              let expiresAt = stored.expiresAt,
              let expiry = ISO8601DateFormatter().date(from: expiresAt),
              expiry > Date()
        else {
            return nil
        }

        return AuthSessionPayload(
            status: status,
            sessionId: nil,
            vendorId: nil,
            accessToken: nil,
            refreshToken: stored.refreshToken,
            expiresAt: stored.expiresAt,
            pendingToken: pendingToken,
            authenticated: false,
            requiresVerification: status == "verification_pending",
            requiresSecondFactor: status == "second_factor_pending"
        )
    }

    private func shouldRefresh(_ stored: AccessStoredTokenState) -> Bool {
        guard let refreshToken = stored.refreshToken, !refreshToken.isEmpty else { return false }
        guard let expiresAt = stored.expiresAt else { return stored.accessToken?.isEmpty != false }
        let formatter = ISO8601DateFormatter()
        guard let expiry = formatter.date(from: expiresAt) else { return true }
        return expiry <= Date().addingTimeInterval(60)
    }

    private func requiredPendingToken() throws -> String {
        guard let pendingToken = tokenStore.read().pendingToken, !pendingToken.isEmpty else {
            throw HttpAuthSessionGatewayError.pendingTokenUnavailable
        }

        return pendingToken
    }

    private func nonEmptyString(_ value: Any?) -> String? {
        guard let value = value as? String else { return nil }
        let normalized = value.trimmingCharacters(in: .whitespacesAndNewlines)
        return normalized.isEmpty ? nil : normalized
    }

    private func errorMessage(data: Data, statusCode: Int) -> String {
        guard !data.isEmpty,
              let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        else {
            return "Mobile access request failed with HTTP \(statusCode)."
        }

        let code = object["code"] as? String ?? "mobile_access_error"
        let message = object["message"] as? String ?? "Mobile access request failed."

        return "\(code): \(message)"
    }

    private func normalizedBaseUrl() -> String {
        String(baseUrl.drop(while: { $0 == " " }).reversed().drop(while: { $0 == "/" }).reversed())
    }
}

public enum HttpAuthSessionGatewayError: Error {
    case invalidUrl
    case invalidResponse
    case invalidPayload
    case pendingTokenUnavailable
    case requestFailed(String)
}
