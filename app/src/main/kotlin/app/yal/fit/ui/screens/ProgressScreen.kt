package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.pm.PackageManager
import app.yal.fit.AppState
import app.yal.fit.data.VolumeRow
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.domain.FoodHit
import app.yal.fit.domain.FoodSearch
import app.yal.fit.i18n.Strings
import app.yal.fit.ui.components.BarcodeScannerView
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.LegendDot
import app.yal.fit.ui.components.NumericField
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.StatTile
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.VolumeBar
import app.yal.fit.ui.components.WeeklyBars
import app.yal.fit.ui.components.WeightChart
import app.yal.fit.ui.theme.Palette
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(state: AppState) {
    val strings = state.strings
    val program = state.data.program ?: return
    val profile = state.data.profile ?: return
    val today = Schedule.today()
    val weights = state.data.weights.sortedBy { it.dateIso }
    val workouts = state.data.workouts.sortedBy { it.dateIso }

    // Adherence over scheduled occurrences, with deliberately skipped
    // sessions excused: a skip is a decision the app offered, not a failure
    // to count against the person forever.
    val scheduledCount = Schedule.scheduledOccurrences(program, today)
    val excused = minOf(state.data.skippedSessions.size, scheduledCount)
    val expected = (scheduledCount - excused).coerceAtLeast(1)
    val adherence = ((workouts.size.toFloat() / expected) * 100f).roundToInt().coerceIn(0, 100)

    val change = if (weights.size >= 2) weights.last().kg - weights.first().kg else 0f
    val trend = Science.trendWeights(weights)
    val trendNow = trend.lastOrNull()?.second
    val trendWeek = Science.trendChangePerWeek(weights)
    val trendByDate = trend.associate { it.first to it.second }
    val trendAtEntries = weights.map { trendByDate[it.dateIso] ?: it.kg }
    val adjustment = Science.suggestedCalorieAdjustment(profile, weights)
    val adaptiveExpenditure = Science.adaptiveExpenditure(profile, weights, state.data.foodEntries, today)
    val todayIso = Schedule.iso(today)
    val todayFood = state.data.foodEntries.filter { it.dateIso == todayIso }
    val todayKcal = todayFood.sumOf { it.kcal }
    val todayProtein = todayFood.sumOf { it.proteinG }
    val nutritionSummary = Science.nutritionSummary(profile, state.data.foodEntries, weights, today)
    val cardioWeekMinutes = Science.cardioMinutesInWindow(state.data.cardioEntries, today, windowDays = 7)
    var cardioImportNote by remember { mutableStateOf<Int?>(null) }
    var editingLogId by remember { mutableStateOf<String?>(null) }
    val editingLog = editingLogId?.let { id -> state.data.workouts.firstOrNull { it.id == id } }
    val library = state.library
    val trainingLoad = Science.trainingLoad(workouts, today)
    val e1rms = workouts.flatMap { it.sets }
        .groupBy { it.exerciseId }
        .mapValues { (_, sets) -> Science.bestE1RM(sets) }
        .filterValues { it > 0f }
        .entries.sortedByDescending { it.value }.take(5)

    val weeks = (7 downTo 0).map { Schedule.weekStart(today).minusWeeks(it.toLong()) }
    val weeklySets = weeks.map { ws ->
        val end = ws.plusDays(6)
        workouts.filter { log ->
            val date = Schedule.parse(log.dateIso)
            date != null && !date.isBefore(ws) && !date.isAfter(end)
        }.sumOf { it.sets.size }
    }
    val weekLabels = weeks.map { ws -> strings.n(Schedule.weekNumber(program, ws.plusDays(3))) }

    // Actual per-muscle volume: the same direct/indirect accounting the
    // planner uses for the plan chart, applied to logged sets over a
    // rolling four-week window (see Science.rollingMuscleVolume).
    val volumeLandmarks = Science.landmarks(profile.experience)
    val actualVolume = library?.let { lib ->
        Science.rollingMuscleVolume(workouts, { id -> lib.find(id) }, profile.experience, today)
    } ?: emptyList()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(strings.progressTitle, style = MaterialTheme.typography.headlineLarge, color = Palette.text)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(strings.adherence, percentText(strings, adherence), Modifier.weight(1f), Palette.mint)
            StatTile(strings.streakLabel, strings.streakWeeks(Schedule.streak(workouts, today)), Modifier.weight(1f), Palette.amber)
            StatTile(strings.totalSets, strings.n(workouts.sumOf { it.sets.size }), Modifier.weight(1f), Palette.azure)
        }

        // --- weight
        GlassCard {
            SectionTitle(strings.weightChartTitle)
            Spacer(Modifier.height(10.dp))
            if (weights.size >= 1) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        strings.kg(weights.last().kg),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.mint,
                    )
                    if (weights.size >= 2) {
                        Tag(
                            (if (change >= 0f) "+" else "−") + strings.n(kotlin.math.abs(change), 1) + " " + strings.kgLabel,
                            if (change <= 0f) Palette.mint else Palette.amber,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                WeightChart(
                    points = weights.map { it.kg },
                    trend = trendAtEntries,
                    labels = listOf(strings.date(weights.first().dateIso), strings.date(weights.last().dateIso)),
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot(Palette.mint, strings.changeSinceStart)
                    if (weights.size >= 2) LegendDot(Palette.azure, strings.trendWeightLabel)
                }
                if (trendNow != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            strings.trendWeightLabel + ": " + strings.kg(trendNow),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.azure,
                        )
                        if (trendWeek != null) {
                            Text(
                                (if (trendWeek >= 0f) "+" else "−") + strings.n(kotlin.math.abs(trendWeek), 1) + " " + strings.kgLabel + "/wk",
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.textQuiet,
                            )
                        }
                    }
                }
                if (adjustment != 0 || adaptiveExpenditure != null) {
                    Spacer(Modifier.height(6.dp))
                    Quiet(strings.adaptiveNote)
                }
            } else {
                Quiet(strings.noWeightYet)
            }
            Spacer(Modifier.height(14.dp))
            WeightLogger(
                state = state,
                initial = weights.lastOrNull()?.kg ?: profile.weightKg,
            )
        }

        // --- food (today)
        GlassCard {
            SectionTitle(strings.foodTodayTitle)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.n(todayKcal) + " " + strings.kcalLabel,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Palette.amber,
                )
                Tag(strings.proteinShort + " " + strings.n(todayProtein) + " g", Palette.mint)
            }
            Spacer(Modifier.height(10.dp))
            if (todayFood.isNotEmpty()) {
                todayFood.forEach { food ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, style = MaterialTheme.typography.bodyMedium, color = Palette.text)
                            Text(
                                strings.n(food.kcal) + " " + strings.kcalLabel + " · " + strings.n(food.proteinG) + "g",
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.textQuiet,
                            )
                        }
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Palette.strokeSoft)
                                .clickable { state.removeFood(food.id) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Remove, contentDescription = strings.remove, tint = Palette.textSoft, modifier = Modifier.size(15.dp)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            FoodLogger(state = state)
        }

        // --- logged nutrition vs targets (last 14 days, logged days only)
        nutritionSummary?.let { summary ->
            GlassCard {
                SectionTitle(strings.nutritionSummaryTitle)
                Spacer(Modifier.height(6.dp))
                Quiet(
                    strings.nutritionSummaryBody(
                        summary.daysLogged,
                        summary.averageCalories,
                        summary.averageProteinG,
                        summary.proteinTargetHitDays,
                        summary.calorieTargetHitDays,
                        summary.calorieTarget,
                        summary.proteinTargetG,
                    ),
                )
            }
        }

        // --- cardio adherence (Phase 5): logged minutes, last 7 days
        GlassCard {
            SectionTitle(strings.cardioWeekTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.cardioWeekBody(cardioWeekMinutes, program.cardio.weeklyMinutes))
            if (state.data.healthConnectEnabled) {
                Spacer(Modifier.height(10.dp))
                SecondaryButton(strings.cardioImportButton, modifier = Modifier.fillMaxWidth()) {
                    state.importCardioFromHealthConnect { days -> cardioImportNote = days }
                }
                cardioImportNote?.let { days ->
                    Spacer(Modifier.height(6.dp))
                    Quiet(strings.cardioImportedBody(days))
                }
            }
        }

        // --- e1RM (best estimated 1RM)
        if (e1rms.isNotEmpty()) {
            GlassCard {
                SectionTitle(strings.e1rmTitle)
                Spacer(Modifier.height(10.dp))
                e1rms.forEach { (exerciseId, e1) ->
                    val ex = library?.find(exerciseId)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                ex?.name?.of(state.data.lang) ?: exerciseId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.text,
                            )
                        }
                        if (Science.latestSessionIsRecord(workouts, exerciseId, today)) {
                            Tag(strings.prBadge, Palette.amber)
                        }
                        Text(strings.kg(e1), style = MaterialTheme.typography.labelMedium, color = Palette.azure)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Quiet(strings.e1rmNote)
            }
        }

        // --- volume
        GlassCard {
            SectionTitle(strings.weeklyVolume)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.chartSetsLegend)
            Spacer(Modifier.height(12.dp))
            if (weeklySets.any { it > 0 }) {
                WeeklyBars(values = weeklySets, labels = weekLabels)
                Spacer(Modifier.height(6.dp))
                Text(
                    strings.totalVolumeLabel + ": " + strings.n(weeklySets.sum()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            } else {
                Quiet(strings.weeklyVolumeEmpty)
            }
        }

        // --- actual per-muscle volume vs landmarks
        GlassCard {
            SectionTitle(strings.actualVolumeTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.actualVolumeBody)
            Spacer(Modifier.height(12.dp))
            if (actualVolume.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    actualVolume.take(8).forEach { volume ->
                        VolumeBar(
                            row = VolumeRow(
                                muscle = volume.muscle,
                                sets = volume.effectiveSetsPerWeek,
                                minRecommended = volumeLandmarks.minimum,
                                maxUseful = volumeLandmarks.maximum,
                                directSets = volume.directSetsPerWeek,
                                indirectSets = volume.indirectSetsPerWeek,
                            ),
                            name = library?.muscleName(volume.muscle, strings.lang) ?: volume.muscle,
                            strings = strings,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot(Palette.mint, strings.directSetsLabel)
                    LegendDot(Palette.azure, strings.indirectSetsLabel)
                }
            } else {
                Quiet(strings.weeklyVolumeEmpty)
            }
        }

        // --- training load (acute:chronic workload ratio)
        trainingLoad?.let { load ->
            GlassCard {
                SectionTitle(strings.loadTitle)
                Spacer(Modifier.height(6.dp))
                Quiet(strings.loadNote)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(strings.loadAcuteLabel, strings.n(load.acuteSets.roundToInt()), Modifier.weight(1f), Palette.azure)
                    StatTile(strings.loadChronicLabel, strings.n(load.chronicSets.roundToInt()), Modifier.weight(1f), Palette.lilac)
                    StatTile(strings.loadRatioLabel, strings.n(load.ratio, 1), Modifier.weight(1f), Palette.mint)
                }
                Spacer(Modifier.height(10.dp))
                val (bandText, bandColor) = when (load.band) {
                    Science.LoadBand.LOW -> strings.loadLow to Palette.azure
                    Science.LoadBand.SWEET_SPOT -> strings.loadSweet to Palette.mint
                    Science.LoadBand.CAUTION -> strings.loadCaution to Palette.amber
                    Science.LoadBand.SPIKE -> strings.loadSpike to Palette.coral
                }
                Text(bandText, style = MaterialTheme.typography.labelMedium, color = bandColor)
            }
        }

        // --- history
        GlassCard {
            SectionTitle(strings.historyTitle)
            Spacer(Modifier.height(10.dp))
            if (workouts.isEmpty()) {
                Quiet(strings.noHistory)
            } else {
                workouts.asReversed().take(12).forEach { log ->
                    val day = program.days.firstOrNull { it.index == log.dayIndex }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = strings.historyEditTitle) { editingLogId = log.id }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(7.dp).clip(CircleShape)
                                .background(if (log.partial) Palette.amber else Palette.mint),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                // Prefer the focus snapshotted at log time;
                                // the current programme is only a fallback
                                // for logs written before that field existed.
                                log.focus?.let { strings.focusName(it) }
                                    ?: day?.let { strings.focusName(it.focus) }
                                    ?: strings.todayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.text,
                            )
                            Text(
                                strings.date(log.dateIso) + " · " + strings.weekOf(log.week, program.weeks),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.textQuiet,
                            )
                        }
                        Text(
                            strings.sets(log.sets.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.textSoft,
                        )
                    }
                }
            }
        }

        editingLog?.let { log ->
            HistoryEditDialog(state = state, log = log, onClose = { editingLogId = null })
        }

        Quiet(strings.progressNote)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WeightLogger(state: AppState, initial: Float) {
    val strings = state.strings
    var value by remember(initial) { mutableFloatStateOf(initial) }
    var saved by remember { mutableStateOf(false) }
    Label(strings.weightTodayLabel)
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStep(Icons.Rounded.Remove) { value = (value - 0.5f).coerceAtLeast(30f); saved = false }
        // Typing the weight is faster than counting it in 0.5 kg steps.
        NumericField(
            value = value,
            min = 30f,
            max = 250f,
            decimals = 1,
            format = { v -> strings.n(v, if (v % 1f == 0f) 0 else 1) },
            onValue = { value = it; saved = false },
        )
        Text(strings.kgLabel, style = MaterialTheme.typography.labelMedium, color = Palette.textQuiet)
        Spacer(Modifier.weight(1f))
        MiniStep(Icons.Rounded.Add) { value = (value + 0.5f).coerceAtMost(250f); saved = false }
    }
    Spacer(Modifier.height(10.dp))
    PrimaryButton(
        if (saved) strings.saved else strings.logWeight,
        modifier = Modifier.fillMaxWidth(),
    ) {
        state.logWeight(value)
        saved = true
    }
}

