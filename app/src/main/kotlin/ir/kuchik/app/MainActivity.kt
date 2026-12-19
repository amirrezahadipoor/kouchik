package ir.kuchik.app

import android.content.ComponentCallbacks2
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.kuchik.app.nav.AppNav
import ir.kuchik.core.model.AppSettings
import ir.kuchik.design.KuchikTheme
import ir.kuchik.design.LocalPersianDigits
import ir.kuchik.design.LocalizedContent
import ir.kuchik.design.ProvideWindowSize

class MainActivity : ComponentActivity() {

    private val sharedUris = mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sharedUris.value = sharedUrisOf(intent)
        val container = (application as KuchikApp).container
        setContent {
            val settings by container.settings.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())
            splash.setKeepOnScreenCondition { false }
            LocalizedContent(language = settings.language) {
                KuchikTheme(mode = settings.theme, dynamicColor = settings.dynamicColor) {
                    CompositionLocalProvider(LocalPersianDigits provides settings.persianDigits) {
                        ProvideWindowSize {
                                AppNav(
                                sharedUris = sharedUris.value,
                                onSharedConsumed = { sharedUris.value = emptyList() },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * The activity is `singleTask`, so a second share (or a deep link) arrives
     * here instead of in [onCreate]. Without this override those files were dropped.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incoming = sharedUrisOf(intent)
        if (incoming.isNotEmpty()) sharedUris.value = incoming
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            (application as KuchikApp).container.images.trimPreviewCache()
        }
    }

    private fun sharedUrisOf(intent: Intent?): List<Uri> = when (intent?.action) {
        Intent.ACTION_VIEW -> listOfNotNull(intent.data)

        Intent.ACTION_SEND -> listOfNotNull(
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
        )

        Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(
            intent,
            Intent.EXTRA_STREAM,
            Uri::class.java,
        ).orEmpty()

        else -> emptyList()
    }
}
