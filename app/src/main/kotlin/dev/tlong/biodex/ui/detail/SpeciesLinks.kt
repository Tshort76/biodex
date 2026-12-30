package dev.tlong.biodex.ui.detail

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.ui.common.label
import dev.tlong.biodex.ui.theme.DexTheme

/** D99: a link that leaves the app, marked with the box-and-arrow every phone uses for one. */
@Composable
internal fun ExternalLink(label: String, onClick: () -> Unit) =
    SpeciesLink(label, external = true, onClick = onClick)

@Composable
internal fun SpeciesLink(label: String, external: Boolean, onClick: () -> Unit) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent,
        )
        if (external) Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = "Opens in the browser",
            tint = colors.accent,
            modifier = Modifier.size(14.dp),
        )
    }
}

/**
 * The way out to D36's Nearest screen. A row rather than a button because it is a detour
 * from this species, not an action on it.
 */
@Composable
internal fun NearestLink(onClick: () -> Unit) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = "Nearest species",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent,
        )
        Box(modifier = Modifier.weight(1f))
        Text(text = "\u203A", color = colors.faint)
    }
}
