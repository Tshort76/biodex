package dev.tlong.biodex.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.catalogue.mergeDuplicate
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.ui.identify.rankedMatches
import kotlinx.coroutines.launch

@Composable
internal fun MergeDuplicateDialog(source: SpeciesSummary, onDismiss: () -> Unit, onMerged: () -> Unit) {
    val container = LocalContext.current.appContainer
    val rows by container.dexRepository.speciesSummaries().collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf(source.scientificName ?: source.commonName) }
    var choice by remember { mutableStateOf<SpeciesSummary?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val target = choice
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Merge “${source.commonName}”?") },
        text = {
            Column {
                if (target == null) {
                    OutlinedTextField(query, { query = it }, label = { Text("Find catalogue species") })
                    val matches = remember(rows, query) {
                        rankedMatches(rows.filter {
                            it.source == SpeciesSource.CURATED && it.kingdom == source.kingdom
                        }, query)
                    }
                    if (matches.isEmpty()) Text("Try another name or switch to All regions.")
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(matches, key = { it.id }) { row ->
                            TextButton(onClick = { choice = row }) {
                                Text(listOfNotNull(row.commonName, row.scientificName).joinToString(" · "))
                            }
                        }
                    }
                } else {
                    Text("Move all sightings and photos to ${target.commonName} (${target.scientificName.orEmpty()}) " +
                        "and delete the custom card and its species details? This cannot be undone.")
                }
                if (failed) Text("Couldn’t merge these cards. Check both entries and try again.")
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = { onDismiss() }) { Text("Cancel") } },
        confirmButton = {
            if (target != null) TextButton(enabled = !saving, onClick = {
                saving = true
                scope.launch {
                    val merged = try {
                        mergeDuplicate(container.database, source.id, target.id)
                    } catch (_: android.database.SQLException) {
                        false
                    }
                    saving = false
                    if (merged) {
                        if (target.sexTrackingOverride == null) {
                            source.sexTrackingOverride?.let { container.settings.trackSex(target.id, it) }
                        }
                        onDismiss()
                        onMerged()
                    } else failed = true
                }
            }) { Text("Merge") }
        },
    )
}
