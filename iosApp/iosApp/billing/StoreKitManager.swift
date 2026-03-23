import ComposeApp
import StoreKit

/// Manages StoreKit 2 in-app purchases for the pro upgrade.
///
/// Registered into the Kotlin `StoreKitHelper` delegate at app startup
/// so that Compose code can trigger purchases without depending on UIKit/StoreKit.
@available(iOS 15.0, *)
final class StoreKitManager {

    static let shared = StoreKitManager()

    /// The product identifier configured in App Store Connect.
    private let productID = "io.github.rtarik.pcm.pro"

    /// Cached product.
    private(set) var product: Product?

    /// Listener for Transaction.updates (renewals, revocations, etc.).
    private var updateListenerTask: Task<Void, Never>?

    private init() {}

    // MARK: – Setup

    /// Fetch the product and start listening for transaction updates.
    func start() {
        updateListenerTask = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result {
                    await transaction.finish()
                    self?.onPurchased()
                }
            }
        }

        Task {
            do {
                let products = try await Product.products(for: [productID])
                product = products.first
                if let p = product {
                    print("StoreKit: fetched product '\(p.id)' — \(p.displayPrice)")
                    StoreKitHelper.shared.updateDisplayPrice(price: p.displayPrice)
                } else {
                    print("StoreKit: no product found for '\(productID)'. Check App Store Connect product ID.")
                }
            } catch {
                print("StoreKit: failed to fetch products: \(error.localizedDescription)")
            }
        }
    }

    // MARK: – Purchase

    func purchase(onSuccess: @escaping () -> Void, onError: @escaping () -> Void) {
        guard let product = product else {
            print("StoreKit: purchase failed — product is nil (not yet fetched or ID mismatch)")
            onError()
            return
        }

        Task {
            do {
                let result = try await product.purchase()
                switch result {
                case .success(let verification):
                    if case .verified(let transaction) = verification {
                        print("StoreKit: purchase verified for '\(transaction.productID)'")
                        await transaction.finish()
                        await MainActor.run { onSuccess() }
                    } else {
                        print("StoreKit: purchase verification failed")
                        await MainActor.run { onError() }
                    }
                case .userCancelled:
                    print("StoreKit: purchase cancelled by user")
                    await MainActor.run { onError() }
                case .pending:
                    print("StoreKit: purchase pending (e.g. Ask to Buy)")
                    await MainActor.run { onError() }
                @unknown default:
                    print("StoreKit: purchase unknown result")
                    await MainActor.run { onError() }
                }
            } catch {
                print("StoreKit: purchase threw error: \(error.localizedDescription)")
                await MainActor.run { onError() }
            }
        }
    }

    // MARK: – Restore

    func restore(onSuccess: @escaping () -> Void, onError: @escaping () -> Void) {
        Task {
            var found = false
            for await result in Transaction.currentEntitlements {
                if case .verified(let transaction) = result,
                   transaction.productID == productID {
                    found = true
                    break
                }
            }
            await MainActor.run {
                if found {
                    onSuccess()
                } else {
                    onError()
                }
            }
        }
    }

    // MARK: – Check existing entitlement (called at startup)

    /// Returns `true` if the user already owns the pro product.
    func checkEntitlement() async -> Bool {
        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result,
               transaction.productID == productID {
                return true
            }
        }
        return false
    }

    // MARK: – Private

    private func onPurchased() {
        // This is called when Transaction.updates delivers a verified transaction.
        // The Kotlin side handles persisting via claimPro().
    }
}
