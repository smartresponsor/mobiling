import Foundation

public actor HttpCartGateway: CartReader, CartWriter, CartCheckoutGateway {
    private let baseUrl: String
    private let tokenStore: any CartTokenStore
    private var cartToken: String?

    public init(baseUrl: String, tokenStore: any CartTokenStore = UserDefaultsCartTokenStore()) {
        self.baseUrl = baseUrl
        self.tokenStore = tokenStore
    }

    public func currentCart() async throws -> CartPayload {
        let object = try await request(method: "GET", path: "/cart/current")
        return await cart(from: object)
    }

    public func addItem(_ request: CartAddItemRequest) async throws -> CartPayload {
        let object = try await self.request(
            method: "POST",
            path: "/cart/item",
            body: ["offerReference": request.offerReference, "quantity": request.quantity]
        )
        return await cart(from: object)
    }

    public func updateItemQuantity(_ request: CartUpdateItemQuantityRequest) async throws -> CartPayload {
        let object = try await self.request(
            method: "POST",
            path: "/cart/item/quantity/\(encode(request.itemId))",
            body: ["quantity": request.quantity]
        )
        return await cart(from: object)
    }

    public func omitItem(itemId: String) async throws -> CartPayload {
        let object = try await request(
            method: "POST",
            path: "/cart/item/omit/\(encode(itemId))"
        )
        return await cart(from: object)
    }

    public func prepareCheckoutHandoff() async throws -> CartCheckoutHandoffPayload {
        let object = try await request(method: "POST", path: "/cart/checkout-handoff")
        let payload = CartCheckoutHandoffPayload(
            cartId: string(object["cartId"]),
            cartToken: string(object["cartToken"]) ?? "",
            handoffId: string(object["handoffId"]) ?? "",
            checkoutUrl: string(object["checkoutUrl"]),
            status: string(object["status"]) ?? "prepared",
            expiresAt: string(object["expiresAt"])
        )
        cartToken = payload.cartToken.isEmpty ? cartToken : payload.cartToken
        if let cartToken { await tokenStore.write(cartToken) }

        return payload
    }

    private func request(method: String, path: String, body: [String: Any]? = nil) async throws -> [String: Any] {
        if cartToken == nil {
            cartToken = await tokenStore.read()
        }

        guard let url = URL(string: baseUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + path) else {
            throw HttpCartGatewayError.invalidUrl
        }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let cartToken, cartToken.isEmpty == false {
            request.setValue(cartToken, forHTTPHeaderField: "X-Cart-Token")
        }
        if let body {
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw HttpCartGatewayError.invalidResponse
        }

        guard (200..<300).contains(httpResponse.statusCode) else {
            let errorPayload = parseErrorPayload(from: data)
            throw HttpCartGatewayError.requestFailed(
                code: errorPayload.code,
                status: httpResponse.statusCode,
                message: errorPayload.message,
                fieldErrors: errorPayload.fieldErrors
            )
        }

        guard data.isEmpty == false else { return [:] }
        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw HttpCartGatewayError.invalidPayload
        }

        return object
    }

    private func cart(from object: [String: Any]) async -> CartPayload {
        let items = (object["items"] as? [[String: Any]] ?? []).map { item in
            CartItemPayload(
                itemId: string(item["itemId"]) ?? "",
                offerReference: string(item["offerReference"]) ?? "",
                title: string(item["title"]) ?? "Cart item",
                unitPriceMinor: int64(item["unitPriceMinor"]),
                currencyCode: string(item["currencyCode"]) ?? "USD",
                quantity: max(1, integer(item["quantity"])),
                lineTotalMinor: int64(item["lineTotalMinor"])
            )
        }

        let payload = CartPayload(
            cartId: string(object["cartId"]),
            cartToken: string(object["cartToken"]) ?? "",
            ownerReference: string(object["ownerReference"]),
            status: string(object["status"]) ?? "active",
            currencyCode: string(object["currencyCode"]) ?? "USD",
            itemCount: integer(object["itemCount"]),
            subtotalMinor: int64(object["subtotalMinor"]),
            totalMinor: int64(object["totalMinor"]),
            items: items,
            expiresAt: string(object["expiresAt"]),
            updatedAt: string(object["updatedAt"])
        )
        cartToken = payload.cartToken.isEmpty ? cartToken : payload.cartToken
        if let cartToken { await tokenStore.write(cartToken) }

        return payload
    }

    private func parseErrorPayload(from data: Data) -> (code: String, message: String, fieldErrors: [String: [String]]) {
        guard let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return ("carting_api_error", "Carting API returned an unexpected response.", [:])
        }

        let fieldErrors = (object["fieldErrors"] as? [String: [String]]) ?? [:]
        return (
            string(object["code"]) ?? "carting_api_error",
            string(object["message"]) ?? "Carting API returned an unexpected response.",
            fieldErrors
        )
    }

    private func string(_ value: Any?) -> String? {
        if let value = value as? String {
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
            return trimmed.isEmpty || trimmed == "null" ? nil : trimmed
        }
        if let value = value as? NSNumber { return value.stringValue }
        return nil
    }

    private func integer(_ value: Any?) -> Int {
        if let value = value as? NSNumber { return value.intValue }
        if let value = value as? String { return Int(value) ?? 0 }
        return 0
    }

    private func int64(_ value: Any?) -> Int64 {
        if let value = value as? NSNumber { return value.int64Value }
        if let value = value as? String { return Int64(value) ?? 0 }
        return 0
    }

    private func encode(_ value: String) -> String {
        value.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? value
    }
}

public enum HttpCartGatewayError: LocalizedError {
    case invalidUrl
    case invalidResponse
    case invalidPayload
    case requestFailed(code: String, status: Int, message: String, fieldErrors: [String: [String]])

    public var code: String {
        if case .requestFailed(let code, _, _, _) = self { return code }
        return "carting_client_error"
    }

    public var status: Int? {
        if case .requestFailed(_, let status, _, _) = self { return status }
        return nil
    }

    public var fieldErrors: [String: [String]] {
        if case .requestFailed(_, _, _, let fieldErrors) = self { return fieldErrors }
        return [:]
    }

    public var isConflict: Bool { status == 409 }
    public var isUnavailable: Bool { status == 503 }

    public var errorDescription: String? {
        switch self {
        case .invalidUrl: return "Cart URL is invalid."
        case .invalidResponse: return "Cart response is invalid."
        case .invalidPayload: return "Cart payload is invalid."
        case .requestFailed(let code, _, let message, _): return "\(code): \(message)"
        }
    }
}
