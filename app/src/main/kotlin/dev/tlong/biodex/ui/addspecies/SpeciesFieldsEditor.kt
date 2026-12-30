package dev.tlong.biodex.ui.addspecies

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tlong.biodex.domain.Ecosystem
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.SpeciesField
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.common.SectionHeader
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
internal fun EditableSectionHeader(label: String, edited: Boolean, action: Pair<String, () -> Unit>?) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        SectionHeader(label, Modifier.weight(1f))
        if (edited) {
            Text(
                text = "your edit",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
            )
        }
        action?.let { (text, onClick) ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
                modifier = Modifier.clickable(onClick = onClick),
            )
        }
    }
}

@Composable
internal fun FieldEditor(value: String, placeholder: String, onValueChange: (String) -> Unit) {
    val colors = DexTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .border(1.dp, colors.rule, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.faint,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.fg),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Offer the current group’s classes and a direct choice for Cacti, its own single-class group.
 */
@Composable
internal fun KindSection(
    state: ConfirmSpeciesUiState.Card,
    onToggleKingdom: () -> Unit,
    onSelectTaxClass: (TaxClass) -> Unit,
) {
    val colors = DexTheme.colors
    EditableSectionHeader(
        label = if (state.isFungus) "Growth form · your pick" else "Kingdom and class",
        edited = state.isEdited(SpeciesField.TAX_CLASS) || state.isEdited(SpeciesField.KINGDOM),
        action = (if (state.fields.taxClass == TaxClass.CACTUS) "animal?" else if (state.isFungus) "not a fungus?" else "a fungus?") to onToggleKingdom,
    )
    if (state.isFungus) {
        Text(
            text = "GBIF names the species; how it grows is a judgment call it cannot make, so " +
                "this one is yours.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint,
        )
    }
    TaxClassPicker(
        offered = (state.offeredClasses + TaxClass.CACTUS).distinct(),
        selected = state.fields.taxClass,
        onSelect = onSelectTaxClass,
    )
}

@Composable
internal fun TaxClassPicker(
    offered: List<TaxClass>,
    selected: TaxClass,
    onSelect: (TaxClass) -> Unit,
) {
    val colors = DexTheme.colors
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        offered.forEach { taxClass ->
            val on = taxClass == selected
            Text(
                text = if (taxClass == TaxClass.CACTUS) "Cacti" else taxClass.wireName.replace('_', ' '),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = if (on) colors.accent else colors.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) colors.accentSoft else colors.card)
                    .border(
                        width = 1.dp,
                        color = if (on) colors.accent else colors.rule,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable { onSelect(taxClass) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
internal fun EcosystemChips(
    ecosystems: List<Ecosystem>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    val colors = DexTheme.colors
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ecosystems.forEach { ecosystem ->
            val on = ecosystem.id in selected
            Text(
                text = if (on) "${ecosystem.name} ✓" else ecosystem.name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = if (on) colors.accent else colors.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) colors.accentSoft else colors.card)
                    .border(
                        width = 1.dp,
                        color = if (on) colors.accent else colors.rule,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable { onToggle(ecosystem.id) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
