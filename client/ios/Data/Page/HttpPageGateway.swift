import Foundation

public struct HttpPageGateway: PageGateway {
    private let baseUrl: String

    public init(baseUrl: String) { self.baseUrl = baseUrl }

    public func listPages() async throws -> [MobilePageSummary] {
        let object = try await requestObject(path: "/page")
        return (object["pages"] as? [[String: Any]] ?? []).map(summary)
    }

    public func loadPage(slug: String) async throws -> MobilePagePayload {
        let object = try await requestObject(path: "/page/\(encode(slug))")
        return MobilePagePayload(code: string(object["code"]) ?? slug, slug: string(object["slug"]) ?? slug, title: string(object["title"]) ?? "Untitled page", kind: string(object["kind"]), status: string(object["status"]), revisionNumber: integer(object["revisionNumber"]), bodyHtml: string(object["bodyHtml"]), bodyText: string(object["bodyText"]) ?? "", checksum: string(object["checksum"]), publishedAt: string(object["publishedAt"]), updatedAt: string(object["updatedAt"]), acceptanceRequired: boolean(object["acceptanceRequired"]), accepted: boolean(object["accepted"]))
    }

    public func acceptPage(slug: String, revisionNumber: Int, checksum: String) async throws -> MobilePageAcceptancePayload {
        let object = try await requestObject(path: "/page/\(encode(slug))/accept", method: "POST", body: ["revisionNumber": revisionNumber, "checksum": checksum])
        return MobilePageAcceptancePayload(status: string(object["status"]) ?? "accepted", slug: string(object["slug"]) ?? slug, accepted: boolean(object["accepted"], fallback: true), acceptedAt: string(object["acceptedAt"]))
    }

    private func requestObject(path: String, method: String = "GET", body: [String: Any]? = nil) async throws -> [String: Any] {
        guard let url = URL(string: baseUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + path) else { throw HttpPageGatewayError.invalidUrl }
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let body {
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        let (data, response) = try await URLSession.shared.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else { throw HttpPageGatewayError.invalidResponse }
        guard (200..<300).contains(httpResponse.statusCode) else { throw HttpPageGatewayError.requestFailed }
        guard data.isEmpty == false else { return [:] }
        return try JSONSerialization.jsonObject(with: data) as? [String: Any] ?? [:]
    }

    private func summary(_ object: [String: Any]) -> MobilePageSummary { MobilePageSummary(code: string(object["code"]) ?? "page-unavailable", slug: string(object["slug"]) ?? "unavailable", title: string(object["title"]) ?? "Untitled page", kind: string(object["kind"]), status: string(object["status"]), updatedAt: string(object["updatedAt"])) }
    private func string(_ value: Any?) -> String? { (value as? String).flatMap { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : $0 } }
    private func integer(_ value: Any?) -> Int? { if let value = value as? Int { return value }; if let value = value as? NSNumber { return value.intValue }; if let value = value as? String { return Int(value) }; return nil }
    private func boolean(_ value: Any?, fallback: Bool = false) -> Bool { if let value = value as? Bool { return value }; if let value = value as? NSNumber { return value.boolValue }; return fallback }
    private func encode(_ value: String) -> String { value.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? value }
}

public enum HttpPageGatewayError: Error { case invalidUrl; case invalidResponse; case requestFailed }