@Composable
private fun MiniStep(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Palette.strokeSoft)
            .border(1.dp, Palette.strokeSoft, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(18.dp))
    }
}

fun percentText(strings: Strings, value: Int): String =
    strings.n(value) + if (strings.isRtl) "٪" else "%"

@Composable
private fun FoodLogger(state: AppState) {
    val strings = state.strings
    val todayIso = Schedule.iso(Schedule.today())
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableIntStateOf(0) }
    var protein by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<FoodHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    var searchedEmpty by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showScanner by remember { mutableStateOf(false) }
    var cameraDenied by remember { mutableStateOf(false) }
    var barcodeMissing by remember { mutableStateOf(false) }
    var scanFailed by remember { mutableStateOf(false) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraDenied = false
            showScanner = true
        } else {
            cameraDenied = true
        }
    }
    Label(strings.foodAddLabel)
    Spacer(Modifier.height(6.dp))
    BasicTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
        cursorBrush = SolidColor(Palette.mint),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.fillSoft)
            .border(1.dp, Palette.strokeSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        decorationBox = { inner -> if (name.isEmpty()) Text(strings.foodNameHint, style = MaterialTheme.typography.bodyMedium, color = Palette.textQuiet) else inner() },
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FoodNumber(strings, strings.kcalLabel, kcal, Modifier.weight(1f)) { kcal = it }
        FoodNumber(strings, strings.proteinShort + " g", protein, Modifier.weight(1f)) { protein = it }
        PrimaryButton(
            strings.add,
            modifier = Modifier.align(Alignment.CenterVertically).weight(0.8f),
            enabled = name.isNotBlank(),
        ) {
            state.logFood(name.trim(), kcal, protein, todayIso)
            name = ""
            kcal = 0
            protein = 0
        }
    }
    Spacer(Modifier.height(16.dp))
    SecondaryButton(strings.scanBarcodeButton, modifier = Modifier.fillMaxWidth()) {
        barcodeMissing = false
        scanFailed = false
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            showScanner = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    if (cameraDenied) {
        Spacer(Modifier.height(8.dp))
        Text(strings.cameraDenied, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
    }
    if (barcodeMissing) {
        Spacer(Modifier.height(8.dp))
        Quiet(strings.barcodeNotFound)
    }
    if (scanFailed) {
        Spacer(Modifier.height(8.dp))
        Text(strings.foodSearchError, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
    }
    Spacer(Modifier.height(16.dp))
    Label(strings.foodSearchLabel)
    Spacer(Modifier.height(4.dp))
    Quiet(strings.foodSearchNote)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
            cursorBrush = SolidColor(Palette.mint),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.fillSoft)
                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            decorationBox = { inner -> if (query.isEmpty()) Text(strings.foodSearchHint, style = MaterialTheme.typography.bodyMedium, color = Palette.textQuiet) else inner() },
        )
        SecondaryButton(
            strings.searchButton,
            modifier = Modifier.align(Alignment.CenterVertically).weight(0.55f),
            enabled = query.isNotBlank() && !searching,
        ) {
            searching = true
            searchFailed = false
            searchedEmpty = false
            scope.launch {
                val found = runCatching {
                    withContext(Dispatchers.IO) { FoodSearch.search(query.trim()) }
                }.getOrNull()
                searching = false
                if (found == null) {
                    searchFailed = true
                    hits = emptyList()
                } else {
                    hits = found
                    searchedEmpty = found.isEmpty()
                }
            }
        }
    }
    if (searchFailed) {
        Spacer(Modifier.height(8.dp))
        Text(strings.foodSearchError, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
    }
    if (searchedEmpty) {
        Spacer(Modifier.height(8.dp))
        Quiet(strings.foodSearchEmpty)
    }
    hits.forEach { hit ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable {
                    name = hit.name
                    kcal = hit.kcalPer100g
                    protein = hit.proteinPer100g
                    hits = emptyList()
                    query = ""
                }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(hit.name, style = MaterialTheme.typography.bodyMedium, color = Palette.text)
                Text(
                    strings.n(hit.kcalPer100g) + " " + strings.kcalLabel + " · " +
                        strings.n(hit.proteinPer100g) + "g " + strings.foodPer100g,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            }
        }
    }
    if (showScanner) {
        Dialog(
            onDismissRequest = { showScanner = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            BarcodeScannerView(
                hint = strings.scannerHint,
                closeLabel = strings.close,
                onCode = { code ->
                    showScanner = false
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) { FoodSearch.byBarcode(code) }
                        }
                        result.onSuccess { hit ->
                            if (hit != null) {
                                name = hit.name
                                kcal = hit.kcalPer100g
                                protein = hit.proteinPer100g
                            } else {
                                barcodeMissing = true
                            }
                        }.onFailure {
                            scanFailed = true
                        }
                    }
                },
                onClose = { showScanner = false },
            )
        }
    }
}

