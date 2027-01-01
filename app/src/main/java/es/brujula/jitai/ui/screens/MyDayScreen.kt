package es.brujula.jitai.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.BrujulaTagPill
import es.brujula.jitai.core.jitai.schedule.JitaiSchedulePlanner
import es.brujula.jitai.core.jitai.schedule.PlanTime
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.ui.BrujulaUiState
import es.brujula.jitai.ui.components.canPostNotifications
import es.brujula.jitai.ui.components.needsNotificationPermissionRequest
import java.time.LocalTime
import kotlin.math.sin

private data class QuickAnchorSuggestion(
    val label: String,
    val block: DayTimeBlock,
    val hour: String,
    val alternative: String,
    val vulnerable: Boolean
)

private val QuickAnchors = listOf(
    QuickAnchorSuggestion(
        label = "Paseo sin pantallas",
        block = DayTimeBlock.AFTERNOON,
        hour = "19:30",
        alternative = "Dejar el móvil cargando 30 min y tomar aire fresco",
        vulnerable = false
    ),
    QuickAnchorSuggestion(
        label = "Noche tranquila",
        block = DayTimeBlock.NIGHT,
        hour = "23:00",
        alternative = "Cena cálida, ducha tibia y modo silencio",
        vulnerable = true
    ),
    QuickAnchorSuggestion(
        label = "Descanso protegido",
        block = DayTimeBlock.LATE_NIGHT,
        hour = "01:00",
        alternative = "Luz tenue, agua a mano y cerrar apps sociales",
        vulnerable = true
    )
)

/** Lo que de verdad va a ocurrir a la hora de una franja sensible. */
private enum class AlertHint(val text: String, val willNotify: Boolean) {
    WILL_NOTIFY("Aviso discreto a esta hora", true),
    WILL_ASK("Al guardar te pediremos permiso para avisarte", true),
    QUIET_HOURS("En tus horas de silencio: aparecerá en la app, sin aviso", false),
    NOTIFICATIONS_OFF("Avisos desactivados: no sonará", false),
    NO_TIME("Sin hora fijada: toca la hora para elegirla", false)
}

private fun alertHintFor(
    timeLabel: String,
    settings: JitaiExperimentalSettings,
    canNotify: Boolean,
    permissionPending: Boolean = false
): AlertHint {
    val time = PlanTime.parse(timeLabel) ?: return AlertHint.NO_TIME
    return when {
        !settings.notificationsEnabled || settings.maxDailyNotifications <= 0 ->
            AlertHint.NOTIFICATIONS_OFF

        !canNotify -> if (permissionPending) AlertHint.WILL_ASK else AlertHint.NOTIFICATIONS_OFF

        JitaiSchedulePlanner.fallsInQuietHours(time, settings) -> AlertHint.QUIET_HOURS
        else -> AlertHint.WILL_NOTIFY
    }
}

