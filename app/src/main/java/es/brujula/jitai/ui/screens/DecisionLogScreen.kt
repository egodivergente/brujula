package es.brujula.jitai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaSectionTitle
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.jitai.DecisionNarrative
import es.brujula.jitai.core.jitai.DecisionTone
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.NoticeRating
import es.brujula.jitai.ui.BrujulaUiState
import es.brujula.jitai.ui.components.NoticeRatingPills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * «Por qué»: las reglas que están en vigor y el diario de lo que el motor ha decidido con
 * ellas. Es la pantalla que hace comprobable la promesa de que no hay caja negra.
 */
@Composable
fun DecisionLogScreen(
    state: BrujulaUiState,
    onRateNotice: (decisionId: Long, rating: NoticeRating?) -> Unit
) {
    val colors = BrujulaDesign.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Por qué",
            subtitle = "Cada vez que la app decide algo, queda escrito con la regla que aplicó."
        )

        RulesInForceCard(settings = state.settings)

        BrujulaSectionTitle(
            title = "Diario del motor",
            meta = if (state.jitaiDecisions.isEmpty()) null else "últimas ${state.jitaiDecisions.size}"
        )

        if (state.jitaiDecisions.isEmpty()) {
            Text(
                text = "Todavía no hay nada que contar. La primera entrada aparecerá con tu primer registro.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.jitaiDecisions.forEach { record ->
                    DecisionEntryCard(
                        record = record,
                        onRateNotice = { rating -> onRateNotice(record.id, rating) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun RulesInForceCard(settings: JitaiExperimentalSettings) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(contentPadding = PaddingValues(20.dp)) {
        Text(
            text = "Reglas en vigor · v${settings.ruleVersion}",
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))
        val rules = listOf(
            "Ofrece apoyo si el impulso llega a ${settings.cravingThreshold} de 10 o el margen baja a ${settings.controlThreshold}.",
            "Veinte minutos después invita, una sola vez, a volver a sentir.",
            "Si entonces sigue igual, pone por delante a una persona.",
            "Como mucho ${settings.maxDailyNotifications.coerceAtMost(2)} avisos al día, y ninguno entre las " +
                "${"%02d".format(settings.quietHoursStartHour)}:00 y las ${"%02d".format(settings.quietHoursEndHour)}:00.",
            "«Ahora no» calla los avisos ${settings.rejectionPauseHours} horas.",
            "Si conduces o no estás disponible, se calla.",
            "El deseo sexual se anota y nunca dispara nada."
        )
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            rules.forEach { rule ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .background(colors.jadePrimary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = rule,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DecisionEntryCard(
    record: JitaiDecisionRecord,
    onRateNotice: (NoticeRating?) -> Unit
) {
    val colors = BrujulaDesign.colors
    val toneColor: Color = when (DecisionNarrative.tone(record.actionKind)) {
        DecisionTone.CALM -> colors.jadePrimary
        DecisionTone.GENTLE -> colors.petroleumAccent
        DecisionTone.ATTENTIVE -> colors.amberAccent
        DecisionTone.HUMAN -> colors.coralAccent
        DecisionTone.SILENT -> colors.inkMuted
    }
    val whenText = remember(record.timestampMillis) {
        SimpleDateFormat("EEE d MMM · HH:mm", Locale("es", "ES")).format(Date(record.timestampMillis))
    }

    BrujulaSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = whenText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted
            )
            Text(
                text = record.triggerSource.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = toneColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = record.headline,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(toneColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = DecisionNarrative.whatItDid(record.actionKind),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSubtle.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            DecisionNarrative.traceLines(record).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    color = colors.inkSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DecisionNarrative.channel(record),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted
            )
            DecisionNarrative.answer(record)?.let { answer ->
                Text(
                    text = answer,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary
                )
            }
        }
        if (record.wasNotified) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "¿Qué te pareció este aviso?",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            NoticeRatingPills(rating = record.noticeRating, onRate = onRateNotice)
        }
    }
}
