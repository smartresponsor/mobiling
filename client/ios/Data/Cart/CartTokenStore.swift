import Foundation

public protocol CartTokenStore: Sendable {
    func read() async -> String?
    func write(_ token: String) async
    func clear() async
}

public actor UserDefaultsCartTokenStore: CartTokenStore {
    private let defaults: UserDefaults
    private let key: String

    public init(defaults: UserDefaults = .standard, key: String = "cart.token") {
        self.defaults = defaults
        self.key = key
    }

    public func read() async -> String? {
        defaults.string(forKey: key)?.trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
    }

    public func write(_ token: String) async {
        let normalized = token.trimmingCharacters(in: .whitespacesAndNewlines)
        normalized.isEmpty ? defaults.removeObject(forKey: key) : defaults.set(normalized, forKey: key)
    }

    public func clear() async {
        defaults.removeObject(forKey: key)
    }
}
