import Foundation
import Security

public struct AccessStoredTokenState {
    public let status: String?
    public let accessToken: String?
    public let refreshToken: String?
    public let expiresAt: String?
    public let pendingToken: String?
}

public protocol AccessTokenStore: Sendable {
    func read() -> AccessStoredTokenState
    func write(_ state: AccessStoredTokenState)
    func clear()
}

public final class KeychainAccessTokenStore: AccessTokenStore, @unchecked Sendable {
    private let service: String

    public init(service: String = "app.mobiling.client.access.tokens") {
        self.service = service
    }

    public func read() -> AccessStoredTokenState {
        AccessStoredTokenState(
            status: value(for: "status"),
            accessToken: value(for: "access"),
            refreshToken: value(for: "refresh"),
            expiresAt: value(for: "expires"),
            pendingToken: value(for: "pending")
        )
    }

    public func write(_ state: AccessStoredTokenState) {
        set(state.status, for: "status")
        set(state.accessToken, for: "access")
        set(state.refreshToken, for: "refresh")
        set(state.expiresAt, for: "expires")
        set(state.pendingToken, for: "pending")
    }

    public func clear() {
        for account in ["status", "access", "refresh", "expires", "pending"] {
            SecItemDelete(query(account) as CFDictionary)
        }
    }

    private func value(for account: String) -> String? {
        var query = query(account)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne

        var result: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data
        else {
            return nil
        }

        return String(data: data, encoding: .utf8)
    }

    private func set(_ value: String?, for account: String) {
        SecItemDelete(query(account) as CFDictionary)
        guard let value, !value.isEmpty, let data = value.data(using: .utf8) else {
            return
        }

        var item = query(account)
        item[kSecValueData as String] = data
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(item as CFDictionary, nil)
    }

    private func query(_ account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }
}
