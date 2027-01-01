package es.brujula.jitai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.brujula.jitai.core.data.AgreedSummary
import es.brujula.jitai.core.demo.Tour
import es.brujula.jitai.core.demo.TourBeat
import es.brujula.jitai.core.demo.TourScript
import es.brujula.jitai.core.demo.TourVisual
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.EditorialSerif
import es.brujula.jitai.core.jitai.DecisionNarrative
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.OutcomeTrend
import es.brujula.jitai.core.model.CompassReading
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.ui.components.ImpulseGaugeColor
import es.brujula.jitai.ui.components.LivingCompassCanvas
import es.brujula.jitai.ui.components.MarginGaugeColor

// El recorrido es siempre de noche, como el escenario de Inicio: no depende del tema.
internal val StageIvory = Color(0xFFF6F2EA)
internal val StageBody = Color(0xFFC7D6DE)
internal val StageMuted = Color(0xFF8EB0BE)
internal val StageJade = Color(0xFF47CEB4)
internal val StageAmber = Color(0xFFF2B35A)
internal val StageCoral = Color(0xFFEF8771)
internal val StageGradient = Brush.verticalGradient(
    listOf(Color(0xFF0E2530), Color(0xFF0A1B24), Color(0xFF08151C))
)

/**
 * El recorrido de un minuto. Ocho escenas que avanzan solas (o tocando: a la izquierda,
 * atrás; a la derecha, adelante). Todo lo que enseña lo calcula [TourScript] con el motor
 * real; aquí solo se dibuja.
 */
@Composable
fun TourScreen(
    onClose: () -> Unit,
    startIndex: Int = 0,
    autoplay: Boolean = true
) {
    val haptics = BrujulaDesign.haptics
    val tour = remember { TourScript.build() }
    val lastIndex = tour.beats.lastIndex
    var index by rememberSaveable { mutableIntStateOf(startIndex.coerceIn(0, lastIndex)) }
    val progress = remember { Animatable(0f) }

    BackHandler(onBack = onClose)

    LaunchedEffect(index, autoplay) {
        if (!autoplay) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        // Con el reloj de fotogramas y no con una animación: quien tiene desactivadas las
        // animaciones del sistema vería pasar las ocho escenas de golpe.
        progress.snapTo(0f)
        val startNanos = withFrameNanos { it }
        do {
            val elapsedMillis = (withFrameNanos { it } - startNanos) / 1_000_000f
            progress.snapTo((elapsedMillis / TourScript.BEAT_MILLIS).coerceIn(0f, 1f))
        } while (progress.value < 1f)
        if (index < lastIndex) index += 1
    }

    fun step(delta: Int) {
        val next = (index + delta).coerceIn(0, lastIndex)
        if (next != index) {
            haptics.tick()
            index = next
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StageGradient)
            .pointerInput(lastIndex) {
                detectTapGestures { offset ->
                    step(if (offset.x < size.width * 0.3f) -1 else 1)
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tour.beats.forEachIndexed { i, _ ->
                    val fraction = when {
                        i < index -> 1f
                        i == index -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(StageIvory.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction)
                                .background(StageIvory.copy(alpha = 0.92f))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECORRIDO · UN MINUTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = StageMuted
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Cerrar el recorrido",
                        tint = StageIvory
                    )
                }
            }

            AnimatedContent(
                targetState = index,
                transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(220)) },
                label = "tourBeat",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { shown ->
                val beat = tour.beats[shown]
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        BeatVisual(beat = beat, tour = tour)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = beat.clock.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = StageJade
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = beat.title,
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = EditorialSerif),
                        color = StageIvory
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = beat.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = StageBody
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { step(-1) }, enabled = index > 0) {
                    Text("Atrás", color = if (index > 0) StageMuted else StageMuted.copy(alpha = 0.35f))
                }
                if (index == lastIndex) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                haptics.tick()
                                index = 0
                            }
                        ) {
                            Text("Ver otra vez", color = StageMuted)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        StagePill(text = "Entrar en la app", filled = true, onClick = onClose)
                    }
                } else {
                    TextButton(onClick = { step(1) }) {
                        Text("Seguir", color = StageIvory)
                    }
                }
            }
        }
    }
}

