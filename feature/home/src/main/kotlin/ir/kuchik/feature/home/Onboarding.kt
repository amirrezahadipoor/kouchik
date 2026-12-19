package ir.kuchik.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.PrimaryAction
import kotlinx.coroutines.launch

private val Pages: List<Pair<Int, Int>> = listOf(
    R.string.onboarding_1_title to R.string.onboarding_1_body,
    R.string.onboarding_2_title to R.string.onboarding_2_body,
    R.string.onboarding_3_title to R.string.onboarding_3_body,
)

@Composable
fun Onboarding(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { Pages.size })
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val last = pager.currentPage == Pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onDone) {
                Text(text = stringResource(R.string.onboarding_skip))
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val (title, body) = Pages[page]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                KuchikCompanion(
                    mood = when (page) {
                        0 -> CompanionMood.Curious
                        1 -> CompanionMood.Working
                        else -> CompanionMood.Happy
                    },
                    size = 190.dp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            Pages.indices.forEach { index ->
                val active = index == pager.currentPage
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(if (active) 24.dp else 8.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(if (active) colors.primary else colors.outlineVariant),
                )
            }
        }
        PrimaryAction(
            text = stringResource(
                if (last) R.string.onboarding_start else R.string.onboarding_next,
            ),
            onClick = {
                if (last) {
                    onDone()
                } else {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            },
        )
    }
}
