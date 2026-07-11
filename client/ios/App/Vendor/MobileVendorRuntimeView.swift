import SwiftUI

public struct MobileVendorRuntimeView: View {
    private let vendorId: String?
    private let vendorRuntimeGateway: VendorRuntimeGateway?

    @State private var runtime: MobileVendorRuntimeScreenContract?
    @State private var errorMessage: String?

    public init(vendorId: String?, vendorRuntimeGateway: VendorRuntimeGateway?) {
        self.vendorId = vendorId
        self.vendorRuntimeGateway = vendorRuntimeGateway
    }

    public var body: some View {
        List {
            Section {
                Text("Runtime Dashboard")
                    .font(.headline)
            }

            if let errorMessage {
                Section { Text(errorMessage) }
            } else if let runtime {
                Section("Readiness") {
                    Text(runtime.readyForOperations ? "Ready for operations" : "Needs attention")
                    field("Alerts", String(runtime.alertCount))
                }
                Section("Runtime") {
                    field("Vendor ID", runtime.vendorId)
                    field("Finance", runtime.financeStatus)
                    field("Operations", runtime.operationalStatus)
                    field("Integration", runtime.integrationStatus)
                }
            } else {
                Section { Text("Loading vendor runtime...") }
            }
        }
        .navigationTitle("Runtime")
        .task(id: vendorId ?? "") { await load() }
    }

    @ViewBuilder
    private func field(_ label: String, _ value: String?) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundColor(.secondary)
            Text(value?.isEmpty == false ? value! : "—")
        }
    }

    private func load() async {
        runtime = nil
        errorMessage = nil

        guard let vendorId, !vendorId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            errorMessage = "Runtime dashboard requires an active vendor session."
            return
        }

        guard let vendorRuntimeGateway else {
            errorMessage = "Vendor runtime gateway is not available."
            return
        }

        do {
            let payload = try await LoadVendorRuntimeUseCase(gateway: vendorRuntimeGateway)(vendorId: vendorId)
            runtime = MobileVendorRuntimeScreenContract(payload: payload)
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
