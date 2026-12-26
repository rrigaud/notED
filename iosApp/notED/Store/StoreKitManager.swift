import Foundation
import StoreKit
import NotEdShared

@MainActor
final class StoreKitManager: ObservableObject {
    nonisolated static let proProductID = NotEdConfig.shared.PRO_PRODUCT_ID

    /// Drapeau global de monétisation : `false` = app 100 % gratuite au lancement.
    /// Passer à `true` le jour où tu voudras réactiver le Pack Pro (achat unique IAP).
    static let paywallEnabled = false

    @Published private(set) var product: Product?
    @Published private(set) var entitlementState: EntitlementState = .locked
    @Published private(set) var isPurchasing = false
    @Published var statusMessage: String?

    private var updatesTask: Task<Void, Never>?

    var isProUnlocked: Bool {
        !Self.paywallEnabled || entitlementState == .unlocked
    }

    init() {
        guard Self.paywallEnabled else { return }
        updatesTask = listenForTransactions()
        Task {
            await loadProduct()
            await refreshEntitlements()
        }
    }

    deinit {
        updatesTask?.cancel()
    }

    func loadProduct() async {
        do {
            let products = try await Product.products(for: [Self.proProductID])
            product = products.first
        } catch {
            statusMessage = nil
        }
    }

    func refreshEntitlements() async {
        var found = false
        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result,
               transaction.productID == Self.proProductID,
               transaction.revocationDate == nil {
                found = true
            }
        }
        if found {
            entitlementState = .unlocked
        } else if entitlementState != .pending {
            entitlementState = .locked
        }
    }

    func purchasePro() async {
        guard !isPurchasing else { return }
        if product == nil {
            await loadProduct()
        }
        guard let product else {
            statusMessage = "Produit non disponible (configurez App Store Connect ou StoreKit Testing)."
            return
        }

        isPurchasing = true
        defer { isPurchasing = false }

        do {
            let result = try await product.purchase()
            switch result {
            case .success(let verification):
                if case .verified(let transaction) = verification {
                    await transaction.finish()
                    entitlementState = .unlocked
                    statusMessage = "Pack Pro activé ! Merci."
                } else {
                    statusMessage = "Transaction non vérifiée."
                }
            case .pending:
                entitlementState = .pending
                statusMessage = "En attente d'autorisation parentale."
            case .userCancelled:
                break
            @unknown default:
                break
            }
        } catch {
            statusMessage = "Achat impossible : \(error.localizedDescription)"
        }
    }

    func restorePurchases() async {
        do {
            try await AppStore.sync()
            await refreshEntitlements()
            statusMessage = isProUnlocked
                ? "Pack Pro restauré sur cet appareil."
                : "Aucun achat Pack Pro trouvé sur ce compte Apple."
        } catch {
            statusMessage = "Restauration impossible : \(error.localizedDescription)"
        }
    }

    private func listenForTransactions() -> Task<Void, Never> {
        Task.detached { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result,
                   transaction.productID == Self.proProductID {
                    await transaction.finish()
                    await self?.refreshEntitlements()
                }
            }
        }
    }
}