@Composable
private fun FoodNumber(strings: Strings, label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    BasicTextField(
        value = if (value == 0) "" else value.toString(),
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(5).toIntOrNull() ?: 0) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
        cursorBrush = SolidColor(Palette.mint),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.fillSoft)
            .border(1.dp, Palette.strokeSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        decorationBox = { inner -> if (value == 0) Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.textQuiet) else inner() },
    )
}

/**
 * History editing (Phase 6): tap a set to correct its reps/weight/effort or
 * delete it; delete the whole session with a two-tap confirm. The dialog
 * re-reads the log from state on every recomposition, so edits (and the
 * workout vanishing when its last set is deleted) close it naturally.
 */
@Composable
private fun HistoryEditDialog(state: AppState, log: WorkoutLog, onClose: () -> Unit) {
    val strings = state.strings
    val library = state.library
    var editingSet by remember(log.id) { mutableStateOf<Int?>(null) }
    var confirmDelete by remember(log.id) { mutableStateOf(false) }
    val editingEntry = editingSet?.let { position -> log.sets.getOrNull(position) }
    var editReps by remember(log.id, editingSet) { mutableIntStateOf(editingEntry?.reps ?: 1) }
    var editWeight by remember(log.id, editingSet) { mutableFloatStateOf(editingEntry?.weightKg ?: 0f) }
    // Effort stays null (unrecorded) unless the person actually sets it:
    // correcting only reps or weight must not invent an RIR value.
    var editRir by remember(log.id, editingSet) { mutableStateOf(editingEntry?.rir) }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Palette.deep,
        title = { Text(strings.historyEditTitle, color = Palette.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 420.dp)) {
                Text(
                    strings.date(log.dateIso) + " · " + strings.sets(log.sets.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.textQuiet,
                )
                Spacer(Modifier.height(10.dp))
                if (editingEntry != null) {
                    val position = editingSet!!
                    Label(strings.setEditTitle)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniStep(Icons.Rounded.Remove) { editReps = (editReps - 1).coerceAtLeast(1) }
                        Text(
                            strings.repsExact(editReps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.text,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStep(Icons.Rounded.Add) { editReps = (editReps + 1).coerceAtMost(200) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniStep(Icons.Rounded.Remove) { editWeight = (editWeight - 0.5f).coerceAtLeast(0f) }
                        Text(
                            strings.kg(editWeight),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.text,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStep(Icons.Rounded.Add) { editWeight = (editWeight + 0.5f).coerceAtMost(500f) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniStep(Icons.Rounded.Remove) { editRir = ((editRir ?: 2) - 1).coerceAtLeast(0) }
                        Text(
                            strings.setRirLabel + ": " + (editRir?.let { strings.n(it) } ?: "—"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.text,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStep(Icons.Rounded.Add) { editRir = ((editRir ?: 1) + 1).coerceAtMost(4) }
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(strings.save, modifier = Modifier.fillMaxWidth()) {
                        state.updateWorkoutSet(log.id, position, editReps, editWeight, editRir)
                        editingSet = null
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                state.removeWorkoutSet(log.id, position)
                                editingSet = null
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(strings.deleteSetLabel, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
                        }
                        TextButton(onClick = { editingSet = null }, modifier = Modifier.weight(1f)) {
                            Text(strings.back, style = MaterialTheme.typography.labelMedium, color = Palette.textSoft)
                        }
                    }
                } else {
                    log.sets.forEachIndexed { position, set ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { editingSet = position }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    library?.find(set.exerciseId)?.name?.of(strings.lang) ?: set.exerciseId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Palette.text,
                                )
                                Text(
                                    "${strings.n(set.setIndex)} · ${strings.repsExact(set.reps)} × ${strings.kg(set.weightKg)}" +
                                        (set.rir?.let { " · " + strings.rir(it) } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.textQuiet,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text(strings.close, color = Palette.textSoft)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (confirmDelete) {
                        state.removeWorkout(log.id)
                        onClose()
                    } else {
                        confirmDelete = true
                    }
                },
            ) {
                Text(
                    if (confirmDelete) strings.historyDeleteConfirm else strings.historyDeleteWorkout,
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.coral,
                )
            }
        },
    )
}
