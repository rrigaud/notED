package app.noted.client

import android.app.Activity
import android.content.Context
import app.noted.shared.NotEdConfig
import app.noted.shared.domain.entitlement.WelcomeBonusManager
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BillingUiState(
    val isPurchased: Boolean = false,
    val isPending: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    val displayPrice: String = WelcomeBonusManager.DEFAULT_PRICE_LABEL,
    val statusMessage: String? = null,
)

/**
 * Intégration Google Play Billing pour l'achat unique à vie `noted_pro_lifetime`.
 * Symétrique à `StoreKitManager.swift` sur iOS :
 * - connexion automatique avec reconnexion intégrée (`enableAutoServiceReconnection`) ;
 * - récupération du prix localisé Google Play (repli sur `3,99 €`) ;
 * - acknowledgement obligatoire de tout achat confirmé ;
 * - restauration propre des achats existants ;
 * - aucun crash si Play Services est absent ou si le produit n'est pas encore créé dans Play Console.
 */
class PlayBillingManager(context: Context) : PurchasesUpdatedListener {
    private val appContext = context.applicationContext
    private val productId = NotEdConfig.PRO_PRODUCT_ID

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    @Volatile
    private var productDetails: ProductDetails? = null

    @Volatile
    private var isConnecting = false

    private val billingClient: BillingClient? = runCatching {
        BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .enableAutoServiceReconnection()
            .build()
    }.getOrNull()

    init {
        connectIfNeeded()
    }

