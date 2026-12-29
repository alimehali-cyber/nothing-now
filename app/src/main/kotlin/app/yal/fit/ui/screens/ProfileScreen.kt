package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.yal.fit.data.ThemeMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Switch
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.BuildConfig
import app.yal.fit.data.Lang
import app.yal.fit.data.Sex
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.domain.effectiveTrainingDays
import app.yal.fit.ui.components.ScheduleEditor
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.StatTile
import app.yal.fit.ui.components.Tag
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.health.HealthConnectSync
import app.yal.fit.ui.theme.Palette
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    state: AppState,
    onEdit: () -> Unit,
    onMethod: () -> Unit,
) {
    val strings = state.strings
    val profile = state.data.profile ?: return
    // Experience goes stale: suggest the next level only after sustained,
    // recent logged training (see Science.suggestedExperience). Applying it
    // is the user's tap; updateProfile rebuilds with the same start date.
    val suggestedExperience = Science.suggestedExperience(profile.experience, state.data.workouts)
    val library = state.library
    var expanded by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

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
        Text(strings.profileTitle, style = MaterialTheme.typography.headlineLarge, color = Palette.text)

        // --- who
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Palette.mint.copy(alpha = 0.18f))
                        .border(1.dp, Palette.mint.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        profile.name.trim().take(1).ifBlank { strings.appName.take(1) },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.mint,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        profile.name.ifBlank { strings.profileTitle },
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.text,
                    )
                    Text(strings.profileSummary, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
                }
                Tag(strings.goalName(profile.goal), Palette.mint)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(strings.ageLabel, strings.n(profile.age), Modifier.weight(1f), Palette.azure)
                StatTile(strings.heightLabel, strings.n(profile.heightCm), Modifier.weight(1f), Palette.lilac)
                StatTile(strings.currentWeight, strings.kg(state.data.weights.lastOrNull()?.kg ?: profile.weightKg), Modifier.weight(1f), Palette.mint)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(strings.trainingTitle, strings.experienceName(profile.experience), Modifier.weight(1f), Palette.amber)
                StatTile(strings.daysLabel, strings.n(profile.daysPerWeek), Modifier.weight(1f), Palette.mint)
                StatTile(strings.minutesLabel, strings.n(profile.minutesPerSession), Modifier.weight(1f), Palette.azure)
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(strings.editProfile, modifier = Modifier.fillMaxWidth(), onClick = onEdit)
        }

        // --- experience self-update, suggested from logged history
        suggestedExperience?.let { suggested ->
            GlassCard {
                SectionTitle(strings.experienceSuggestionTitle)
                Spacer(Modifier.height(6.dp))
                Quiet(strings.experienceSuggestionBody(strings.experienceName(suggested)))
                Spacer(Modifier.height(14.dp))
                SecondaryButton(
                    strings.experienceSuggestionApply(strings.experienceName(suggested)),
                    modifier = Modifier.fillMaxWidth(),
                ) { state.updateProfile(profile.copy(experience = suggested)) }
            }
        }

        // --- permanent exercise preferences, manageable from here even
        // after an excluded exercise has left the plan entirely
        GlassCard {
            SectionTitle(strings.exercisePrefsTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.exercisePrefsBody)
            Spacer(Modifier.height(12.dp))
            if (profile.excludedExerciseIds.isEmpty() && profile.exerciseSubstitutes.isEmpty()) {
                Quiet(strings.exercisePrefsNone)
            } else {
                profile.excludedExerciseIds.forEach { exerciseId ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            library?.find(exerciseId)?.name?.of(strings.lang) ?: exerciseId,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.textSoft,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.setExerciseExcluded(exerciseId, false) }) {
                            Text(
                                strings.exerciseRestoreLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Palette.mint,
                            )
                        }
                    }
                }
                profile.exerciseSubstitutes.forEach { (fromId, toId) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (library?.find(fromId)?.name?.of(strings.lang) ?: fromId) +
                                " -> " +
                                (library?.find(toId)?.name?.of(strings.lang) ?: toId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.textSoft,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.setExerciseSubstitute(fromId, null) }) {
                            Text(
                                strings.exerciseSubstituteClear,
                                style = MaterialTheme.typography.labelMedium,
                                color = Palette.mint,
                            )
                        }
                    }
                }
            }
        }

        // --- the weekly schedule: chosen weekdays and start times
        GlassCard {
            SectionTitle(strings.scheduleTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.scheduleBody)
            Spacer(Modifier.height(14.dp))
            ScheduleEditor(strings, profile.effectiveTrainingDays(), profile.trainingTimeByDay) { chosen, times ->
                state.updateSchedule(chosen, times)
            }
        }

        RemindersCard(state)

        CoachInsightsCard(state)

        AppearanceCard(state)

        // --- language and body
        GlassCard {
            Label(strings.languageLabel)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segment(strings.lang == Lang.FA, "فارسی") { state.setLang(Lang.FA) }
                Segment(strings.lang == Lang.EN, "English") { state.setLang(Lang.EN) }
            }
            Spacer(Modifier.height(18.dp))
            HairLine()
            Spacer(Modifier.height(18.dp))
            Label(strings.bodyModelLabel)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segment(state.data.bodyModel == Sex.MALE, strings.bodyLabel(Sex.MALE)) { state.setBodyModel(Sex.MALE) }
                Segment(state.data.bodyModel == Sex.FEMALE, strings.bodyLabel(Sex.FEMALE)) { state.setBodyModel(Sex.FEMALE) }
            }
            Spacer(Modifier.height(8.dp))
            Quiet(strings.bodyModelNote)
        }

        // --- the method and the small print
        GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            RowRow(
                title = strings.methodTitle,
                onClick = onMethod,
            )
            Spacer(Modifier.height(12.dp))
            HairLine()
            Spacer(Modifier.height(12.dp))
            RowRow(
                title = strings.licensesTitle,
                onClick = { expanded = if (expanded == "licenses") null else "licenses" },
            )
            AnimatedVisibility(visible = expanded == "licenses") {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Quiet(strings.licensesBody)
                }
            }
            Spacer(Modifier.height(12.dp))
            HairLine()
            Spacer(Modifier.height(12.dp))
            RowRow(
                title = strings.disclaimerTitle,
                onClick = { expanded = if (expanded == "disclaimer") null else "disclaimer" },
            )
            AnimatedVisibility(visible = expanded == "disclaimer") {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Quiet(strings.disclaimerBody)
                }
            }
            Spacer(Modifier.height(12.dp))
            HairLine()
            Spacer(Modifier.height(12.dp))
            RowRow(
                title = strings.creditsTitle,
                onClick = { expanded = if (expanded == "credits") null else "credits" },
            )
            AnimatedVisibility(visible = expanded == "credits") {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Quiet(strings.creditsBody)
                }
            }
        }

        // --- backup (local copy/paste; nothing leaves the phone automatically)
        BackupCard(state)

        HealthConnectCard(state)

        NoteBox(strings.safetyBody, accent = Palette.azure)

        SecondaryButton(
            strings.resetData,
            modifier = Modifier.fillMaxWidth(),
        ) { confirmReset = true }

        Text(
            strings.versionLabel + " " + BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.labelSmall,
            color = Palette.textQuiet,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Palette.deep,
            titleContentColor = Palette.text,
            textContentColor = Palette.textSoft,
            title = { Text(strings.resetData) },
            text = { Text(strings.resetBody) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    state.resetEverything()
                }) { Text(strings.resetConfirm, color = Palette.coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(strings.cancel, color = Palette.textSoft) }
            },
        )
    }
}

