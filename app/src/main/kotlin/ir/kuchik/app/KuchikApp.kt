package ir.kuchik.app

import android.app.Application
import ir.kuchik.app.di.AppContainer

class KuchikApp : Application() {
    val container: AppContainer by lazy(LazyThreadSafetyMode.NONE) { AppContainer(this) }
}
