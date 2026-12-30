package dev.tlong.biodex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.ui.theme.DexTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun Sparkle(
    modifier: Modifier = Modifier,
    description: String? = "Shiny",
    filled: Boolean = true,
) {
    val colors = DexTheme.colors
    Icon(
        painterResource(if (filled) R.drawable.ic_shiny else R.drawable.ic_shiny_outline),
        contentDescription = description,
        modifier = modifier.size(20.dp),
        tint = if (filled) colors.warn else colors.muted,
    )
}

@Composable
internal fun ShinyToggle(id: String, shiny: Boolean, onChange: (Boolean) -> Unit) {
    val colors = DexTheme.colors
    val shape = RoundedCornerShape(12.dp)
    var requested by remember(id) { mutableStateOf(false) }
    var glow by remember(id) { mutableFloatStateOf(0f) }
    LaunchedEffect(id, shiny) {
        glow = 0f
        if (!shiny || !requested) return@LaunchedEffect
        requested = false
        // Like the reveal, use elapsed frame time even when system animations are disabled.
        val start = withFrameNanos { it }
        while (true) {
            val elapsed = withFrameNanos { it } - start
            if (elapsed >= 560_000_000L) break
            glow = sin(PI * elapsed / 560_000_000.0).toFloat()
        }
        glow = 0f
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .toggleable(value = shiny, role = Role.Switch) { marked ->
                requested = marked
                onChange(marked)
            }
            .semantics { contentDescription = "Shiny" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 38.dp)
                .background(if (shiny) colors.warnSoft else colors.bg, shape)
                .border(1.dp, if (shiny) colors.warn else colors.faint, shape),
            contentAlignment = Alignment.Center,
        ) {
            Sparkle(
                modifier = Modifier.graphicsLayer {
                    scaleX = 1f + glow * 0.5f
                    scaleY = scaleX
                    rotationZ = glow * 18f
                },
                description = null,
                filled = shiny,
            )
        }
    }
}
