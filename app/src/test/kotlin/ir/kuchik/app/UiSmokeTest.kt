package ir.kuchik.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.kuchik.core.model.AppLanguage
import ir.kuchik.core.model.ThemeMode
import ir.kuchik.design.Badge
import ir.kuchik.design.BadgeRow
import ir.kuchik.design.KuchikTheme
import ir.kuchik.design.LocalizedContent
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.EmptyState
import ir.kuchik.design.components.ErrorNote
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.PillSlider
import ir.kuchik.design.components.PrimaryAction
import ir.kuchik.design.components.ProgressWave
import ir.kuchik.design.components.SegmentedChoice
import ir.kuchik.design.components.SoftCard
import ir.kuchik.feature.home.Onboarding
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The strict UI gauntlet: the real composables, the real font, real text measurement
 * and real clicks — rendered on the JVM by Robolectric, so CI can run it ten times
 * over ten device shapes without an emulator.
 *
 * It exists because a compile error is not the only way an Android UI dies: a
 * CompositionLocal without a provider, an intrinsic measurement inside a weighted row,
 * a font that fails to load, or an animation that throws only when a second instance
 * appears are all invisible to `assembleDebug`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [34])
class UiSmokeTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // ---------------------------------------------------------------- iterations

    @Test
    @Config(qualifiers = "fa-rIR-w320dp-h640dp-hdpi")
    fun pass01_small_persian_light() = fullPass(ThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "fa-rIR-w320dp-h640dp-night-hdpi")
    fun pass02_small_persian_dark() = fullPass(ThemeMode.DARK)

    @Test
    @Config(qualifiers = "fa-rIR-w360dp-h740dp-xhdpi")
    fun pass03_mid_persian_light() = fullPass(ThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h891dp-night-xxhdpi")
    fun pass04_pixel_persian_dark() = fullPass(ThemeMode.DARK)

    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
    fun pass05_pixel_persian_amoled() = fullPass(ThemeMode.AMOLED)

    @Test
    @Config(qualifiers = "fa-rIR-w600dp-h960dp-hdpi")
    fun pass06_tablet_persian() = fullPass(ThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "fa-rIR-w640dp-h360dp-land-hdpi")
    fun pass07_landscape_persian() = fullPass(ThemeMode.DARK)

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h740dp-xhdpi")
    fun pass08_english_light() = fullPass(ThemeMode.LIGHT, AppLanguage.ENGLISH)

    @Test
    @Config(qualifiers = "fa-rIR-w840dp-h1000dp-hdpi")
    fun pass09_expanded_persian() = fullPass(ThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "fa-rIR-w480dp-h1000dp-night-xxhdpi")
    fun pass10_tall_persian_dark() = fullPass(ThemeMode.DARK)

    // -------------------------------------------------------------------- the pass

    private fun fullPass(mode: ThemeMode, language: AppLanguage = AppLanguage.PERSIAN) {
        var finished = false
        val phase = androidx.compose.runtime.mutableIntStateOf(0)
        rule.setContent {
            KuchikTheme(mode = mode) {
                LocalizedContent(language = language) {
                    if (phase.intValue == 0) {
                        // Onboarding owns the whole window (it is fillMaxSize), so it must
                        // not be nested inside a scrollable parent — that would give it
                        // zero height and the button would be unreachable.
                        Onboarding(
                            onDone = {
                                finished = true
                                phase.intValue = 1
                            },
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            KuchikHeader(title = "کوچیک", onBack = {})
                            KitchenSink()
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // The onboarding flow is where the reported crash lived: press the primary
        // action until the last page finishes. Any exception fails the test.
        val next = label("onboarding_next")
        val start = label("onboarding_start")
        repeat(2) {
            rule.onNodeWithText(next).performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithText(start).performClick()
        rule.waitForIdle()
        assertTrue("onboarding never reported completion", finished)

        // The kitchen sink is now on screen: it re-rendered every shared component at
        // this device shape, in this theme, in this language.
        rule.onNodeWithText("کیفیت بالا").assertExists()
    }

    private fun label(name: String): String {
        val id = rule.activity.resources.getIdentifier(
            name,
            "string",
            rule.activity.packageName,
        )
        check(id != 0) { "missing string resource: $name" }
        return rule.activity.getString(id)
    }
}

@androidx.compose.runtime.Composable
private fun KitchenSink() {
    val options = listOf("high", "smallest", "balanced", "messenger")
    val names = mapOf(
        "high" to "کیفیت بالا",
        "smallest" to "نهایت فشرده‌سازی",
        "balanced" to "ایده‌آل",
        "messenger" to "مناسب پیام‌رسان",
    )
    SegmentedChoice(options = options, selected = "balanced", onSelect = {}, label = { names.getValue(it) })
    BadgeRow(
        Badge(label = "حجم اصلی", value = "۱۲٫۴ مگابایت"),
        Badge(label = "تخمین", value = "۳٫۱ مگابایت", accent = true),
        Badge(label = "ابعاد", value = "۴۰۳۲×۳۰۲۴"),
    )
    PillSlider(value = 0.6f, onValueChange = {}, contentDescription = "کیفیت")
    ProgressWave(progress = 0.42f)
    SoftCard(onClick = {}) {
        Text("کارت")
    }
    PrimaryAction(text = "شروع", onClick = {})
    EmptyState(title = "هنوز چیزی نیست", body = "چند عکس انتخاب کنید تا شروع کنیم.")
    ErrorNote(message = "فضای کافی نیست", hint = "چند فایل را پاک کنید.")
    CompanionMood.entries.forEach { mood ->
        KuchikCompanion(mood = mood, size = 96.dp, progress = if (mood == CompanionMood.Working) 0.4f else null)
    }
}
