import SwiftUI

public struct MobileVendorProfileView: View {
    private let vendorId: String?
    private let vendorProfileGateway: VendorProfileGateway?

    @State private var profile: MobileVendorProfileScreenContract?
    @State private var errorMessage: String?
    @State private var saveMessage: String?
    @State private var displayName: String = ""
    @State private var brandName: String = ""
    @State private var about: String = ""
    @State private var website: String = ""
    @State private var saving: Bool = false

    public init(vendorId: String?, vendorProfileGateway: VendorProfileGateway?) {
        self.vendorId = vendorId
        self.vendorProfileGateway = vendorProfileGateway
    }

    public var body: some View {
        List {
            Section {
                Text("My Profile")
                    .font(.headline)
            }

            if let errorMessage {
                Section {
                    Text(errorMessage)
                }
            } else if let profile {
                Section("Identity") {
                    field("Vendor ID", profile.vendorId)
                    field("Display", profile.title)
                    field("Brand", profile.brandName)
                    field("Status", profile.status)
                    field("Publication", profile.publicationStatus)
                }

                Section("Readiness") {
                    ProgressView(value: Double(profile.completionPercent), total: 100)
                    Text("Completion: \(profile.completionPercent)%")
                    Text(profile.readyForPublishing ? "Ready for publishing" : "Not ready yet")
                    field("Next action", profile.nextAction)
                }

                Section("Public profile") {
                    field("About", profile.about)
                    field("Website", profile.website)
                    field("Avatar URL", profile.avatarUrl)
                    field("Cover URL", profile.coverUrl)
                }

                Section("Edit profile") {
                    TextField("Display name", text: $displayName)
                    TextField("Brand name", text: $brandName)
                    TextField("About", text: $about, axis: .vertical)
                    TextField("Website", text: $website)
                    Button(saving ? "Saving..." : "Save profile") {
                        Task { await save(profile: profile) }
                    }
                    .disabled(saving)

                    if let saveMessage {
                        Text(saveMessage)
                            .font(.footnote)
                    }
                }
            } else {
                Section {
                    Text("Loading vendor profile...")
                }
            }
        }
        .navigationTitle("My Profile")
        .task(id: vendorId ?? "") {
            await load()
        }
    }

    @ViewBuilder
    private func field(_ label: String, _ value: String?) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.caption)
                .foregroundColor(.secondary)
            Text(value?.isEmpty == false ? value! : "—")
        }
    }

    private func load() async {
        profile = nil
        errorMessage = nil

        guard let vendorId, !vendorId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            errorMessage = "Profile requires an active vendor session."
            return
        }

        guard let vendorProfileGateway else {
            errorMessage = "Vendor profile gateway is not available."
            return
        }

        do {
            let payload = try await LoadVendorProfileUseCase(gateway: vendorProfileGateway)(vendorId: vendorId)
            profile = MobileVendorProfileScreenContract(payload: payload)
            displayName = profile?.title ?? ""
            brandName = profile?.brandName ?? ""
            about = profile?.about ?? ""
            website = profile?.website ?? ""
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

private extension MobileVendorProfileView {
    func save(profile currentProfile: MobileVendorProfileScreenContract) async {
        guard let vendorId, !vendorId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            saveMessage = "Profile requires an active vendor session."
            return
        }

        guard let vendorProfileGateway else {
            saveMessage = "Vendor profile gateway is not available."
            return
        }

        saving = true
        saveMessage = nil

        do {
            let payload = try await UpdateVendorProfileUseCase(gateway: vendorProfileGateway)(
                vendorId: vendorId,
                request: MobileVendorProfileUpdateRequest(
                    displayName: displayName,
                    brandName: brandName,
                    about: about,
                    website: website,
                    avatarUrl: currentProfile.avatarUrl,
                    coverUrl: currentProfile.coverUrl
                )
            )
            profile = MobileVendorProfileScreenContract(payload: payload)
            saveMessage = "Vendor profile saved."
        } catch {
            saveMessage = error.localizedDescription
        }

        saving = false
    }
}
