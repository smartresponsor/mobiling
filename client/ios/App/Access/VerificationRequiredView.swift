import SwiftUI

struct VerificationRequiredView: View {
    let onUseDifferentAccess: () -> Void
    let onConfirmVerification: (ConfirmVerificationRequest) async throws -> AuthSessionPayload?
    let onResendVerification: () async throws -> AuthSessionPayload?
    let onAccessSession: (AuthSessionPayload) -> Void
    @State private var code = ""
    @State private var statusMessage: String?

    var body: some View {
        AccessEntryFormView(
            title: "Verification required",
            subtitle: "Enter the verification code sent to your email address.",
            primaryActionTitle: "Verify access",
            secondaryActionTitle: "Resend code",
            onPrimaryAction: {
                Task {
                    statusMessage = nil
                    do {
                        if let payload = try await onConfirmVerification(ConfirmVerificationRequest(code: code.trimmingCharacters(in: .whitespacesAndNewlines))) {
                            onAccessSession(payload)
                        } else {
                            statusMessage = accessUnavailableMessage
                        }
                    } catch {
                        statusMessage = "Verification could not be completed."
                    }
                }
            },
            onSecondaryAction: {
                Task {
                    statusMessage = nil
                    do {
                        if let payload = try await onResendVerification() {
                            onAccessSession(payload)
                            statusMessage = "A new verification code was sent."
                        } else {
                            statusMessage = accessUnavailableMessage
                        }
                    } catch {
                        statusMessage = "Verification code could not be resent."
                    }
                }
            },
            onBack: onUseDifferentAccess,
            statusMessage: statusMessage
        ) {
            VStack(alignment: .leading, spacing: 12) {
                TextField("Verification code", text: $code)
                    .textInputAutocapitalization(.never)
                    .keyboardType(.numberPad)
                    .textFieldStyle(.roundedBorder)
                Text("The one-time continuation is stored securely on this device.")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
        }
    }
}
