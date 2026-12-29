package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.activity.compose.BackHandler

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.AppState
import app.yal.fit.data.Sex
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.domain.Science
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.WeightChart
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.ThreeDExercise
import app.yal.fit.ui.theme.Palette
import kotlin.math.roundToInt

@Composable
fun ExerciseScreen(
    state: AppState,
    exerciseId: String,
    onClose: () -> Unit,
    onCalibrate: (String) -> Unit = {},
    onOpenExercise: (String) -> Unit = {},
) {
    val strings = state.strings
    val library = state.library ?: return
    val info = library.find(exerciseId) ?: return
    // System back must land where the Close button lands (the session when
    // opened mid-workout), not dump the user Home via the shell handler.
    BackHandler { onClose() }

    var playing by remember(exerciseId) { mutableStateOf(true) }
    var speed by remember(exerciseId) { mutableFloatStateOf(1f) }
    var muscle by remember(exerciseId) { mutableIntStateOf(0) }
    var mistakeId by remember(exerciseId) { mutableStateOf<String?>(null) }
    var wrong by remember(exerciseId) { mutableStateOf(true) }
    var frame by remember(exerciseId) { mutableIntStateOf(0) }
    var seekTo by remember(exerciseId) { mutableStateOf<Int?>(null) }
    var body by remember(exerciseId) { mutableStateOf(state.data.bodyModel) }
    // The player reports every rendered frame. Copying that into Compose state
    // sixty times a second would recompose the page for nothing, so the frames
    // land in a plain counter and the slider reads it a few times a second.
    val liveFrame = remember(exerciseId) { java.util.concurrent.atomic.AtomicInteger(0) }
    // Keyed on the counter too: switching exercise mid-play must restart
    // the ticker against the new exercise's counter, not the old one's.
    LaunchedEffect(playing, liveFrame) {
        while (playing) {
            frame = liveFrame.get()
            kotlinx.coroutines.delay(120)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(420.dp)) {
            ThreeDExercise(
                info = info,
                state = state,
                sex = body,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                playing = playing,
                speed = speed,
                muscle = muscle,
                mistakeId = mistakeId,
                wrong = wrong,
                frame = seekTo,
                onFrame = { value ->
                    liveFrame.set(value)
                    if (!playing) frame = value
                },
                overlay = {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        RoundIconButton(Icons.Rounded.Close, label = strings.close, onClick = onClose)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundIconButton(
                                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                label = if (playing) strings.pause else strings.play,
                                onClick = { playing = !playing },
                            )
                            RoundIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                label = strings.speedLabel,
                                selected = speed < 1f,
                                onClick = {
                                    speed = if (speed < 1f) 1f else 0.5f
                                    playing = true
                                },
                            )
                        }
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Tag(strings.threeD, Palette.mint)
                            Tag(strings.patternName(info.pattern), Palette.azure)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            strings.rotateHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.textQuiet,
                        )
                    }
                },
            )
        }

        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(info.name.of(strings.lang), style = MaterialTheme.typography.headlineMedium, color = Palette.text)
                    Text(
                        strings.tempoTitle + ": " + info.tempo.of(strings.lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.textQuiet,
                    )
                    Text(
                        "${strings.levelName(info.level)} · ${strings.kindName(info.kind)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.textQuiet,
                    )
                }
                val isFavorite = info.id in state.data.favoriteExerciseIds
                RoundIconButton(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    label = if (isFavorite) strings.exerciseFavoriteRemove else strings.exerciseFavoriteAdd,
                    selected = isFavorite,
                    onClick = { state.toggleFavoriteExercise(info.id) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (sex in listOf(Sex.MALE, Sex.FEMALE)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (body == sex) Palette.azure.copy(alpha = 0.20f) else Palette.fillFaint)
                                .border(1.dp, if (body == sex) Palette.azure.copy(alpha = 0.55f) else Palette.strokeSoft, RoundedCornerShape(50))
                                .clickable { body = sex }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                strings.bodyLabel(sex),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (body == sex) Palette.azure else Palette.textSoft,
                            )
                        }
                    }
                }
            }

            // --- frame scrubber
            Column {
                Slider(
                    value = frame.toFloat(),
                    onValueChange = {
                        playing = false
                        seekTo = it.roundToInt()
                    },
                    valueRange = 0f..(info.frames - 1).coerceAtLeast(1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Palette.mint,
                        activeTrackColor = Palette.mint.copy(alpha = 0.8f),
                        inactiveTrackColor = Palette.strokeSoft,
                    ),
                )
                Text(
                    strings.speedLabel + ": " + (if (speed < 1f) strings.n(speed, 1) else strings.n(1)) + "×",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            }

            // --- muscles
            if (info.muscles.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                SectionTitle(strings.musclesTitle)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    info.muscles.forEachIndexed { index, muscleShare ->
                        val selected = muscle == index + 1
                        val name = library.muscleName(muscleShare.name, strings.lang)
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Palette.mint.copy(alpha = 0.18f) else Palette.fillFaint)
                                .border(1.dp, if (selected) Palette.mint.copy(alpha = 0.55f) else Palette.strokeSoft, RoundedCornerShape(50))
                                .clickable { muscle = if (selected) 0 else index + 1 }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Palette.mint else Palette.textSoft,
                            )
                        }
                    }
                }
                Text(strings.muscleTapHint, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
            }

            // --- mistakes
            if (info.mistakes.isNotEmpty()) {
                GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                    SectionTitle(strings.formCompare)
                    Spacer(Modifier.height(6.dp))
                    Quiet(strings.mistakeHint)
                    Spacer(Modifier.height(12.dp))
                    info.mistakes.forEach { mistake ->
                        val active = mistakeId == mistake.id
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) Palette.coral.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    if (!active) {
                                        mistakeId = mistake.id
                                        wrong = true
                                    } else if (wrong) {
                                        wrong = false
                                    } else {
                                        mistakeId = null
                                    }
                                    playing = true
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (active) (if (wrong) Palette.coral else Palette.mint) else Palette.textQuiet),
                            )
                            Text(
                                mistake.label.of(strings.lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) Palette.text else Palette.textSoft,
                                modifier = Modifier.weight(1f),
                            )
                            if (active) {
                                Text(
                                    if (wrong) strings.showMistake else strings.goodForm,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (wrong) Palette.coral else Palette.mint,
                                )
                            }
                        }
                    }
                }
            }

            // --- cues
            GlassCard {
                SectionTitle(strings.cuesTitle)
                Spacer(Modifier.height(10.dp))
                info.cues.of(strings.lang).forEach { cue ->
                    Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape).background(Palette.mint))
                        Text(cue, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
                    }
                }
                Spacer(Modifier.height(12.dp))
                HairLine()
                Spacer(Modifier.height(12.dp))
                Row {
                    Column(Modifier.weight(1f)) {
                        Label(strings.tempoTitle)
                        Text(info.tempo.of(strings.lang), style = MaterialTheme.typography.bodyMedium, color = Palette.text)
                    }
                    Column(Modifier.weight(1f)) {
                        Label(strings.nextStepTitle)
                        val nextInfo = info.next?.let { library.find(it) }
                        Text(
                            nextInfo?.name?.of(strings.lang) ?: strings.noNextStep,
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.textSoft,
                            modifier = nextInfo?.let { Modifier.clickable { onOpenExercise(it.id) } } ?: Modifier,
                        )
                    }
                }
            }


            // --- logged progression & records (Phase 6): the chart reads
            // the same logs the planner learns from; nothing here is stored.
            val progression = Science.exerciseProgression(state.data.workouts, info.id)
            if (progression.size >= 2) {
                GlassCard {
                    SectionTitle(strings.progressionTitle)
                    Spacer(Modifier.height(10.dp))
                    val weighted = progression.any { it.bestE1rmKg > 0f }
                    WeightChart(
                        points = if (weighted) {
                            progression.map { it.bestE1rmKg }
                        } else {
                            progression.map { it.totalReps.toFloat() }
                        },
                        labels = listOf(
                            strings.date(progression.first().dateIso),
                            strings.date(progression.last().dateIso),
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!weighted) {
                        Quiet(strings.progressionRepsBody)
                    } else {
                        Science.personalRecords(state.data.workouts, info.id)?.let { records ->
                            Quiet(strings.prHeaviestBody(records.heaviestKg, records.heaviestDateIso))
                            Spacer(Modifier.height(4.dp))
                            Quiet(strings.prE1rmBody(records.bestE1rmKg, records.bestE1rmDateIso))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // --- similar exercises (Phase 7): same movement pattern,
            // favorites first, then the same level; tapping opens that page.
            val favoriteIds = state.data.favoriteExerciseIds.toSet()
            val similar = remember(info.id, favoriteIds) {
                library.all
                    .filter { it.id != info.id && it.pattern == info.pattern }
                    .sortedWith(
                        compareByDescending<ExerciseInfo> { it.id in favoriteIds }
                            .thenBy { it.level != info.level },
                    )
                    .take(6)
            }
            if (similar.isNotEmpty()) {
                GlassCard {
                    SectionTitle(strings.similarTitle)
                    Spacer(Modifier.height(10.dp))
                    similar.forEach { other ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenExercise(other.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                other.name.of(strings.lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.text,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                strings.levelName(other.level),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.textQuiet,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // --- permanent preferences: never program / always substitute.
            // Stored on the profile and applied by the planner on rebuild;
            // logged history itself is never touched.
            val profile = state.data.profile
            if (profile != null) {
                val excluded = info.id in profile.excludedExerciseIds
                val substituteId = profile.exerciseSubstitutes[info.id]
                val candidates = remember(info.id, profile) {
                    Science.swapCandidates(
                        info, library.all, profile,
                        alreadyInSession = emptySet(),
                        historyIds = state.data.workouts.flatMap { it.sets }.map { it.exerciseId }.toSet(),
                    )
                }
                GlassCard {
                    SectionTitle(strings.exercisePrefsTitle)
                    Spacer(Modifier.height(6.dp))
                    Quiet(strings.exercisePrefsBody)
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        if (excluded) strings.exerciseRestoreLabel else strings.exerciseExcludeLabel,
                        modifier = Modifier.fillMaxWidth(),
                    ) { state.setExerciseExcluded(info.id, !excluded) }
                    if (substituteId != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            strings.exerciseSubstituteCurrent(
                                library.find(substituteId)?.name?.of(strings.lang) ?: substituteId,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.text,
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            strings.exerciseSubstituteClear,
                            modifier = Modifier.fillMaxWidth(),
                        ) { state.setExerciseSubstitute(info.id, null) }
                    } else if (candidates.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Label(strings.exerciseSubstituteLabel)
                        Spacer(Modifier.height(8.dp))
                        candidates.forEach { candidate ->
                            SecondaryButton(
                                candidate.name.of(strings.lang),
                                modifier = Modifier.fillMaxWidth(),
                            ) { state.setExerciseSubstitute(info.id, candidate.id) }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }

            SecondaryButton(
                strings.calibrateStart,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.PlayArrow,
            ) { onCalibrate(info.id) }

            if (info.safety.isNotEmpty()) {
                NoteBox(
                    info.safety.joinToString(" · ") { strings.limitationName(it) },
                    accent = Palette.amber,
                )
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
