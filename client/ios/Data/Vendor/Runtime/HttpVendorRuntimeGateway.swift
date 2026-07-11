import Foundation

public struct HttpVendorRuntimeGateway: VendorRuntimeGateway {
    private let baseUrl: String
    private let session: URLSession

    public init(baseUrl: String, session: URLSession = .shared) {
        self.baseUrl = baseUrl
        self.session = session
    }

    public func loadVendorRuntime(vendorId: String) async throws -> MobileVendorRuntimePayload {
        guard let encodedVendorId = vendorId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
              let url = URL(string: normalizedBaseUrl() + "/vendor/runtime/" + encodedVendorId)
        else { throw HttpVendorRuntimeGatewayError.invalidUrl }

        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else { throw HttpVendorRuntimeGatewayError.invalidResponse }
        guard (200..<300).contains(httpResponse.statusCode) else { throw HttpVendorRuntimeGatewayError.requestFailed("Mobile vendor runtime request failed.") }

        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw HttpVendorRuntimeGatewayError.invalidPayload }

        return MobileVendorRuntimePayload(
            vendorId: string(object["vendorId"]) ?? vendorId,
            financeStatus: string(object["financeStatus"]),
            operationalStatus: string(object["operationalStatus"]),
            integrationStatus: string(object["integrationStatus"]),
            alertCount: max(0, int(object["alertCount"]) ?? 0),
            readyForOperations: boolean(object["readyForOperations"])
        )
    }

    private func string(_ value: Any?) -> String? {
        if let value = value as? String { let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines); return trimmed.isEmpty ? nil : trimmed }
        if let value = value as? NSNumber { return value.stringValue }
        return nil
    }

    private func int(_ value: Any?) -> Int? {
        if let value = value as? Int { return value }
        if let value = value as? NSNumber { return value.intValue }
        if let value = value as? String { return Int(value.trimmingCharacters(in: .whitespacesAndNewlines)) }
        return nil
    }

    private func boolean(_ value: Any?) -> Bool {
        if let value = value as? Bool { return value }
        if let value = value as? NSNumber { return value.boolValue }
        return false
    }

    private func normalizedBaseUrl() -> String { String(baseUrl.drop(while: { $0 == " " }).reversed().drop(while: { $0 == "/" }).reversed()) }
}

public enum HttpVendorRuntimeGatewayError: Error { case invalidUrl; case invalidResponse; case invalidPayload; case requestFailed(String) }
