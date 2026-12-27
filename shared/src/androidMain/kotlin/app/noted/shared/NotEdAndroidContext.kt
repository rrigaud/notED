package app.noted.shared

import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * Contexte applicatif léger pour les implémentations Android de `:shared`
 * (stockage chiffré Keystore + détection du mode Debug).
 * À initialiser dès `Application.onCreate()`.
 */
object NotEdAndroidContext {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        checkNotNull(appContext) {
            "NotEdAndroidContext.init(context) doit être appelé dans Application.onCreate()."
        }

    fun isDebuggable(): Boolean {
        val ctx = appContext ?: return false
        return (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
}