@Composable
fun MyDayScreen(
    state: BrujulaUiState,
    onSavePlanItem: (
        id: Long,
        title: String,
        timeBlock: DayTimeBlock,
        timeLabel: String,
        isVulnerableWindow: Boolean,
        chosenAlternative: String
    ) -> Unit,
    onToggleCompleted: (DayPlanItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onTriggerVulnerableSlot: (DayPlanItem) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onNavigateToCheckIn: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    val context = LocalContext.current

    var selectedBlock by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingTimeItemId by rememberSaveable { mutableStateOf<Long?>(null) }

    val canNotify = canPostNotifications(context)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
    }
    // Una franja sensible solo puede avisar si el sistema lo permite: se pide justo cuando
    // la persona crea una, que es cuando tiene sentido.
    val askForAlertsIfNeeded: (Boolean) -> Unit = { vulnerable ->
        if (vulnerable &&
            state.settings.notificationsEnabled &&
            needsNotificationPermissionRequest(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val filteredItems = remember(state.dayPlan, selectedBlock) {
        if (selectedBlock == null) {
            state.dayPlan
        } else {
            state.dayPlan.filter { it.timeBlock.name == selectedBlock }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Mi día",
            subtitle = "Pequeñas anclas para acompañarte hoy.",
            trailingActionLabel = "+ Ancla",
            onTrailingAction = { showAddDialog = true }
        )

        // Arco solar visual del día (sin contadores ni cajas numéricas)
        DayHorizonArcCanvas(items = state.dayPlan)

        // Filtro por momento del día
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrujulaTagPill(
                label = "Todo",
                selected = selectedBlock == null,
                onClick = { selectedBlock = null }
            )
            DayTimeBlock.entries.forEach { block ->
                BrujulaTagPill(
                    label = block.label,
                    selected = selectedBlock == block.name,
                    onClick = {
                        selectedBlock = if (selectedBlock == block.name) null else block.name
                    }
                )
            }
        }

        // Tarjetas serenas de la jornada
        if (filteredItems.isEmpty()) {
            BrujulaSurface(
                contentPadding = PaddingValues(24.dp),
                onClick = { showAddDialog = true }
            ) {
                Text(
                    text = "Un espacio en blanco para hoy",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Toca aquí o elige una idea rápida abajo para colocar un gesto amable en tu día.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredItems.forEach { item ->
                    val accent = if (item.isVulnerableWindow) colors.amberAccent else colors.jadePrimary

                    BrujulaSurface(
                        borderColor = if (item.isVulnerableWindow && !item.completed) {
                            colors.amberAccent.copy(alpha = 0.38f)
                        } else {
                            colors.borderHairline.copy(alpha = 0.50f)
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Completado: se ve de 26 dp y se toca en 48 dp. La diana sobresale
                            // del círculo sin mover el resto de la tarjeta.
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(26.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .requiredSize(48.dp)
                                        .clip(CircleShape)
                                        .toggleable(
                                            value = item.completed,
                                            role = Role.Checkbox,
                                            onValueChange = {
                                                haptics.confirm()
                                                onToggleCompleted(item)
                                            }
                                        )
                                        .semantics { contentDescription = "Hecho: ${item.title}" }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .background(
                                                if (item.completed) colors.jadePrimary else colors.surfaceSubtle,
                                                CircleShape
                                            )
                                            .border(
                                                1.dp,
                                                if (item.completed) colors.jadePrimary else accent.copy(alpha = 0.65f),
                                                CircleShape
                                            )
                                    ) {
                                        if (item.completed) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = if (colors.isDark) colors.canvas else androidx.compose.ui.graphics.Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "Cambiar la hora"
                                        ) { editingTimeItemId = item.id }
                                ) {
                                    Text(
                                        text = "${item.timeLabel} · ${item.timeBlock.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (item.completed) colors.inkMuted else accent
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = colors.inkMuted.copy(alpha = 0.7f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDecoration = if (item.completed) {
                                            TextDecoration.LineThrough
                                        } else {
                                            TextDecoration.None
                                        }
                                    ),
                                    color = if (item.completed) colors.inkMuted else colors.inkPrimary
                                )

                                if (item.chosenAlternative.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.chosenAlternative,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (item.isVulnerableWindow && !item.completed) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AlertHintLine(
                                        hint = alertHintFor(item.timeLabel, state.settings, canNotify)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BrujulaTagPill(
                                            label = "Preparar plan B",
                                            selected = true,
                                            accentColor = colors.amberAccent,
                                            washColor = colors.amberWash,
                                            icon = Icons.Outlined.WbTwilight,
                                            onClick = { onTriggerVulnerableSlot(item) }
                                        )
                                        BrujulaTagPill(
                                            label = "Sentir",
                                            selected = false,
                                            onClick = onNavigateToCheckIn
                                        )
                                    }
                                }
                            }

                            // Igual que el círculo: 28 dp a la vista, 48 dp al tacto.
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(28.dp)
                            ) {
                                IconButton(
                                    onClick = { onDeleteItem(item.id) },
                                    modifier = Modifier.requiredSize(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Quitar ${item.title}",
                                        tint = colors.inkMuted.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inspiración de un toque (sin esfuerzo mental)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Ideas de un toque",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted,
                modifier = Modifier.padding(start = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickAnchors.forEach { idea ->
                    BrujulaTagPill(
                        label = idea.label,
                        icon = Icons.Outlined.Add,
                        onClick = {
                            haptics.confirm()
                            onSavePlanItem(
                                0L,
                                idea.label,
                                idea.block,
                                idea.hour,
                                idea.vulnerable,
                                idea.alternative
                            )
                            askForAlertsIfNeeded(idea.vulnerable)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showAddDialog) {
        AddPlanAnchorDialog(
            settings = state.settings,
            canNotify = canNotify,
            permissionPending = needsNotificationPermissionRequest(context),
            onDismiss = { showAddDialog = false },
            onConfirm = { title, block, hour, vulnerable, alternative ->
                onSavePlanItem(0L, title, block, hour, vulnerable, alternative)
                showAddDialog = false
                askForAlertsIfNeeded(vulnerable)
            }
        )
    }

    val editingItem = state.dayPlan.firstOrNull { it.id == editingTimeItemId }
    if (editingItem != null) {
        AnchorTimePickerDialog(
            initial = PlanTime.parse(editingItem.timeLabel)
                ?: PlanTime.parse(editingItem.timeBlock.hoursHint)
                ?: LocalTime.of(22, 0),
            onDismiss = { editingTimeItemId = null },
            onConfirm = { time ->
                onSavePlanItem(
                    editingItem.id,
                    editingItem.title,
                    PlanTime.blockFor(time),
                    PlanTime.format(time),
                    editingItem.isVulnerableWindow,
                    editingItem.chosenAlternative
                )
                editingTimeItemId = null
                askForAlertsIfNeeded(editingItem.isVulnerableWindow)
            }
        )
    }
}

@Composable
private fun AlertHintLine(hint: AlertHint) {
    val colors = BrujulaDesign.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (hint.willNotify) {
                Icons.Outlined.NotificationsNone
            } else {
                Icons.Outlined.NotificationsOff
            },
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = hint.text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnchorTimePickerDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    // Siempre en 24 h: es como la app escribe las horas, y cabe en pantallas estrechas.
    val pickerState = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "¿A qué hora?",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) }
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DayHorizonArcCanvas(items: List<DayPlanItem>) {
    val colors = BrujulaDesign.colors

    BrujulaSurface(
        containerColor = colors.surfaceElevated,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            val padX = 16.dp.toPx()
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val baseLineY = size.height * 0.78f
            val arcAmplitude = size.height * 0.52f

            // Curva suave del horizonte diario
            val arcPath = Path()
            val fillPath = Path()
            val steps = 48
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = padX + usableW * t
                val y = baseLineY - sin(t * Math.PI).toFloat() * arcAmplitude
                if (i == 0) {
                    arcPath.moveTo(x, y)
                    fillPath.moveTo(x, baseLineY)
                    fillPath.lineTo(x, y)
                } else {
                    arcPath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(padX + usableW, baseLineY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.jadePrimary.copy(alpha = 0.16f),
                        colors.jadePrimary.copy(alpha = 0.0f)
                    )
                )
            )
            drawPath(
                path = arcPath,
                color = colors.jadePrimary.copy(alpha = 0.55f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Puntos luminosos por cada ancla del día
            items.forEachIndexed { idx, item ->
                val baseT = when (item.timeBlock) {
                    DayTimeBlock.MORNING -> 0.18f
                    DayTimeBlock.AFTERNOON -> 0.44f
                    DayTimeBlock.NIGHT -> 0.72f
                    DayTimeBlock.LATE_NIGHT -> 0.90f
                }
                val jitter = ((idx % 3) - 1) * 0.035f
                val t = (baseT + jitter).coerceIn(0.06f, 0.94f)
                val px = padX + usableW * t
                val py = baseLineY - sin(t * Math.PI).toFloat() * arcAmplitude
                val dotColor = when {
                    item.completed -> colors.jadePrimary
                    item.isVulnerableWindow -> colors.amberAccent
                    else -> colors.petroleumAccent
                }

                drawCircle(
                    color = dotColor.copy(alpha = 0.24f),
                    radius = 10.dp.toPx(),
                    center = Offset(px, py)
                )
                drawCircle(
                    color = dotColor,
                    radius = 4.6.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
private fun AddPlanAnchorDialog(
    settings: JitaiExperimentalSettings,
    canNotify: Boolean,
    permissionPending: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        block: DayTimeBlock,
        hourLabel: String,
        vulnerable: Boolean,
        alternative: String
    ) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf(DayTimeBlock.NIGHT) }
    var hourLabel by rememberSaveable { mutableStateOf(DayTimeBlock.NIGHT.hoursHint) }
    var vulnerable by rememberSaveable { mutableStateOf(false) }
    var alternative by rememberSaveable { mutableStateOf("") }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val colors = BrujulaDesign.colors

    if (showTimePicker) {
        AnchorTimePickerDialog(
            initial = PlanTime.parse(hourLabel) ?: LocalTime.of(22, 0),
            onDismiss = { showTimePicker = false },
            onConfirm = { time ->
                hourLabel = PlanTime.format(time)
                block = PlanTime.blockFor(time)
                showTimePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Nueva ancla",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Qué momento quieres cuidar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DayTimeBlock.entries.forEach { b ->
                        BrujulaTagPill(
                            label = b.label,
                            selected = block == b,
                            onClick = {
                                block = b
                                hourLabel = b.hoursHint
                            }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Cambiar la hora"
                        ) { showTimePicker = true }
                        .padding(vertical = 12.dp, horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Hora",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = hourLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.jadePrimary
                    )
                }

                OutlinedTextField(
                    value = alternative,
                    onValueChange = { alternative = it },
                    label = { Text("Alternativa amable (plan B)") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = vulnerable,
                            role = Role.Checkbox,
                            onValueChange = { vulnerable = it }
                        )
                ) {
                    Checkbox(checked = vulnerable, onCheckedChange = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Es un momento más sensible para mí",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }

                if (vulnerable) {
                    AlertHintLine(
                        hint = alertHintFor(hourLabel, settings, canNotify, permissionPending)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(title, block, hourLabel, vulnerable, alternative)
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