@Composable
private fun BeatVisual(beat: TourBeat, tour: Tour) {
    when (beat.visual) {
        TourVisual.CHECK_IN -> CheckInVisual(beat.checkIn, tour)
        TourVisual.DECISION -> DecisionVisual(beat.decision)
        TourVisual.BREATH -> BreathVisual()
        TourVisual.NOTIFICATION -> NotificationVisual(beat.decision)
        TourVisual.REEVALUATION -> ReevaluationVisual(tour.beats.first().checkIn, beat.checkIn, beat.decision)
        TourVisual.HUMAN -> DecisionVisual(beat.decision)
        TourVisual.OUTCOME -> OutcomeVisual(tour)
        TourVisual.NURSE -> NurseVisual(tour)
    }
}

@Composable
private fun CheckInVisual(checkIn: EmaCheckIn?, tour: Tour) {
    if (checkIn == null) return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LivingCompassCanvas(
            bearingState = JitaiEngine.deriveCompassBearingState(checkIn, null, tour.settings),
            reading = CompassReading.of(checkIn),
            diameter = 176.dp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            StageMeter("Ánimo", checkIn.mood / 10f, StageBody)
            StageMeter("Impulso", checkIn.craving / 10f, ImpulseGaugeColor)
            StageMeter("Margen", checkIn.perceivedControl / 10f, MarginGaugeColor)
            StageMeter("Deseo", checkIn.sexualDesire / 10f, StageMuted.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun StageMeter(label: String, fraction: Float, color: Color, ghostFraction: Float? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = StageBody,
            modifier = Modifier.width(64.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(StageIvory.copy(alpha = 0.10f))
        ) {
            if (ghostFraction != null) {
                // Dónde estaba antes: se queda como una sombra detrás del valor de ahora.
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(ghostFraction.coerceIn(0f, 1f))
                        .background(color.copy(alpha = 0.28f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
private fun StageCard(
    accent: Color = StageIvory,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.055f))
            .border(0.8.dp, accent.copy(alpha = 0.26f), shape)
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
internal fun StagePill(text: String, filled: Boolean, onClick: (() -> Unit)? = null, accent: Color = StageJade) {
    val shape = RoundedCornerShape(50)
    val haptics = BrujulaDesign.haptics
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(shape)
            .background(if (filled) accent else Color.Transparent)
            .border(0.8.dp, if (filled) Color.Transparent else StageIvory.copy(alpha = 0.26f), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button) {
                        haptics.confirm()
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) Color(0xFF06261F) else StageIvory
        )
    }
}

@Composable
private fun WhyBox(decision: JitaiDecisionRecord) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.22f))
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(
            text = "POR QUÉ",
            style = MaterialTheme.typography.labelSmall,
            color = StageAmber
        )
        Spacer(modifier = Modifier.height(5.dp))
        DecisionNarrative.traceLines(decision).forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                ),
                color = StageBody
            )
        }
    }
}

@Composable
private fun DecisionVisual(decision: JitaiDecisionRecord?) {
    if (decision == null) return
    val humanFirst = decision.actionKind == JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT
    StageCard(accent = if (humanFirst) StageCoral else StageAmber) {
        Text(
            text = decision.headline,
            style = MaterialTheme.typography.titleLarge,
            color = StageIvory
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = decision.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = StageBody
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (humanFirst) {
                StagePill(text = "Enfermería", filled = true, accent = StageCoral)
                StagePill(text = "Respirar", filled = false)
                StagePill(text = "112 · 024", filled = false)
            } else {
                StagePill(text = "Respirar 1 min", filled = true)
                StagePill(text = "Enfermería", filled = false)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        WhyBox(decision)
    }
}

@Composable
private fun BreathVisual() {
    val transition = rememberInfiniteTransition(label = "tourBreath")
    val breath by transition.animateFloat(
        initialValue = 0.56f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourBreathScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(200.dp)) {
            val maxR = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StageJade.copy(alpha = 0.30f), Color.Transparent),
                    center = center,
                    radius = maxR * breath
                ),
                radius = maxR * breath
            )
            drawCircle(
                color = StageJade.copy(alpha = 0.55f),
                radius = maxR * 0.74f * breath,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(color = StageJade, radius = maxR * 0.30f * breath)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Inhala 4 · sostén 2 · suelta 6",
            style = MaterialTheme.typography.labelLarge,
            color = StageBody
        )
    }
}

