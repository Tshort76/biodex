package dev.tlong.biodex.ui.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import dev.tlong.biodex.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tlong.biodex.domain.Region
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
internal fun GridAppBar(
    regionLabel: String,
    regions: List<Region>,
    activeRegionId: String,
    onRegion: (String) -> Unit,
    onOpenStats: () -> Unit,
    onAddPhoto: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (regionLabel.isNotEmpty()) RegionPicker(regionLabel, regions, activeRegionId, onRegion)
        }
        Row {
            IconButton(onClick = onOpenStats) {
                Icon(
                    painterResource(R.drawable.ic_grid_stats),
                    contentDescription = "Stats",
                    tint = DexTheme.colors.muted,
                )
            }
            IconButton(onClick = onAddPhoto) {
                Icon(
                    painterResource(R.drawable.ic_grid_add),
                    contentDescription = "Add photo",
                    tint = DexTheme.colors.accent,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painterResource(R.drawable.ic_grid_settings),
                    contentDescription = "Settings",
                    tint = DexTheme.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun RegionPicker(
    label: String,
    regions: List<Region>,
    activeRegionId: String,
    onRegion: (String) -> Unit,
) {
    val colors = DexTheme.colors
    val canSwitch = regions.size > 1
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.widthIn(max = 232.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(
                    if (canSwitch) Modifier.clickable(role = Role.Button, onClickLabel = "Change region") {
                        expanded = true
                    } else Modifier,
                )
                .padding(vertical = 3.dp)
                .background(colors.accentSoft, shape)
                .heightIn(min = 42.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_grid_globe),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = colors.accent,
            )
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (canSwitch) {
                Icon(
                    painterResource(R.drawable.ic_back_chevron),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp).rotate(if (expanded) 90f else -90f),
                    tint = colors.accent,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.card,
        ) {
            regions.forEach { region ->
                val isSelected = region.id == activeRegionId
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = isSelected },
                    text = {
                        Text(
                            text = region.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) colors.accent else colors.fg,
                        )
                    },
                    trailingIcon = { if (isSelected) Text("✓", color = colors.accent) },
                    onClick = {
                        expanded = false
                        onRegion(region.id)
                    },
                )
            }
        }
    }
}
