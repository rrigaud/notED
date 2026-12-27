package app.noted.client

import android.app.Application
import app.noted.shared.NotEdAndroidContext

class NotEdApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotEdAndroidContext.init(this)
    }
}
