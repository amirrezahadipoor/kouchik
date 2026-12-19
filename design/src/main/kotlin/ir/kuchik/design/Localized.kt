package ir.kuchik.design

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import ir.kuchik.core.model.AppLanguage
import java.util.Locale

@Composable
fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val tag = language.tag
    if (tag.isEmpty()) {
        content()
        return
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val localized = remember(context, configuration, tag) {
        val locale = Locale.forLanguageTag(tag)
        context.createConfigurationContext(Configuration(configuration).apply { setLocale(locale) })
    }
    CompositionLocalProvider(
        LocalConfiguration provides localized.resources.configuration,
        LocalResources provides localized.resources,
        LocalLayoutDirection provides if (tag == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}
