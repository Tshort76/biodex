package dev.tlong.biodex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.ui.theme.DexTheme

internal val SightingSex.symbol: String
    get() = when (this) {
        SightingSex.MALE -> "♂︎"
        SightingSex.FEMALE -> "♀︎"
        SightingSex.PAIR -> "♂︎♀︎"
    }

internal val SightingSex.label: String
    get() = when (this) {
        SightingSex.MALE -> "Male"
        SightingSex.FEMALE -> "Female"
        SightingSex.PAIR -> "Male + female"
    }

@Composable
internal fun SightingSexBadges(recorded: Set<SightingSex>, modifier: Modifier = Modifier) {
    SightingBadges(SightingSex.progressOptions, recorded, { it.label }, modifier) { sex, color, badge ->
        Icon(
            painter = painterResource(if (sex == SightingSex.MALE) R.drawable.ic_male else R.drawable.ic_female),
            contentDescription = null,
            tint = color,
            modifier = badge.size(16.dp),
        )
    }
}

@Composable
internal fun <T> SightingBadges(
    options: List<T>,
    recorded: Set<T>,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    content: @Composable (T, Color, Modifier) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xD9212422))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        options.forEach { option ->
            val isRecorded = option in recorded
            content(
                option,
                if (isRecorded) Color.White else Color(0xFF999C99),
                Modifier.clearAndSetSemantics {
                    contentDescription = "${label(option)}: ${if (isRecorded) "recorded" else "still to find"}"
                },
            )
        }
    }
}

@Composable
internal fun SightingSexPicker(
    selected: SightingSex?,
    onSelect: (SightingSex?) -> Unit,
    enabled: Boolean = true,
) {
    FlowRow(
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Sex", style = MaterialTheme.typography.labelMedium, color = DexTheme.colors.muted)
        SightingSex.entries.forEach { sex ->
            FilterChip(
                selected = selected == sex,
                enabled = enabled,
                onClick = { onSelect(sex.takeUnless { it == selected }) },
                label = { Text(if (sex == SightingSex.PAIR) "♂︎♀︎ Pair" else "${sex.symbol} ${sex.label}") },
            )
        }
    }
}