@Composable
private fun BackupCard(state: AppState) {
    val strings = state.strings
    val clipboard = LocalClipboardManager.current
    var paste by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    // A valid backup waits here until the person confirms it replaces
    // everything on the phone; nothing is overwritten by just picking it.
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var fileSaved by remember { mutableStateOf(false) }
    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            // Only claim success when the bytes actually landed.
            fileSaved = runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("No output stream for backup file")
                out.use { it.write(state.exportJson().toByteArray()) }
            }.isSuccess
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text != null && state.isValidBackup(text)) {
                pendingRestore = text
                invalid = false
            } else {
                invalid = true
            }
        }
    }
    GlassCard {
        SectionTitle(strings.backupTitle)
        Spacer(Modifier.height(6.dp))
        Quiet(strings.backupBody)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            if (copied) strings.copiedLabel else strings.exportButton,
            modifier = Modifier.fillMaxWidth(),
        ) {
            clipboard.setText(AnnotatedString(state.exportJson()))
            copied = true
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(strings.exportFileButton, modifier = Modifier.fillMaxWidth()) {
            exportFileLauncher.launch("yal-backup-" + Schedule.iso(Schedule.today()) + ".json")
        }
        if (fileSaved) {
            Spacer(Modifier.height(8.dp))
            Quiet(strings.saved)
        }
        Spacer(Modifier.height(14.dp))
        HairLine()
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = paste,
            onValueChange = { paste = it; restored = false; invalid = false },
            minLines = 3,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = Palette.text),
            cursorBrush = SolidColor(Palette.mint),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.fillSoft)
                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(10.dp))
                .padding(12.dp),
            decorationBox = { inner ->
                if (paste.isEmpty()) {
                    Text(strings.importHint, style = MaterialTheme.typography.bodySmall, color = Palette.textQuiet)
                }
                inner()
            },
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(
            if (restored) strings.restoredLabel else strings.importButton,
            modifier = Modifier.fillMaxWidth(),
            enabled = paste.isNotBlank(),
        ) {
            if (state.isValidBackup(paste)) {
                pendingRestore = paste
                invalid = false
            } else {
                invalid = true
            }
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(strings.importFileButton, modifier = Modifier.fillMaxWidth()) {
            importFileLauncher.launch(arrayOf("application/json", "text/plain"))
        }
        if (invalid) {
            Spacer(Modifier.height(8.dp))
            Text(strings.invalidBackup, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
        }
    }

    pendingRestore?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = Palette.deep,
            titleContentColor = Palette.text,
            textContentColor = Palette.textSoft,
            title = { Text(strings.restoreReplaceTitle) },
            text = { Text(strings.restoreReplaceBody) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    restored = state.importJson(text)
                    invalid = !restored
                }) { Text(strings.importButton, color = Palette.coral) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(strings.cancel, color = Palette.textSoft)
                }
            },
        )
    }
}


