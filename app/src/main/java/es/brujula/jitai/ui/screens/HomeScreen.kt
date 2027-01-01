package es.brujula.jitai.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Emergency
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaGhostButton
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.EditorialSerif
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.NoticeUtility
import es.brujula.jitai.core.jitai.OutcomeTrend
import es.brujula.jitai.core.model.CompassBearingState
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.NoticeRating
import es.brujula.jitai.core.model.ZoneCategory
import es.brujula.jitai.ui.BrujulaUiState
import es.brujula.jitai.ui.components.CrisisLines
import es.brujula.jitai.ui.components.ImpulseGaugeColor
import es.brujula.jitai.ui.components.LivingCompassCanvas
import es.brujula.jitai.ui.components.MarginGaugeColor
import es.brujula.jitai.ui.components.NoticeRatingPills
import es.brujula.jitai.ui.components.dialNumber
import es.brujula.jitai.ui.components.needsNotificationPermissionRequest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(
    state: BrujulaUiState,
    onNavigateToCheckIn: (reevaluation: Boolean) -> Unit,
    onNavigateToZones: () -> Unit,
    onNavigateToMyDay: () -> Unit,
    onNavigateToSupport: (section: String?) -> Unit,
    onNavigateToProgress: () -> Unit,
    onTogglePlanCompleted: (DayPlanItem) -> Unit,
    onRejectSuggestion4h: (Long) -> Unit,
    onAcceptSuggestion: (Long) -> Unit,
    onResumeNotifications: () -> Unit,
    onDismissReeval: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateMotto: (String) -> Unit,
    onOpenTour: () -> Unit,
    onOpenWhy: () -> Unit,
    onRateNotice: (decisionId: Long, rating: NoticeRating?) -> Unit
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    val context = LocalContext.current
    val now = System.currentTimeMillis()

    var showMottoEditor by rememberSaveable { mutableStateOf(false) }
    var draftMotto by rememberSaveable(state.settings.personalMotto) {
        mutableStateOf(state.settings.personalMotto)
    }

    // Las sugerencias caducan: lo de hace horas ya no es «justo a tiempo». La invitación a
    // volver a sentir tiene su propia tarjeta, así que aquí no se repite.
    val latestPendingDecision = state.jitaiDecisions.firstOrNull {
        JitaiEngine.isSuggestionStillRelevant(it, now) &&
            it.actionKind != JitaiActionKind.INVITE_CRAVING_REEVALUATION
    }
    val isPaused4h = state.settings.pausedUntilMillis > now
    val reevalActive = JitaiEngine.isReevaluationActive(state.settings, now)

    // Los avisos vienen propuestos, no impuestos: hasta que la persona dice que sí (y el
    // sistema lo permite) no hay ninguno. Si dice que no, el ajuste queda apagado de verdad.
    val needsNotificationConsent = state.settings.notificationsEnabled &&
        state.settings.maxDailyNotifications > 0 &&
        needsNotificationPermissionRequest(context)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
    }
    val noticeToRate = NoticeUtility.noticeToRate(state.notifiedDecisions, now)
    val nextPlanned = state.dayPlan.firstOrNull { !it.completed }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Mientras la app lleve los datos inventados de fábrica, lo dice, y ofrece verla
        //    funcionar en un minuto.
        if (state.settings.showcaseDataActive) {
            ShowcaseRibbon(onOpenTour = onOpenTour)
        }

        // 1. Escenario atmosférico protagonista: Brújula viva y lectura serena sin cifras
        SanctuaryCompassStage(
            state = state,
            onNavigateToCheckIn = { onNavigateToCheckIn(false) },
            onNavigateToBreathing = { onNavigateToSupport("breathing") },
            onEditMotto = {
                draftMotto = state.settings.personalMotto
                showMottoEditor = true
            },
            onOpenZones = onNavigateToZones
        )

        // 2. Susurro contextual JITAI (solo si hay una invitación activa o pausa)
        if (reevalActive) {
            BrujulaSurface(
                containerColor = colors.jadeWash.copy(alpha = 0.75f),
                borderColor = colors.jadePrimary.copy(alpha = 0.30f),
                contentPadding = PaddingValues(18.dp)
            ) {
                Text(
                    text = "Han pasado unos minutos",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onJadeWash
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "¿Cómo se siente el cuerpo ahora?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrujulaPrimaryButton(
                        text = "Volver a sentir",
                        onClick = { onNavigateToCheckIn(true) },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissReeval) {
                        Text("Ahora no", color = colors.inkMuted)
                    }
                }
            }
        } else if (latestPendingDecision != null) {
            MinimalJitaiWhisperCard(
                decision = latestPendingDecision,
                onPrimaryAction = {
                    onAcceptSuggestion(latestPendingDecision.id)
                    when (latestPendingDecision.actionKind) {
                        JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> onNavigateToSupport("breathing")
                        JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT -> onNavigateToSupport("nurse")
                        JitaiActionKind.OFFER_PLANNED_ALTERNATIVE -> onNavigateToMyDay()
                        JitaiActionKind.INVITE_NEUTRAL_CHECKIN -> onNavigateToCheckIn(false)
                        else -> onNavigateToSupport(null)
                    }
                },
                onSecondaryAction = when (latestPendingDecision.actionKind) {
                    JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> {
                        {
                            onAcceptSuggestion(latestPendingDecision.id)
                            onNavigateToSupport("nurse")
                        }
                    }

                    JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT -> {
                        {
                            onAcceptSuggestion(latestPendingDecision.id)
                            onNavigateToSupport("breathing")
                        }
                    }

                    else -> null
                },
                onReject4h = { onRejectSuggestion4h(latestPendingDecision.id) },
                onOpenLog = onOpenWhy
            )
        } else if (isPaused4h) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceElevated)
                    .border(0.6.dp, colors.borderHairline.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Reactivar los avisos"
                    ) {
                        haptics.click()
                        onResumeNotifications()
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avisos en silencio temporal",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
                Text(
                    text = "Reactivar",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.jadePrimary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        } else if (needsNotificationConsent) {
            BrujulaSurface(contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 12.dp)) {
                Text(
                    text = "¿Te avisamos cuando toque?",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Como mucho ${state.settings.maxDailyNotifications} al día, con texto neutro " +
                        "y sin insistir. Se cambia cuando quieras en Ajustes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrujulaPrimaryButton(
                        text = "Activar avisos",
                        onClick = {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onToggleNotifications(false) }) {
                        Text("Ahora no", color = colors.inkMuted)
                    }
                }
            }
        } else if (noticeToRate != null) {
            BrujulaSurface(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "¿Qué te pareció el último aviso?",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "El de ${whenItRang(noticeToRate.timestampMillis)}. " +
                        "Sirve para revisar cuándo conviene avisarte.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                NoticeRatingPills(
                    rating = null,
                    onRate = { rating -> onRateNotice(noticeToRate.id, rating) }
                )
            }
        }

        // 3. Dos tarjetas visuales. El subtítulo cuenta algo de la persona: el recurso que
        //    mejor le está funcionando y cuántos espacios tiene en su mapa.
        val bestTool = state.proximalOutcome.byTool.firstOrNull {
            it.trend == OutcomeTrend.EASED_A_LOT || it.trend == OutcomeTrend.EASED
        }
        val refuges = state.zones.count { it.category == ZoneCategory.GREEN }
        val mapSummary = when {
            state.zones.isEmpty() -> "Mapa sereno"
            else -> "$refuges refugios · ${state.zones.size - refuges} sensibles"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VisualSanctuaryCard(
                title = "Calma",
                subtitle = bestTool?.toolTitle ?: "Aliento guiado",
                accentColor = colors.jadePrimary,
                artworkKind = SanctuaryArtworkKind.WAVES,
                onClick = { onNavigateToSupport("breathing") },
                modifier = Modifier.weight(1f)
            )
            VisualSanctuaryCard(
                title = "Espacios",
                subtitle = state.activeZone?.name ?: mapSummary,
                accentColor = when (state.activeZone?.category) {
                    ZoneCategory.YELLOW -> colors.zoneAmber
                    ZoneCategory.RED -> colors.zoneCoral
                    else -> colors.petroleumAccent
                },
                artworkKind = SanctuaryArtworkKind.CONSTELLATION,
                onClick = onNavigateToZones,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Siguiente ancla suave del día (sin listas abrumadoras)
        BrujulaSurface(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            onClick = onNavigateToMyDay
        ) {
            if (nextPlanned != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Próxima ancla · ${nextPlanned.timeLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (nextPlanned.isVulnerableWindow) colors.amberAccent else colors.jadePrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = nextPlanned.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (nextPlanned.chosenAlternative.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = nextPlanned.chosenAlternative,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(7.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(x = 5.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Marcar como hecho"
                            ) {
                                haptics.confirm()
                                onTogglePlanCompleted(nextPlanned)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(colors.jadeWash, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Hecho: ${nextPlanned.title}",
                                tint = colors.jadePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mi día está despejado",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Toca para elegir un pequeño gesto de cuidado",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }
                }
            }
        }

        // 5. Acceso humano discreto y siempre a mano
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DiscreetFooterPill(
                icon = Icons.Outlined.SupportAgent,
                label = "Enfermería",
                tint = colors.inkSecondary,
                onClick = { onNavigateToSupport("nurse") }
            )
            DiscreetFooterPill(
                icon = Icons.Outlined.Emergency,
                label = "Urgencias 112",
                tint = colors.coralAccent,
                onClick = {
                    haptics.gentlePulse()
                    dialNumber(context, CrisisLines.EMERGENCIES)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showMottoEditor) {
        AlertDialog(
            onDismissRequest = { showMottoEditor = false },
            title = {
                Text(
                    text = "Tu frase de calma",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                OutlinedTextField(
                    value = draftMotto,
                    onValueChange = { draftMotto = it },
                    label = { Text("Qué te ayuda recordar") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateMotto(draftMotto)
                        showMottoEditor = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMottoEditor = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SanctuaryCompassStage(
    state: BrujulaUiState,
    onNavigateToCheckIn: () -> Unit,
    onNavigateToBreathing: () -> Unit,
    onEditMotto: () -> Unit,
    onOpenZones: () -> Unit
) {
    val haptics = BrujulaDesign.haptics
    val stageShape = RoundedCornerShape(30.dp)

    val ambientGlowColor = when (state.compassBearing) {
        CompassBearingState.SERENE_HORIZON -> Color(0xFF2EA992)
        CompassBearingState.VITAL_AUTONOMY -> Color(0xFF56D8C0)
        CompassBearingState.ATTENTIVE_BREEZE -> Color(0xFFE0973B)
        CompassBearingState.INTENSE_SWELL -> Color(0xFFDF6C55)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(stageShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E2530),
                        Color(0xFF0A1B24),
                        Color(0xFF08151C)
                    )
                ),
                shape = stageShape
            )
            .border(
                width = 0.8.dp,
                color = Color(0xFFF4EFE6).copy(alpha = 0.12f),
                shape = stageShape
            )
    ) {
        // Luz atmosférica radial de fondo
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientGlowColor.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width / 2f, size.height * 0.36f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val activeZone = state.activeZone
            if (activeZone != null) {
                val dotColor = when (activeZone.category) {
                    ZoneCategory.GREEN -> Color(0xFF57D5BC)
                    ZoneCategory.YELLOW -> Color(0xFFF2B35A)
                    ZoneCategory.RED -> Color(0xFFEF8771)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable {
                            haptics.click()
                            onOpenZones()
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(dotColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = activeZone.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFEAE3D5)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            LivingCompassCanvas(
                bearingState = state.compassBearing,
                reading = state.compassReading,
                diameter = 252.dp,
                onCompassTapped = onNavigateToCheckIn
            )

            if (state.compassReading.hasData) {
                // La leyenda del bisel: qué lado es qué.
                Row(
                    modifier = Modifier.width(236.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CompassLegend(color = MarginGaugeColor, label = "Margen")
                    CompassLegend(color = ImpulseGaugeColor, label = "Impulso", dotLast = true)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = state.compassBearing.shortTitle,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = EditorialSerif,
                    fontWeight = FontWeight.Normal
                ),
                color = Color(0xFFF6F2EA),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = state.compassBearing.poeticReading,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFC7D6DE),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "«${state.settings.personalMotto}»",
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = Color(0xFF8EB0BE),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptics.click()
                        onEditMotto()
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onNavigateToCheckIn()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF38B89F),
                        contentColor = Color(0xFF06261F)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "Sentir ahora",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.click()
                        onNavigateToBreathing()
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, Color(0xFFF6F2EA).copy(alpha = 0.24f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFF6F2EA)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Air,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "Respirar",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private enum class SanctuaryArtworkKind {
    WAVES,
    CONSTELLATION
}

@Composable
private fun VisualSanctuaryCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    artworkKind: SanctuaryArtworkKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BrujulaDesign.colors
    val infiniteTransition = rememberInfiniteTransition(label = "miniArtwork")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniPulse"
    )

    BrujulaSurface(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Canvas(modifier = Modifier.size(58.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                when (artworkKind) {
                    SanctuaryArtworkKind.WAVES -> {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.12f),
                            radius = maxR * pulse,
                            center = c
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.30f),
                            radius = maxR * 0.68f * pulse,
                            center = c,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        drawCircle(
                            color = accentColor,
                            radius = maxR * 0.28f,
                            center = c
                        )
                    }

                    SanctuaryArtworkKind.CONSTELLATION -> {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.10f),
                            radius = maxR * 0.96f,
                            center = c
                        )
                        drawCircle(
                            color = colors.borderStrong.copy(alpha = 0.45f),
                            radius = maxR * 0.72f,
                            center = c,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                        drawCircle(
                            color = accentColor,
                            radius = 5.dp.toPx(),
                            center = Offset(c.x + maxR * 0.26f, c.y - maxR * 0.20f)
                        )
                        drawCircle(
                            color = colors.jadePrimary.copy(alpha = 0.75f),
                            radius = 3.6.dp.toPx(),
                            center = Offset(c.x - maxR * 0.30f, c.y + maxR * 0.22f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompassLegend(color: Color, label: String, dotLast: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!dotLast) {
            Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFC7D6DE)
        )
        if (dotLast) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun ShowcaseRibbon(onOpenTour: () -> Unit) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(colors.amberWash)
            .clickable(
                role = Role.Button,
                onClickLabel = "Ver cómo funciona en un minuto"
            ) {
                haptics.click()
                onOpenTour()
            }
            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Datos de demostración",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onAmberWash,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(shape)
                .background(colors.surfaceElevated)
                .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = colors.amberAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Verla funcionar · 1 min",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkPrimary
            )
        }
    }
}

@Composable
private fun MinimalJitaiWhisperCard(
    decision: JitaiDecisionRecord,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)?,
    onReject4h: () -> Unit,
    onOpenLog: () -> Unit
) {
    val colors = BrujulaDesign.colors
    var showTrace by rememberSaveable(decision.id) { mutableStateOf(false) }

    // Segundo escalón: si tras la pausa sigue intenso, lo primero es una persona.
    val humanFirst = decision.actionKind == JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT
    val primaryLabel = when (decision.actionKind) {
        JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> "Respirar 1 min"
        JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT -> "Enfermería"
        JitaiActionKind.OFFER_PLANNED_ALTERNATIVE -> "Ver mi plan"
        JitaiActionKind.INVITE_NEUTRAL_CHECKIN -> "Sentir ahora"
        else -> "Abrir calma"
    }
    val secondaryLabel = if (humanFirst) "Respirar" else "Enfermería"

    BrujulaSurface(
        containerColor = colors.surfaceElevated,
        borderColor = (if (humanFirst) colors.coralAccent else colors.amberAccent).copy(alpha = 0.35f),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 6.dp)) {
                Text(
                    text = decision.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary,
                    // Deja sitio al botón «por qué», que va superpuesto en la esquina.
                    modifier = Modifier.padding(end = 34.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = decision.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )

                AnimatedVisibility(visible = showTrace) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        Text(
                            text = decision.ruleTrace,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Text(
                            text = "Ver todas las decisiones",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.jadePrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClick = onOpenLog)
                                .padding(vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrujulaPrimaryButton(
                        text = primaryLabel,
                        icon = if (humanFirst) Icons.Outlined.SupportAgent else null,
                        onClick = onPrimaryAction,
                        modifier = Modifier.weight(1f)
                    )
                    if (onSecondaryAction != null) {
                        BrujulaGhostButton(
                            text = secondaryLabel,
                            onClick = onSecondaryAction,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Decir que no tiene que ser tan fácil como decir que sí.
                TextButton(
                    onClick = onReject4h,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "Ahora no · pausar avisos 4 h",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted
                    )
                }
            }

            IconButton(
                onClick = { showTrace = !showTrace },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = if (showTrace) {
                        "Ocultar por qué aparece esto"
                    } else {
                        "Ver por qué aparece esto"
                    },
                    tint = colors.inkMuted.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DiscreetFooterPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .border(0.6.dp, colors.borderHairline.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable {
                haptics.click()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

/** «hoy a las 9:30» o «ayer a las 22:00»: solo se pregunta por avisos del último día. */
private fun whenItRang(timestampMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val moment = Instant.ofEpochMilli(timestampMillis).atZone(zone)
    val day = if (moment.toLocalDate() == LocalDate.now(zone)) "hoy" else "ayer"
    val article = if (moment.hour == 1) "la" else "las"
    return "$day a $article %d:%02d".format(moment.hour, moment.minute)
}
