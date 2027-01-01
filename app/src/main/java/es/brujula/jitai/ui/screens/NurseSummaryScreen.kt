package es.brujula.jitai.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import es.brujula.jitai.core.data.Adherence
import es.brujula.jitai.core.data.AgreedSummary
import es.brujula.jitai.core.data.FhirSummaryExport
import es.brujula.jitai.core.data.SinceLastSummary
import es.brujula.jitai.core.data.SummaryFile
import es.brujula.jitai.core.data.SummarySharedReceiver
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaGhostButton
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.EditorialSerif
import es.brujula.jitai.core.designsystem.TabularNumberStyle
import es.brujula.jitai.core.model.SinceLastSummaryExport
import es.brujula.jitai.ui.BrujulaUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * El resumen para la consulta. Aquí sí hay cifras: lo lee una profesional, no la persona en
 * un momento difícil. Lleva solo agregados; ni notas, ni lugares, ni coordenadas.
 */
@Composable
fun NurseSummaryScreen(state: BrujulaUiState) {
    val colors = BrujulaDesign.colors
    val context = LocalContext.current

    val summary = remember(
        state.checkIns,
        state.copingSessions,
        state.milestones,
        state.settings,
        state.zones.size,
        state.adherenceLast7DaysPercent,
        state.adherenceSinceStart,
        state.noticeUtility,
        state.notifiedDecisions
    ) {
        val now = Instant.now()
        val zoneId = ZoneId.systemDefault()
        val since = SinceLastSummary.start(state.settings, now.toEpochMilli(), zoneId)?.let { from ->
            SinceLastSummary.build(
                fromMillis = from,
                nowMillis = now.toEpochMilli(),
                zoneId = zoneId,
                checkIns = state.checkIns,
                copingSessions = state.copingSessions,
                notified = state.notifiedDecisions
            )
        }
        AgreedSummary.build(
            settings = state.settings,
            checkIns = state.checkIns,
            zonesCount = state.zones.size,
            copingSessions = state.copingSessions,
            milestones = state.milestones,
            adherenceLast7DaysPercent = state.adherenceLast7DaysPercent,
            generatedAtIso = now.toString(),
            adherenceSinceStart = state.adherenceSinceStart,
            noticeUtility = state.noticeUtility,
            sinceLastSummary = since
        )
    }
    // El siguiente resumen contará desde el corte de este, no desde cuando se tocó el botón.
    val cutMillis = Instant.parse(summary.generatedAtIso).toEpochMilli()

    // Para los teléfonos cuyo menú no avisa: se anota qué se estaba compartiendo al abrirlo.
    var menuOpenWithCut by remember { mutableLongStateOf(0L) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { menuOpenWithCut = 0L }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // Al girar el teléfono la pantalla también se detiene, y no se ha compartido nada.
        val turning = (context as? Activity)?.isChangingConfigurations == true
        if (menuOpenWithCut > 0L && !turning) SummarySharedReceiver.leftWithMenuOpen(context, menuOpenWithCut)
        menuOpenWithCut = 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Para enfermería",
            subtitle = "Una página para llevar a consulta. Sale de aquí solo si la compartes tú."
        )

        if (state.settings.showcaseDataActive) {
            ShowcaseDataNote()
        }

        BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "SEMANA ${summary.programWeek} DE 12",
                style = MaterialTheme.typography.labelSmall,
                color = colors.jadePrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summary.goal,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EditorialSerif),
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryFigure(value = summary.totalCheckInsCompleted.toString(), label = "registros")
                SummaryFigure(value = "${summary.last7DaysAdherencePercent} %", label = "días con registro\n(últimos 7)")
                SummaryFigure(value = summary.copingSessionsCompleted.toString(), label = "pausas\nde calma")
            }
            summary.adherenceSinceStartPercent?.let { percent ->
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.5f), thickness = 0.6.dp)
                Spacer(modifier = Modifier.height(8.dp))
                SummaryRow("Días con registro desde el primero", "$percent %")
                Text(
                    text = "En ${summary.daysSinceFirstCheckIn} días. Objetivo exploratorio del programa: " +
                        "${Adherence.EXPLORATORY_TARGET_PERCENT}\u00A0% o más.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
            }
        }

        summary.sinceLastSummary?.let { SinceLastCard(it) }

        BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "Medias de los registros",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Text(
                text = "Desde el primero, de 0 a 10",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryBar("Ánimo", summary.averageMood, colors.petroleumAccent)
                SummaryBar("Impulso", summary.averageCraving, colors.coralAccent)
                SummaryBar("Margen", summary.averagePerceivedControl, colors.jadePrimary)
            }
        }

        summary.proximalOutcome?.let { outcome ->
            BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = "Tras un momento intenso",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${outcome.reevaluationsCompleted} reevaluaciones a los veinte minutos. " +
                        "El impulso bajó en ${outcome.timesCravingEased}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                SummaryRow("Cambio medio del impulso", AgreedSummary.signed(outcome.meanCravingChange))
                SummaryRow("Cambio medio del margen", AgreedSummary.signed(outcome.meanPerceivedControlChange))
                if (outcome.byCopingTool.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.5f), thickness = 0.6.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "POR RECURSO · VECES · CAMBIO DEL IMPULSO",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    outcome.byCopingTool.forEach { tool ->
                        SummaryRow(
                            label = tool.tool,
                            value = "${tool.timesUsedBeforeReevaluation} · ${AgreedSummary.signed(tool.meanCravingChange)}"
                        )
                    }
                }
            }
        }

        summary.noticeUtility?.let { notices ->
            BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = "Avisos",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Recibió ${notices.noticesSent} y valoró ${notices.noticesRated}. " +
                        "Es la base para revisar juntos los umbrales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SummaryRow("Le vinieron bien", notices.useful.toString())
                SummaryRow("Llegaron en mal momento", notices.untimely.toString())
                SummaryRow("Repetidos", notices.repeated.toString())
            }
        }

        if (summary.milestoneReflections.isNotEmpty()) {
            BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = "Pausas de perspectiva",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                summary.milestoneReflections.forEach { milestone ->
                    Text(
                        text = "SEMANA ${milestone.checkpointWeek}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                    SummaryRow("Días de consumo en el mes", milestone.daysUsedLastMonth.toString())
                    SummaryRow("Episodios de desborde", milestone.lossOfControlEpisodes.toString())
                    SummaryRow("Bienestar", "${milestone.wellbeingScore} / 10")
                    SummaryRow("Cerca de mi meta", "${milestone.goalAttainmentScore} / 10")
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "Reglas en vigor · v${summary.ruleVersion}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summary.thresholdsSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }

        Text(
            text = summary.privacyNotice,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted
        )

        BrujulaPrimaryButton(
            text = "Compartir como texto",
            icon = Icons.Outlined.Share,
            onClick = {
                menuOpenWithCut = cutMillis
                share(context, cutMillis) {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, AgreedSummary.toPlainText(summary))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        BrujulaGhostButton(
            text = "Compartir archivo (FHIR)",
            icon = Icons.Outlined.Code,
            onClick = {
                menuOpenWithCut = cutMillis
                share(context, cutMillis) {
                    val day = Instant.ofEpochMilli(cutMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                    SummaryFile.shareIntent(context, FhirSummaryExport.toBundleJson(summary), day)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

private fun share(context: Context, cutMillis: Long, content: () -> Intent) {
    // Sin ninguna app que lo recoja (raro, pero posible) no hay nada que abrir.
    runCatching { context.startActivity(SummarySharedReceiver.chooser(context, content(), cutMillis)) }
}

/** El aviso de que lo que se ve son datos inventados. Lo usan también Inicio y Ajustes. */
@Composable
internal fun ShowcaseDataNote(modifier: Modifier = Modifier) {
    val colors = BrujulaDesign.colors
    Text(
        text = "Datos de demostración: tres semanas inventadas para enseñar la app.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.onAmberWash,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.amberWash)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

/** Lo primero que se mira en consulta: qué ha pasado desde la anterior. */
@Composable
private fun SinceLastCard(since: SinceLastSummaryExport) {
    val colors = BrujulaDesign.colors
    val from = Instant.parse(since.fromIso).atZone(ZoneId.systemDefault())
    BrujulaSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Text(
            text = "Desde el ${from.format(DateTimeFormatter.ofPattern("d 'de' MMMM", Locale("es", "ES")))}",
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SummaryFigure(value = since.checkIns.toString(), label = "registros")
            SummaryFigure(value = "${since.daysWithCheckInPercent} %", label = "días con\nregistro")
            SummaryFigure(value = since.copingSessions.toString(), label = "pausas\nde calma")
        }
        val mood = since.averageMood
        val craving = since.averageCraving
        val control = since.averagePerceivedControl
        if (mood != null && craving != null && control != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryBar("Ánimo", mood, colors.petroleumAccent)
                SummaryBar("Impulso", craving, colors.coralAccent)
                SummaryBar("Margen", control, colors.jadePrimary)
            }
        }
        if (since.proximalOutcome != null || since.noticeUtility != null) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.5f), thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(8.dp))
        }
        since.proximalOutcome?.let {
            SummaryRow("El impulso bajó tras un momento intenso", "${it.timesCravingEased} de ${it.reevaluationsCompleted}")
        }
        since.noticeUtility?.let {
            SummaryRow("Avisos que le vinieron bien", "${it.useful} de ${it.noticesSent}")
        }
    }
}

@Composable
private fun SummaryFigure(value: String, label: String) {
    val colors = BrujulaDesign.colors
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = EditorialSerif),
            color = colors.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkMuted
        )
    }
}

@Composable
private fun SummaryBar(label: String, value: Float, color: Color) {
    val colors = BrujulaDesign.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.width(66.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.surfaceSubtle)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / 10f).coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = AgreedSummary.one(value),
            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
            color = colors.inkPrimary
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    val colors = BrujulaDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
            color = colors.inkPrimary
        )
    }
}
