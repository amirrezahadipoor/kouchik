package ir.kuchik.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ir.kuchik.design.LocalKuchikAccents

/**
 * One section heading, everywhere.
 *
 * Before this the screens each invented their own: a bare `Text` in one place, a
 * `titleMedium` in another, different gaps above them. That inconsistency is most
 * of what reads as "unfinished" in a settings-heavy screen. A 3dp gold rule plus a
 * fixed gap above and a fixed gap below gives every section the same rhythm, and the
 * rule carries the brand accent without spending colour on the text itself.
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val accents = LocalKuchikAccents.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 14.dp)
                .background(
                    color = accents.gold,
                    shape = RoundedCornerShape(2.dp),
                ),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}