    fun refreshPurchases(isUserRestore: Boolean = false) {
        val client = billingClient ?: run {
            if (isUserRestore) {
                _state.update { it.copy(statusMessage = "Google Play n'est pas disponible sur cet appareil.") }
            }
            return
        }
        if (!client.isReady) {
            if (isUserRestore) {
                _state.update { it.copy(isRestoring = true, statusMessage = null) }
            }
            connectIfNeeded(onReady = {
                queryProductDetails()
                queryExistingPurchases(isUserRestore = isUserRestore)
            }, onFailed = {
                if (isUserRestore) {
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = "Connexion à Google Play impossible pour le moment.",
                        )
                    }
                }
            })
            return
        }
        if (productDetails == null) {
            queryProductDetails()
        }
        queryExistingPurchases(isUserRestore = isUserRestore)
    }

    fun purchasePro(activity: Activity) {
        val client = billingClient ?: run {
            _state.update { it.copy(statusMessage = "Google Play n'est pas disponible sur cet appareil.") }
            return
        }
        if (_state.value.isPurchasing) return

        _state.update { it.copy(isPurchasing = true, statusMessage = null) }

        if (!client.isReady) {
            connectIfNeeded(
                onReady = {
                    queryProductDetails { details ->
                        if (details == null) {
                            _state.update {
                                it.copy(
                                    isPurchasing = false,
                                    statusMessage = "Produit non disponible (configurez Google Play Console).",
                                )
                            }
                        } else {
                            launchBillingFlow(activity, client, details)
                        }
                    }
                },
                onFailed = {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            statusMessage = "Connexion à Google Play impossible pour le moment.",
                        )
                    }
                },
            )
            return
        }

        val cached = productDetails
        if (cached != null) {
            launchBillingFlow(activity, client, cached)
        } else {
            queryProductDetails { details ->
                if (details == null) {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            statusMessage = "Produit non disponible (configurez Google Play Console).",
                        )
                    }
                } else {
                    launchBillingFlow(activity, client, details)
                }
            }
        }
    }

    fun restorePurchases() {
        refreshPurchases(isUserRestore = true)
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun close() {
        runCatching { billingClient?.endConnection() }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                _state.update { it.copy(isPurchasing = false) }
                if (!purchases.isNullOrEmpty()) {
                    handlePurchases(purchases, isUserRestore = false)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(isPurchasing = false) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.update { it.copy(isPurchasing = false) }
                queryExistingPurchases(isUserRestore = false)
            }
            else -> {
                val msg = result.debugMessage.takeIf { it.isNotBlank() }?.let { "Achat impossible : $it" }
                    ?: "Achat impossible pour le moment."
                _state.update { it.copy(isPurchasing = false, statusMessage = msg) }
            }
        }
    }

    private fun connectIfNeeded(onReady: (() -> Unit)? = null, onFailed: (() -> Unit)? = null) {
        val client = billingClient ?: run {
            onFailed?.invoke()
            return
        }
        if (client.isReady) {
            onReady?.invoke()
            return
        }
        if (isConnecting && onReady == null) return
        isConnecting = true

        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    isConnecting = false
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        if (onReady != null) {
                            onReady()
                        } else {
                            queryProductDetails()
                            queryExistingPurchases(isUserRestore = false)
                        }
                    } else {
                        onFailed?.invoke()
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isConnecting = false
                }
            })
        }.onFailure {
            isConnecting = false
            onFailed?.invoke()
        }
    }

    private fun queryProductDetails(onComplete: ((ProductDetails?) -> Unit)? = null) {
        val client = billingClient ?: run {
            onComplete?.invoke(null)
            return
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()

        runCatching {
            client.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val details = queryProductDetailsResult.productDetailsList.firstOrNull { it.productId == productId }
                    productDetails = details
                    val formatted = details?.oneTimePurchaseOfferDetails?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        _state.update { it.copy(displayPrice = formatted) }
                    }
                    onComplete?.invoke(details)
                } else {
                    onComplete?.invoke(null)
                }
            }
        }.onFailure {
            onComplete?.invoke(null)
        }
    }

    private fun queryExistingPurchases(isUserRestore: Boolean) {
        val client = billingClient ?: return
        if (isUserRestore) {
            _state.update { it.copy(isRestoring = true, statusMessage = null) }
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        runCatching {
            client.queryPurchasesAsync(params) { billingResult, purchases ->
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    handlePurchases(purchases, isUserRestore = isUserRestore)
                } else if (isUserRestore) {
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = "Restauration impossible pour le moment.",
                        )
                    }
                }
            }
        }.onFailure {
            if (isUserRestore) {
                _state.update {
                    it.copy(
                        isRestoring = false,
                        statusMessage = "Restauration impossible pour le moment.",
                    )
                }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, isUserRestore: Boolean) {
        val matching = purchases.filter { productId in it.products }
        val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }

        when {
            purchased != null -> {
                if (!purchased.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchased.purchaseToken)
                        .build()
                    billingClient?.acknowledgePurchase(ackParams) { ackResult ->
                        val ok = ackResult.responseCode == BillingClient.BillingResponseCode.OK
                        if (ok) {
                            _state.update {
                                it.copy(
                                    isPurchased = true,
                                    isPending = false,
                                    isRestoring = false,
                                    statusMessage = if (isUserRestore) {
                                        "Pack PRO restauré sur cet appareil."
                                    } else {
                                        "Pack PRO activé ! Merci."
                                    },
                                )
                            }
                        } else {
                            _state.update {
                                it.copy(
                                    isRestoring = false,
                                    statusMessage = "Achat détecté mais confirmation en attente. Réessaie dans un instant.",
                                )
                            }
                        }
                    }
                } else {
                    _state.update {
                        it.copy(
                            isPurchased = true,
                            isPending = false,
                            isRestoring = false,
                            statusMessage = if (isUserRestore) "Pack PRO restauré sur cet appareil." else it.statusMessage,
                        )
                    }
                }
            }
            pending != null -> {
                _state.update {
                    it.copy(
                        isPending = true,
                        isRestoring = false,
                        statusMessage = "Paiement en attente de validation.",
                    )
                }
            }
            else -> {
                _state.update {
                    it.copy(
                        isPurchased = false,
                        isPending = false,
                        isRestoring = false,
                        statusMessage = if (isUserRestore) {
                            "Aucun achat Pack PRO trouvé sur ce compte Google."
                        } else {
                            it.statusMessage
                        },
                    )
                }
            }
        }
    }

    private fun launchBillingFlow(activity: Activity, client: BillingClient, details: ProductDetails) {
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()
        val launchResult = client.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            val msg = launchResult.debugMessage.takeIf { it.isNotBlank() }?.let { "Achat impossible : $it" }
                ?: "Impossible d'ouvrir le paiement Google Play."
            _state.update { it.copy(isPurchasing = false, statusMessage = msg) }
        }
    }
}
