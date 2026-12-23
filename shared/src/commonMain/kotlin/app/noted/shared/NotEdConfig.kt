package app.noted.shared

import kotlinx.serialization.json.Json

object NotEdConfig {
    const val APP_NAME = "notED"
    const val BUNDLE_ID = "app.noted.client"
    const val PRO_PRODUCT_ID = "noted_pro_lifetime"

    /**
     * Instance JSON tolérante aux évolutions et champs manquants/inattendus de l'API EcoleDirecte.
     */
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    val prettyJson: Json = Json(from = json) {
        prettyPrint = true
    }
}
