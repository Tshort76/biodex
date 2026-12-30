package dev.tlong.biodex.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
fun DexBackBar(onBack: () -> Unit, title: String? = null) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (title != null) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = 48.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                color = DexTheme.colors.fg,
            )
        }
        DexBackButton(onBack = onBack, modifier = Modifier.align(Alignment.CenterStart))
    }
}

@Composable
fun DexBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier.size(48.dp)) {
        DexBackChevron(contentDescription = "Back", color = DexTheme.colors.fg)
    }
}

@Composable
fun DexBackTextButton(label: String, onBack: () -> Unit, color: Color = DexTheme.colors.accent) {
    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
        DexBackChevron(contentDescription = null, color = color)
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, color = color)
    }
}

@Composable
private fun DexBackChevron(contentDescription: String?, color: Color) {
    Icon(
        painter = painterResource(R.drawable.ic_back_chevron),
        contentDescription = contentDescription,
        modifier = Modifier.size(24.dp),
        tint = color,
    )
}