/** Training-time reminder toggle (Phase 6); alarms are inexact by design. */
@Composable
private fun RemindersCard(state: AppState) {
    val strings = state.strings
    val context = LocalContext.current
    val enabled = state.data.remindersEnabled
    var denied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            denied = true
            // Nothing can be shown without the permission: don't leave
            // the toggle (and its alarms) claiming otherwise.
            state.setRemindersEnabled(false)
        }
    }
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings.remindersTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.text,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = enabled,
                onCheckedChange = { on ->
                    denied = false
                    state.setRemindersEnabled(on)
                    if (
                        on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(
                            context, Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Quiet(strings.remindersBody)
        if (denied) {
            Spacer(Modifier.height(8.dp))
            Text(
                strings.remindersDeniedNote,
                style = MaterialTheme.typography.labelMedium,
                color = Palette.coral,
            )
        }
    }
}

/** Visual theme picker: Midnight (dark) or Pretty (light). Presentation only. */
@Composable
private fun AppearanceCard(state: AppState) {
    val strings = state.strings
    val mode = state.data.themeMode
    GlassCard {
        Label(strings.themeTitle)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeChoice(
                modifier = Modifier.weight(1f),
                title = strings.themeDark,
                note = strings.themeDarkNote,
                selected = mode == ThemeMode.DARK,
                darkPreview = true,
                onClick = { state.setThemeMode(ThemeMode.DARK) },
            )
            ThemeChoice(
                modifier = Modifier.weight(1f),
                title = strings.themePretty,
                note = strings.themePrettyNote,
                selected = mode == ThemeMode.PRETTY,
                darkPreview = false,
                onClick = { state.setThemeMode(ThemeMode.PRETTY) },
            )
        }
    }
}

