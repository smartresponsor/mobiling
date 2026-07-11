import SwiftUI

public struct MobilePageView: View {
    private let pageFeatureBridge: PageFeatureBridge?
    @State private var activeSlug: String?
    @State private var pages: [MobilePageSummary] = []
    @State private var page: MobilePagePayload?
    @State private var errorText: String?
    @State private var acceptedText: String?
    @State private var isLoading = false

    public init(pageFeatureBridge: PageFeatureBridge?, slug: String? = nil) {
        self.pageFeatureBridge = pageFeatureBridge
        _activeSlug = State(initialValue: slug)
    }

    public var body: some View {
        List {
            Section("Pages") {
                if activeSlug != nil { Button("All pages") { activeSlug = nil; Task { await load() } } }
                if isLoading { Text("Loading page…") }
                if let errorText { Text(errorText) }
                if let acceptedText { Text(acceptedText) }
            }
            if let page {
                Section(page.title) {
                    Text(page.bodyText.isEmpty ? page.bodyHtml ?? "No page content." : page.bodyText)
                    Text("Revision \(page.revisionNumber ?? 0)").font(.caption)
                    if page.acceptanceRequired && page.accepted == false {
                        Text("Acceptance required").font(.caption)
                        Button("Accept") { Task { await accept(page) } }
                    }
                }
            }
            Section("Published") {
                ForEach(pages) { item in
                    Button { activeSlug = item.slug; Task { await load() } } label: {
                        VStack(alignment: .leading) { Text(item.title); Text(item.slug).font(.caption) }
                    }
                }
            }
        }
        .task { await load() }
    }

    private func load() async {
        guard let pageFeatureBridge else { errorText = "Page bridge is not configured."; return }
        isLoading = true
        do { if let activeSlug { page = try await pageFeatureBridge.view(slug: activeSlug); pages = [] } else { pages = try await pageFeatureBridge.list(); page = nil }; errorText = nil } catch { errorText = error.localizedDescription }
        isLoading = false
    }

    private func accept(_ currentPage: MobilePagePayload) async {
        guard let pageFeatureBridge else { errorText = "Page bridge is not configured."; return }
        guard let revisionNumber = currentPage.revisionNumber, let checksum = currentPage.checksum else { errorText = "Page revision is not ready for acceptance."; return }
        do {
            _ = try await pageFeatureBridge.accept(slug: currentPage.slug, revisionNumber: revisionNumber, checksum: checksum)
            page = MobilePagePayload(code: currentPage.code, slug: currentPage.slug, title: currentPage.title, kind: currentPage.kind, status: currentPage.status, revisionNumber: currentPage.revisionNumber, bodyHtml: currentPage.bodyHtml, bodyText: currentPage.bodyText, checksum: currentPage.checksum, publishedAt: currentPage.publishedAt, updatedAt: currentPage.updatedAt, acceptanceRequired: currentPage.acceptanceRequired, accepted: true)
            acceptedText = "Page accepted."
            errorText = nil
        } catch { errorText = error.localizedDescription }
    }
}
