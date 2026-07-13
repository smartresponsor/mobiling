import AuthenticationServices
import Foundation
import UIKit

public protocol AccessPasskeyCoordinator: Sendable {
    func signIn() async throws -> AuthSessionPayload
    func register(name: String) async throws
}

@MainActor
public final class ApplePasskeyCoordinator: NSObject, AccessPasskeyCoordinator, @unchecked Sendable {
    private let gateway: AuthSessionGateway
    private var continuation: CheckedContinuation<ASAuthorization, Error>?

    public init(gateway: AuthSessionGateway) {
        self.gateway = gateway
    }

    public func signIn() async throws -> AuthSessionPayload {
        let options = try object(from: try await gateway.requestPasskeyAuthenticationOptions())
        let rp = try string(options["rpId"] ?? (options["rp"] as? [String: Any])?["id"])
        let challenge = try decode(try string(options["challenge"]))
        let provider = ASAuthorizationPlatformPublicKeyCredentialProvider(relyingPartyIdentifier: rp)
        let authorization = try await authorize(provider.createCredentialAssertionRequest(challenge: challenge))
        guard let assertion = authorization.credential as? ASAuthorizationPlatformPublicKeyCredentialAssertion else {
            throw ApplePasskeyError.unexpectedCredential
        }
        let credential = try JSONSerialization.data(withJSONObject: [
            "id": encode(assertion.credentialID),
            "rawId": encode(assertion.credentialID),
            "type": "public-key",
            "response": [
                "clientDataJSON": encode(assertion.rawClientDataJSON),
                "authenticatorData": encode(assertion.rawAuthenticatorData),
                "signature": encode(assertion.signature),
                "userHandle": encode(assertion.userID),
            ],
        ])
        return try await gateway.completePasskeyAuthentication(credentialJSON: credential)
    }

    public func register(name: String) async throws {
        let options = try object(from: try await gateway.requestPasskeyRegistrationOptions())
        guard let rp = options["rp"] as? [String: Any], let user = options["user"] as? [String: Any] else {
            throw ApplePasskeyError.invalidOptions
        }
        let provider = ASAuthorizationPlatformPublicKeyCredentialProvider(
            relyingPartyIdentifier: try string(rp["id"])
        )
        let request = provider.createCredentialRegistrationRequest(
            challenge: try decode(try string(options["challenge"])),
            name: try string(user["name"]),
            userID: try decode(try string(user["id"]))
        )
        let authorization = try await authorize(request)
        guard let registration = authorization.credential as? ASAuthorizationPlatformPublicKeyCredentialRegistration else {
            throw ApplePasskeyError.unexpectedCredential
        }
        let credential = try JSONSerialization.data(withJSONObject: [
            "id": encode(registration.credentialID),
            "rawId": encode(registration.credentialID),
            "type": "public-key",
            "response": [
                "clientDataJSON": encode(registration.rawClientDataJSON),
                "attestationObject": encode(registration.rawAttestationObject ?? Data()),
                "transports": ["internal"],
            ],
        ])
        try await gateway.completePasskeyRegistration(name: name, credentialJSON: credential)
    }

    private func authorize(_ request: ASAuthorizationRequest) async throws -> ASAuthorization {
        try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            let controller = ASAuthorizationController(authorizationRequests: [request])
            controller.delegate = self
            controller.presentationContextProvider = self
            controller.performRequests()
        }
    }

    private func object(from data: Data) throws -> [String: Any] {
        guard let value = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw ApplePasskeyError.invalidOptions
        }
        return value
    }

    private func string(_ value: Any?) throws -> String {
        guard let value = value as? String, !value.isEmpty else { throw ApplePasskeyError.invalidOptions }
        return value
    }

    private func decode(_ value: String) throws -> Data {
        var value = value.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        value += String(repeating: "=", count: (4 - value.count % 4) % 4)
        guard let data = Data(base64Encoded: value) else { throw ApplePasskeyError.invalidOptions }
        return data
    }

    private func encode(_ data: Data) -> String {
        data.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}

extension ApplePasskeyCoordinator: ASAuthorizationControllerDelegate {
    public func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        continuation?.resume(returning: authorization)
        continuation = nil
    }

    public func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        continuation?.resume(throwing: error)
        continuation = nil
    }
}

extension ApplePasskeyCoordinator: ASAuthorizationControllerPresentationContextProviding {
    public func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first { $0.isKeyWindow } ?? ASPresentationAnchor()
    }
}

public enum ApplePasskeyError: Error {
    case invalidOptions
    case unexpectedCredential
}
