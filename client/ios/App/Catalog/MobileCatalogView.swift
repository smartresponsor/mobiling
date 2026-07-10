import SwiftUI

// Marketing America Corp. Oleksandr Tishchenko
public struct MobileCatalogView: View {
    private let catalogFeatureBridge: CatalogFeatureBridge?
    @State private var activeCatalogNodeId: String?
    @State private var searchDraft: String
    @State private var activeSearchText: String?
    @State private var nodes: [CatalogNodeSummary] = []
    @State private var detail: CatalogNodeDetailPayload?
    @State private var errorText: String?
    @State private var isLoading: Bool = false

    public init(catalogFeatureBridge: CatalogFeatureBridge?, searchText: String? = nil, catalogNodeId: String? = nil) {
        self.catalogFeatureBridge = catalogFeatureBridge
        _activeCatalogNodeId = State(initialValue: catalogNodeId)
        _searchDraft = State(initialValue: searchText ?? "")
        _activeSearchText = State(initialValue: searchText)
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Catalog")
                .font(.headline)
            HStack {
                TextField("Search catalog", text: $searchDraft)
                    .textFieldStyle(.roundedBorder)
                Button("Search") {
                    activeCatalogNodeId = nil
                    activeSearchText = searchDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : searchDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                    Task { await loadCatalog() }
                }
            }
            HStack {
                Button("Root") {
                    activeCatalogNodeId = nil
                    activeSearchText = nil
                    searchDraft = ""
                    Task { await loadCatalog() }
                }
                if activeCatalogNodeId != nil || activeSearchText != nil {
                    Button("Back to catalog") {
                        activeCatalogNodeId = nil
                        activeSearchText = nil
                        Task { await loadCatalog() }
                    }
                }
            }
            if isLoading {
                Text("Loading catalog…")
            }
            if let errorText {
                Text(errorText)
            }
            if nodes.isEmpty && detail == nil && errorText == nil && isLoading == false {
                Text("No catalog nodes are available.")
            }
            if let detail {
                Text(detail.node.title)
                    .font(.headline)
                if let description = detail.description {
                    Text(description)
                }
                if detail.breadcrumbLabels.isEmpty == false {
                    Text(detail.breadcrumbLabels.joined(separator: " / "))
                        .font(.caption)
                }
                if detail.featuredProductIds.isEmpty == false {
                    Text("Featured products: \(detail.featuredProductIds.joined(separator: ", "))")
                        .font(.caption)
                }
            }
            ForEach(nodes, id: \.nodeId) { node in
                Button {
                    activeCatalogNodeId = node.nodeId
                    activeSearchText = nil
                    Task { await loadCatalog() }
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(node.title)
                            Text(node.slug ?? node.nodeId)
                                .font(.caption)
                        }
                        Spacer()
                        Text("\(node.childCount) / \(node.productCount ?? 0)")
                            .font(.caption)
                    }
                }
                .buttonStyle(.plain)
                .padding(.vertical, 4)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .task {
            await loadCatalog()
        }
    }

    private func loadCatalog() async {
        guard let catalogFeatureBridge else {
            errorText = "Catalog bridge is not configured."
            nodes = []
            detail = nil
            return
        }

        isLoading = true
        do {
            if let activeCatalogNodeId {
                detail = try await catalogFeatureBridge.detail(nodeId: activeCatalogNodeId)
                nodes = try await catalogFeatureBridge.list(query: ListCatalogNodesQuery(parentNodeId: activeCatalogNodeId, searchText: nil, includeEmptyNodes: true))
            } else {
                detail = nil
                nodes = try await catalogFeatureBridge.list(query: ListCatalogNodesQuery(parentNodeId: nil, searchText: activeSearchText, includeEmptyNodes: true))
            }
            errorText = nil
        } catch {
            nodes = []
            detail = nil
            errorText = error.localizedDescription
        }
        isLoading = false
    }
}
