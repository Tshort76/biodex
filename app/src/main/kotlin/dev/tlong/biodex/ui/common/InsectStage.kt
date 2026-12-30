package dev.tlong.biodex.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
internal fun InsectStageBadges(recorded: Set<InsectStage>) {
    SightingBadges(recorded, { it.label }) { stage, badge ->
        val icon = when (stage) {
            InsectStage.LARVA -> R.drawable.ic_insect_larva
            InsectStage.ADULT -> R.drawable.ic_insect_adult
        }
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = badge.size(16.dp),
            tint = Color.White,
        )
    }
}

@Composable
internal fun InsectStagePicker(
    selected: InsectStage?,
    onSelect: (InsectStage?) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Stage", style = MaterialTheme.typography.labelMedium, color = DexTheme.colors.muted)
        InsectStage.entries.forEach { stage ->
            FilterChip(
                selected = selected == stage,
                onClick = { onSelect(stage.takeUnless { it == selected }) },
                label = { Text(stage.label) },
                enabled = enabled,
            )
        }
    }
}
