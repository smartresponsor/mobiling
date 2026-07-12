import SwiftUI

struct SecondFactorRequiredView: View {
    let onUseDifferentAccess: () -> Void
    let onChallengeSecondFactor: () async throws -> AuthSessionPayload?
    let onVerifySecondFactor: (VerifySecondFactorRequest) async throws -> AuthSessionPayload?
    let onAccessSession: (AuthSessionPayload) -> Void
    @State private var code = ""
    @State private var statusMessage: String?

    var body: some View {
        AccessEntryFormView(
            title: "Second factor required",
            subtitle: "Enter your authenticator or recovery code to finish signing in.",
            primaryActionTitle: "Verify code",
            secondaryActionTitle: "Refresh challenge",
            onPrimaryAction: {
                Task {
                    statusMessage = nil
                    do {
                        if let payload = try await onVerifySecondFactor(VerifySecondFactorRequest(code: code.trimmingCharacters(in: .whitespacesAndNewlines))) {
                            onAccessSession(payload)
                        } else {
                            statusMessage = accessUnavailableMessage
                        }
                    } catch {
                        statusMessage = "Second-factor verification could not be completed."
                    }
                }
            },
            onSecondaryAction: {
                Task {
                    statusMessage = nil
                    do {
                        if let payload = try await onChallengeSecondFactor() {
                            onAccessSession(payload)
                            statusMessage = "Second-factor challenge is ready."
                        } else {
                            statusMessage = accessUnavailableMessage
                        }
                    } catch {
                        statusMessage = "Second-factor challenge could not be refreshed."
                    }
                }
            },
            onBack: onUseDifferentAccess,
            statusMessage: statusMessage
        ) {
            VStack(alignment: .leading, spacing: 12) {
                TextField("Authenticator or recovery code", text: $code)
                    .textInputAutocapitalization(.never)
                    .keyboardType(.asciiCapable)
                    .textFieldStyle(.roundedBorder)
                Text("The pending sign-in is stored securely on this device.")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
        }
    }
}
