package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.data.Kind
import app.yal.fit.data.LibraryFilter
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.theme.Palette

/**
 * Exercise library browser (Phase 7): search by Persian or English name,
 * filter by kind and muscle, restrict to favorites or to what the person's
 * equipment allows, and open any exercise for its animated detail page.
 * Rows also carry the favorite star. All filtering is the pure
 * [app.yal.fit.data.Library.filter]; this screen only holds the query.
 */
@Composable
fun LibraryScreen(
    state: AppState,
    onOpenExercise: (String) -> Unit,
) {
    val strings = state.strings
    val library = state.library ?: return
    val profile = state.data.profile
    val favorites = remember(state.data.favoriteExerciseIds) { state.data.favoriteExerciseIds.toSet() }

    var query by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf<Kind?>(null) }
    var muscle by remember { mutableStateOf<String?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var availableOnly by remember { mutableStateOf(false) }
    var muscleMenuOpen by remember { mutableStateOf(false) }

    val filter = LibraryFilter(
        query = query,
        kind = kind,
        muscle = muscle,
        favoritesOnly = favoritesOnly,
        availableOnly = availableOnly,
    )
    val results = remember(filter, profile, favorites, library) {
        library.filter(filter, profile, favorites)
    }
    val muscleNames = remember(library) {
        library.all.flatMap { info -> info.muscles.map { it.name } }.distinct().sorted()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle(strings.libraryTitle)

        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
            cursorBrush = SolidColor(Palette.mint),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Palette.fillSoft)
                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        strings.librarySearchHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.textQuiet,
                    )
                }
                inner()
            },
        )

        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(strings.allLabel, kind == null) { kind = null }
            Kind.entries.forEach { option ->
                FilterChip(strings.kindName(option), kind == option) {
                    kind = if (kind == option) null else option
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                FilterChip(
                    label = muscle?.let { library.muscleName(it, strings.lang) }
                        ?: strings.libraryAllMuscles(),
                    selected = muscle != null,
                ) { muscleMenuOpen = true }
                DropdownMenu(
                    expanded = muscleMenuOpen,
                    onDismissRequest = { muscleMenuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.libraryAllMuscles()) },
                        onClick = {
                            muscle = null
                            muscleMenuOpen = false
                        },
                    )
                    muscleNames.forEach { name ->
                        DropdownMenuItem(
                            text = { Text(library.muscleName(name, strings.lang)) },
                            onClick = {
                                muscle = name
                                muscleMenuOpen = false
                            },
                        )
                    }
                }
            }
            FilterChip(strings.libraryFavorites, favoritesOnly) { favoritesOnly = !favoritesOnly }
            FilterChip(strings.libraryMyEquipment, availableOnly) { availableOnly = !availableOnly }
        }

        Quiet(strings.n(results.size))

        if (results.isEmpty()) {
            Quiet(strings.libraryNoResults)
        } else {
            results.forEach { info ->
                val isFavorite = info.id in favorites
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Palette.fillFaint)
                        .border(1.dp, Palette.strokeSoft, RoundedCornerShape(16.dp))
                        .clickable { onOpenExercise(info.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            info.name.of(strings.lang),
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.text,
                        )
                        Text(
                            "${strings.kindName(info.kind)} · ${strings.levelName(info.level)} · " +
                                library.muscleName(info.primaryMuscle, strings.lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.textQuiet,
                        )
                    }
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (isFavorite) {
                            strings.exerciseFavoriteRemove
                        } else {
                            strings.exerciseFavoriteAdd
                        },
                        tint = if (isFavorite) Palette.mint else Palette.textQuiet,
                        modifier = Modifier
                            .size(26.dp)
                            .clickable { state.toggleFavoriteExercise(info.id) }
                            .padding(2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Palette.azure.copy(alpha = 0.20f) else Palette.fillFaint)
            .border(
                1.dp,
                if (selected) Palette.azure.copy(alpha = 0.55f) else Palette.strokeSoft,
                RoundedCornerShape(50),
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.azure else Palette.textSoft,
        )
    }
}