/** A theme card with its own literal swatches, so the preview is true in either mode. */
@Composable
private fun ThemeChoice(
    modifier: Modifier = Modifier,
    title: String,
    note: String,
    selected: Boolean,
    darkPreview: Boolean,
    onClick: () -> Unit,
) {
    val swatches = if (darkPreview) {
        listOf(Color(0xFF060A12), Color(0xFF5FE3B4), Color(0xFF6FA8FF), Color(0xFFF3F7FC))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFA8D8EA), Color(0xFF1B3A6B), Color(0xFF7F1233))
    }
    val titleColor = if (darkPreview) Color(0xFFF3F7FC) else Color(0xFF10234B)
    val noteColor = titleColor.copy(alpha = 0.72f)
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (darkPreview) {
                        listOf(Color(0xFF0C182B), Color(0xFF060A12))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFEFF6FA))
                    },
                ),
            )
            .border(1.5.dp, if (selected) Palette.accent else Palette.strokeSoft, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            swatches.forEach { swatch ->
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(1.dp, Palette.strokeTop, CircleShape),
                )
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(
                    Modifier.size(18.dp).clip(CircleShape).background(Palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.onAccent, modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
        Text(note, style = MaterialTheme.typography.bodySmall, color = noteColor)
    }
}

/** Opt-in smart-coach insights toggle (Phase 8); presentation only. */
@Composable
private fun CoachInsightsCard(state: AppState) {
    val strings = state.strings
    val enabled = state.data.coachInsightsEnabled
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings.coachInsightsTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.text,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = enabled,
                onCheckedChange = { on -> state.setCoachInsightsEnabled(on) },
            )
        }
        Spacer(Modifier.height(6.dp))
        Quiet(strings.coachInsightsBody)
    }
}

@Composable
private fun HealthConnectCard(state: AppState) {
    val strings = state.strings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var denied by remember { mutableStateOf(false) }
    val enabled = state.data.healthConnectEnabled
    val available = remember { HealthConnectSync.sdkAvailable(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        if (granted.containsAll(HealthConnectSync.writePermissions)) {
            denied = false
            state.setHealthConnectEnabled(true)
            state.syncLatestToHealthConnect()
        } else {
            denied = true
        }
    }
    GlassCard {
        SectionTitle(strings.healthTitle)
        Spacer(Modifier.height(6.dp))
        Quiet(strings.healthBody)
        when {
            !available -> {
                Spacer(Modifier.height(10.dp))
                Quiet(strings.healthUnavailable)
            }
            enabled -> {
                Spacer(Modifier.height(12.dp))
                Text(
                    strings.healthConnected,
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.mint,
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(strings.healthDisconnect, modifier = Modifier.fillMaxWidth()) {
                    state.setHealthConnectEnabled(false)
                }
            }
            else -> {
                Spacer(Modifier.height(12.dp))
                PrimaryButton(strings.healthConnect, modifier = Modifier.fillMaxWidth()) {
                    scope.launch {
                        val granted = HealthConnectSync.grantedPermissions(context)
                        if (granted.containsAll(HealthConnectSync.writePermissions)) {
                            state.setHealthConnectEnabled(true)
                            state.syncLatestToHealthConnect()
                        } else {
                            // Ask for writes and (Phase 5) reads together; sync
                            // turns on with the writes, and each read re-checks
                            // its own grant before touching Health Connect.
                            permissionLauncher.launch(
                                HealthConnectSync.writePermissions + HealthConnectSync.readPermissions,
                            )
                        }
                    }
                }
                if (denied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        strings.healthDenied,
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.coral,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowRow(title: String, onClick: () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.text, modifier = Modifier.weight(1f))
        androidx.compose.material3.Icon(
            Icons.Rounded.ArrowForward,
            contentDescription = null,
            tint = Palette.textQuiet,
            // The forward arrow must mirror in RTL (unlike the auto-mirrored back arrow).
            modifier = Modifier.size(18.dp).rotate(if (rtl) 180f else 0f),
        )
    }
}

@Composable
private fun Segment(selected: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Palette.mint.copy(alpha = 0.18f) else Palette.fillFaint)
            .border(
                1.dp,
                if (selected) Palette.mint.copy(alpha = 0.55f) else Palette.strokeSoft,
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.mint else Palette.textSoft,
        )
    }
}
