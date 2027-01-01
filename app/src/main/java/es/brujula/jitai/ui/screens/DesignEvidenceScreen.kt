package es.brujula.jitai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.data.BuildStatus
import es.brujula.jitai.core.data.DesignEvidence
import es.brujula.jitai.core.data.EvidenceNote
import es.brujula.jitai.core.data.EvidenceSource
import es.brujula.jitai.core.data.Safeguard
import es.brujula.jitai.core.data.SwotPoint
import es.brujula.jitai.core.data.SwotQuadrant
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaSectionTitle
import es.brujula.jitai.core.designsystem.BrujulaStatusDot
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.BrujulaTagPill
import es.brujula.jitai.ui.components.BrujulaLinkRow
import es.brujula.jitai.ui.components.openInBrowser

private enum class DesignTab(val label: String) {
    DESIGN("Diseño"),
    SWOT("DAFO"),
    EVIDENCE("Evidencia"),
    SAFEGUARDS("Garantías")
}

/**
 * La propuesta detrás de la app, para quien la evalúa: diseño, DAFO con su respuesta (CAME),
 * evidencia y garantías. Todo el contenido está en [DesignEvidence].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesignEvidenceScreen() {
    var tab by rememberSaveable { mutableStateOf(DesignTab.DESIGN) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Diseño y evidencia",
            subtitle = "Propuesta y app de Vidal Domínguez Rodríguez, en el máster de Salud Digital de la UOC."
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DesignTab.entries.forEach { option ->
                val isSelected = option == tab
                BrujulaTagPill(
                    label = option.label,
                    selected = isSelected,
                    onClick = { tab = option },
                    modifier = Modifier.semantics {
                        role = Role.Tab
                        selected = isSelected
                    }
                )
            }
        }

        when (tab) {
            DesignTab.DESIGN -> DesignSection()
            DesignTab.SWOT -> SwotSection()
            DesignTab.EVIDENCE -> EvidenceSection()
            DesignTab.SAFEGUARDS -> SafeguardsSection()
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun DesignSection() {
    val colors = BrujulaDesign.colors

    BrujulaSectionTitle(title = "Cómo está pensada")
    Text(
        text = "Es una intervención adaptativa justo a tiempo (JITAI): ofrece apoyo cuando hace falta y " +
            "calla cuando no. Se describe con seis piezas" + listOf(EvidenceSource.NAHUM_SHANI_2018).asMarks() + ".",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.inkSecondary
    )
    NotesCard(DesignEvidence.jitaiPieces)

    BrujulaSectionTitle(title = "De la propuesta a la app")
    BuildStatus.entries.forEach { status ->
        BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
            BrujulaStatusDot(color = status.color(), label = status.label)
            DesignEvidence.trace.filter { it.status == status }.forEach { item ->
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = item.element,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = item.inApp,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            }
        }
    }

    SourcesCard(listOf(EvidenceSource.NAHUM_SHANI_2018))
}

@Composable
private fun SwotSection() {
    var quadrant by rememberSaveable { mutableStateOf(SwotQuadrant.WEAKNESSES) }
    val points = DesignEvidence.swot.filter { it.quadrant == quadrant }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SwotQuadrant.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { option ->
                    QuadrantCell(
                        quadrant = option,
                        isSelected = option == quadrant,
                        onClick = { quadrant = option },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }

    BrujulaSectionTitle(title = quadrant.response)
    points.forEach { SwotPointCard(it) }

    SourcesCard(points.flatMap { it.sources })
}

@Composable
private fun QuadrantCell(
    quadrant: SwotQuadrant,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(
        modifier = modifier.semantics {
            role = Role.RadioButton
            selected = isSelected
        },
        containerColor = if (isSelected) colors.jadeWash else colors.surfaceElevated,
        borderColor = if (isSelected) {
            colors.jadePrimary.copy(alpha = 0.45f)
        } else {
            colors.borderHairline.copy(alpha = 0.55f)
        },
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Text(
            text = quadrant.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) colors.onJadeWash else colors.inkPrimary
        )
        DesignEvidence.swot.filter { it.quadrant == quadrant }.forEach { point ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = point.title,
                style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) colors.onJadeWash else colors.inkSecondary
            )
        }
    }
}

@Composable
private fun SwotPointCard(point: SwotPoint) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = point.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Text(
            text = point.detail + point.sources.asMarks(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )
        LabeledText("Qué se hace", point.response)
        LabeledText("Cómo se mide", point.indicator)
        point.inApp?.let { LabeledText("Ya en la app", it, labelColor = colors.jadePrimary) }
    }
}

@Composable
private fun EvidenceSection() {
    val colors = BrujulaDesign.colors

    BrujulaSurface(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.amberWash,
        borderColor = colors.amberAccent.copy(alpha = 0.35f)
    ) {
        Text(
            text = DesignEvidence.ownEvidence.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onAmberWash
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = DesignEvidence.ownEvidence.body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onAmberWash
        )
    }

    BrujulaSectionTitle(title = "Qué se ha estudiado")
    DesignEvidence.studies.forEach { study ->
        BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = study.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Text(
                text = study.design + listOf(study.source).asMarks(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
            LabeledText("Qué vieron", study.found)
            LabeledText("Qué no demuestra", study.limit, labelColor = colors.coralAccent)
        }
    }

    BrujulaSectionTitle(title = "Cómo habría que evaluarla")
    NotesCard(DesignEvidence.evaluation)

    SourcesCard(DesignEvidence.studies.map { it.source })
}

@Composable
private fun SafeguardsSection() {
    BrujulaSectionTitle(title = "Sesgos")
    DesignEvidence.biases.forEach { SafeguardCard(it) }

    BrujulaSectionTitle(title = "Privacidad")
    DesignEvidence.privacy.forEach { SafeguardCard(it) }

    BrujulaSectionTitle(title = "Normativa")
    NotesCard(DesignEvidence.regulation)

    SourcesCard(DesignEvidence.regulation.flatMap { it.sources })
}

@Composable
private fun SafeguardCard(item: Safeguard) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = item.risk,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Text(
            text = item.measure,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )
        LabeledText("Falta", item.pending, labelColor = colors.coralAccent)
    }
}

@Composable
private fun NotesCard(notes: List<EvidenceNote>) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
        notes.forEachIndexed { index, note ->
            if (index > 0) Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = note.body + note.sources.asMarks(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }
    }
}

@Composable
private fun LabeledText(
    label: String,
    text: String,
    labelColor: Color = BrujulaDesign.colors.inkMuted
) {
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = labelColor
    )
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = BrujulaDesign.colors.inkPrimary
    )
}

/** Las fuentes de lo que se está leyendo. Se abren en el navegador. */
@Composable
private fun SourcesCard(sources: List<EvidenceSource>) {
    if (sources.isEmpty()) return
    val context = LocalContext.current

    BrujulaSectionTitle(title = "Fuentes")
    BrujulaSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
    ) {
        sources.distinct().sortedBy { it.number }.forEachIndexed { index, source ->
            BrujulaLinkRow(
                title = "[${source.number}] ${source.label}",
                subtitle = source.title,
                onClick = { openInBrowser(context, source.url) },
                showTopDivider = index > 0
            )
        }
    }
}

@Composable
private fun BuildStatus.color(): Color = when (this) {
    BuildStatus.IN_APP -> BrujulaDesign.colors.jadePrimary
    BuildStatus.PARTIAL -> BrujulaDesign.colors.amberAccent
    BuildStatus.PROPOSED -> BrujulaDesign.colors.inkMuted
}

private fun List<EvidenceSource>.asMarks(): String =
    if (isEmpty()) "" else joinToString(prefix = " [", postfix = "]") { it.number.toString() }
