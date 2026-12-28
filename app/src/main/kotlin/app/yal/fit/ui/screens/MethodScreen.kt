package app.yal.fit.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.BuildConfig
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.theme.Palette

@Composable
fun MethodScreen(state: AppState, onClose: () -> Unit) {
    val strings = state.strings
    val sections = strings.sections()
    val references = strings.references()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, label = strings.back, onClick = onClose)
            Spacer(Modifier.width(12.dp))
            Text(strings.methodTitle, style = MaterialTheme.typography.headlineLarge, color = Palette.text)
        }
        Quiet(strings.methodIntro)

        sections.forEach { section ->
            GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                SectionTitle(section.title)
                Spacer(Modifier.height(8.dp))
                section.paragraphs.forEach { paragraph ->
                    Text(
                        paragraph,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.textSoft,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }

        NoteBox(strings.disclaimerBody, accent = Palette.amber)

        GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            SectionTitle(strings.sourcesTitle)
            Spacer(Modifier.height(10.dp))
            references.forEachIndexed { index, reference ->
                if (index > 0) {
                    Spacer(Modifier.height(10.dp))
                    HairLine()
                }
                Spacer(Modifier.height(10.dp))
                Box {
                    Text(
                        "${strings.n(index + 1)}. " + reference.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.text,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    reference.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            }
        }

        Text(
            strings.versionLabel + " " + BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.labelSmall,
            color = Palette.textQuiet,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            strings.creatorCredit,
            style = MaterialTheme.typography.labelSmall,
            color = Palette.textQuiet,
        )
        Spacer(Modifier.height(16.dp))
    }
}
