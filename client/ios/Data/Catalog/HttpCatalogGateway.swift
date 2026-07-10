import Foundation

// Marketing America Corp. Oleksandr Tishchenko
public struct HttpCatalogGateway: CatalogBrowseGateway, CatalogNodeDetailGateway {
    private let baseUrl: String

    public init(baseUrl: String) {
        self.baseUrl = baseUrl
    }

    public func listNodes(query: ListCatalogNodesQuery) async throws -> [CatalogNodeSummary] {
        let path = query.searchText == nil ? "/catalog" : "/catalog/search"
        let object = try await requestObject(path: path + queryString(query))
        let nodes = object["nodes"] as? [[String: Any]] ?? []

        return nodes.map(node(from:))
    }

    public func loadNodeDetail(nodeId: String) async throws -> CatalogNodeDetailPayload {
        let object = try await requestObject(path: "/catalog/node/\(encode(nodeId))")
        let node = (object["node"] as? [String: Any]).map(node(from:)) ?? CatalogNodeSummary(
            nodeId: nodeId,
            parentNodeId: nil,
            title: "Catalog node",
            slug: nil,
            childCount: 0,
            productCount: 0
        )

        return CatalogNodeDetailPayload(
            node: node,
            description: string(object["description"]),
            breadcrumbLabels: stringArray(object["breadcrumbLabels"]),
            featuredProductIds: stringArray(object["featuredProductIds"])
        )
    }

    private func requestObject(path: String) async throws -> [String: Any] {
        guard let url = URL(string: baseUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + path) else {
            throw HttpCatalogGatewayError.invalidUrl
        }

        var request = URLRequest(url: url)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        let (data, response) = try await URLSession.shared.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw HttpCatalogGatewayError.invalidResponse
        }

        guard (200..<300).contains(httpResponse.statusCode) else {
            throw HttpCatalogGatewayError.requestFailed("Mobile catalog request failed.")
        }

        guard data.isEmpty == false else {
            return [:]
        }

        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw HttpCatalogGatewayError.invalidPayload
        }

        return object
    }

    private func queryString(_ query: ListCatalogNodesQuery) -> String {
        var items: [URLQueryItem] = []
        if let parentNodeId = query.parentNodeId, parentNodeId.isEmpty == false {
            items.append(URLQueryItem(name: "parentNodeId", value: parentNodeId))
        }
        if let searchText = query.searchText, searchText.isEmpty == false {
            items.append(URLQueryItem(name: "q", value: searchText))
        }
        if query.includeEmptyNodes {
            items.append(URLQueryItem(name: "includeEmptyNodes", value: "true"))
        }

        var components = URLComponents()
        components.queryItems = items

        return components.percentEncodedQuery.map { "?\($0)" } ?? ""
    }

    private func node(from object: [String: Any]) -> CatalogNodeSummary {
        CatalogNodeSummary(
            nodeId: string(object["nodeId"] ?? object["catalogNodeId"] ?? object["categoryId"] ?? object["id"]) ?? "catalog-node-unavailable",
            parentNodeId: string(object["parentNodeId"] ?? object["parentId"]),
            title: string(object["title"] ?? object["name"] ?? object["label"]) ?? "Untitled catalog node",
            slug: string(object["slug"]),
            childCount: integer(object["childCount"] ?? object["childrenCount"]),
            productCount: object.keys.contains("productCount") ? integer(object["productCount"]) : nil
        )
    }

    private func string(_ value: Any?) -> String? {
        if let value = value as? String {
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)

            return trimmed.isEmpty || trimmed == "null" ? nil : trimmed
        }

        if let value = value as? NSNumber {
            return value.stringValue
        }

        return nil
    }

    private func stringArray(_ value: Any?) -> [String] {
        (value as? [Any] ?? []).compactMap(string)
    }

    private func integer(_ value: Any?) -> Int {
        if let value = value as? Int { return value }
        if let value = value as? NSNumber { return value.intValue }
        if let value = value as? String { return Int(value) ?? 0 }

        return 0
    }

    private func encode(_ value: String) -> String {
        value.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? value
    }
}

public enum HttpCatalogGatewayError: Error {
    case invalidUrl
    case invalidResponse
    case invalidPayload
    case requestFailed(String)
}