@Composable
private fun NotificationVisual(decision: JitaiDecisionRecord?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        StageCard {
            // Como una notificación de Android: cabecera con la app y la hora, título y texto.
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(StageJade.copy(alpha = 0.18f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = StageJade,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BRÚJULA · ahora",
                        style = MaterialTheme.typography.labelSmall,
                        color = StageMuted
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Momento de orientación",
                        style = MaterialTheme.typography.titleSmall,
                        color = StageIvory
                    )
                    Text(
                        text = "Han pasado unos minutos. ¿Cómo sigue todo?",
                        style = MaterialTheme.typography.bodySmall,
                        color = StageBody
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Ahora no",
                style = MaterialTheme.typography.labelLarge,
                color = StageJade
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StagePill(text = "Máx. 2 al día", filled = false)
            StagePill(text = "Silencio 23–8 h", filled = false)
        }
        if (decision != null) {
            Spacer(modifier = Modifier.height(14.dp))
            WhyBox(decision)
        }
    }
}

@Composable
private fun ReevaluationVisual(before: EmaCheckIn?, after: EmaCheckIn?, decision: JitaiDecisionRecord?) {
    if (before == null || after == null) return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            StageMeter("Impulso", after.craving / 10f, ImpulseGaugeColor, ghostFraction = before.craving / 10f)
            StageMeter("Margen", after.perceivedControl / 10f, MarginGaugeColor, ghostFraction = before.perceivedControl / 10f)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "La sombra es cómo estaba hace veinte minutos",
            style = MaterialTheme.typography.bodySmall,
            color = StageMuted,
            textAlign = TextAlign.Center
        )
        if (decision != null) {
            Spacer(modifier = Modifier.height(16.dp))
            WhyBox(decision)
        }
    }
}

@Composable
private fun OutcomeVisual(tour: Tour) {
    val rows = tour.outcome.byTool + listOfNotNull(tour.outcome.withoutTool)
    StageCard(accent = StageJade) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { tool ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .background(
                                when (tool.trend) {
                                    OutcomeTrend.EASED_A_LOT, OutcomeTrend.EASED -> StageJade
                                    OutcomeTrend.SIMILAR -> StageMuted
                                    OutcomeTrend.ROSE -> StageAmber
                                },
                                CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = tool.toolTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = StageIvory
                        )
                        Text(
                            text = tool.trend.reading.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = StageBody
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NurseVisual(tour: Tour) {
    val summary = tour.summary
    StageCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StageFigure(value = summary.totalCheckInsCompleted.toString(), label = "registros")
            StageFigure(value = "${summary.last7DaysAdherencePercent} %", label = "días con registro")
            StageFigure(
                value = (summary.proximalOutcome?.reevaluationsCompleted ?: 0).toString(),
                label = "reevaluaciones"
            )
        }
        summary.proximalOutcome?.let { outcome ->
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Tras un momento intenso, el impulso bajó en ${outcome.timesCravingEased} de " +
                    "${outcome.reevaluationsCompleted} ocasiones (media ${AgreedSummary.signed(outcome.meanCravingChange)} puntos).",
                style = MaterialTheme.typography.bodyMedium,
                color = StageBody
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StagePill(text = "Texto", filled = false)
            StagePill(text = "FHIR R4", filled = false)
        }
    }
}

@Composable
private fun StageFigure(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = EditorialSerif),
            color = StageIvory
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StageMuted
        )
    }
}
