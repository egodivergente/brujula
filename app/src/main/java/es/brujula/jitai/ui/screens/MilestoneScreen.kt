package es.brujula.jitai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaPrecisionScale
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.BrujulaTagPill
import es.brujula.jitai.core.model.LookbackCalendar
import es.brujula.jitai.core.model.ProgramCheckpoints
import es.brujula.jitai.ui.BrujulaUiState
import es.brujula.jitai.ui.MilestoneAnswers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Spanish = Locale("es", "ES")
private val ShortDay = DateTimeFormatter.ofPattern("d MMM", Spanish)
private val SpokenDay = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Spanish)
private val WeekdayInitials = listOf("L", "M", "X", "J", "V", "S", "D")

/**
 * Un alto en el camino: las semanas 0, 6 y 12. Los días se recuerdan sobre un calendario, pero
 * solo se guarda cuántos fueron, nunca cuáles.
 *
 * Nada se da por contestado: sin tocar los días y los episodios no se puede guardar, y cero
 * tiene su propio botón.
 */
@Composable
fun MilestoneScreen(
    state: BrujulaUiState,
    checkpointWeek: Int,
    onSave: (MilestoneAnswers) -> Unit
) {
    val colors = BrujulaDesign.colors
    val saved = remember(checkpointWeek) {
        state.milestones.firstOrNull { it.checkpointWeek == checkpointWeek }
    }
    val today = remember { LocalDate.now() }
    // Al corregir uno ya guardado, los 30 días siguen siendo los de entonces.
    val lastDay = remember(saved) {
        saved?.let { Instant.ofEpochMilli(it.timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate() } ?: today
    }

    // Nulo = calendario sin tocar. Vacío = «ningún día», que también es una respuesta.
    var markedDays by rememberSaveable { mutableStateOf<Set<Long>?>(null) }
    var episodes by rememberSaveable { mutableStateOf(saved?.lossOfControlEpisodes) }
    var definition by rememberSaveable { mutableStateOf(state.settings.lossOfControlDefinition) }
    var wellbeing by rememberSaveable { mutableIntStateOf(saved?.wellbeingScore ?: 5) }
    var goalAttainment by rememberSaveable { mutableIntStateOf(saved?.goalAttainmentScore ?: 5) }
    var note by rememberSaveable { mutableStateOf(saved?.reflectionNote.orEmpty()) }

    val days = markedDays?.size ?: saved?.daysUsedLastMonth

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = ProgramCheckpoints.titleOf(checkpointWeek),
            subtitle = "Piensa en los últimos 30 días, sin prisa y sin juicio."
        )

        BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Días con consumo",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Text(
                text = "Del ${ShortDay.format(LookbackCalendar.firstDay(lastDay))} al ${ShortDay.format(lastDay).removeSuffix(".")}. " +
                    "Se guarda cuántos, no cuáles.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            LookbackCalendarGrid(
                lastDay = lastDay,
                today = today,
                marked = markedDays.orEmpty(),
                onToggle = { epochDay ->
                    val current = markedDays.orEmpty()
                    markedDays = if (epochDay in current) current - epochDay else current + epochDay
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        days == null -> "Sin contestar"
                        markedDays == null -> "${countOf(days, "día")} la última vez"
                        else -> countOf(days, "día")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (days == null) colors.inkMuted else colors.inkPrimary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                BrujulaTagPill(
                    label = "Ningún día",
                    selected = markedDays?.isEmpty() == true,
                    onClick = { markedDays = emptySet() }
                )
            }
        }

        BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Veces que perdiste el control",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Text(
                text = "Lo que cuenta lo decides tú. Tu definición no sale en el resumen.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = definition,
                onValueChange = { definition = it },
                label = { Text("Para mí, perder el control es") },
                placeholder = { Text("Seguir más horas de las que quería") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            EpisodeCounter(episodes = episodes, onChange = { episodes = it })
        }

        BrujulaSurface(modifier = Modifier.fillMaxWidth()) {
            BrujulaPrecisionScale(
                title = "Bienestar",
                value = wellbeing,
                onValueChange = { wellbeing = it },
                minAnchorLabel = "Muy bajo",
                maxAnchorLabel = "Muy bueno",
                accentColor = colors.petroleumAccent,
                showNumericBadge = true
            )
            Spacer(modifier = Modifier.height(18.dp))
            BrujulaPrecisionScale(
                title = "Cerca de mi meta",
                subtitle = state.settings.programGoal.title,
                value = goalAttainment,
                onValueChange = { goalAttainment = it },
                minAnchorLabel = "Lejos",
                maxAnchorLabel = "Muy cerca",
                accentColor = colors.jadePrimary,
                showNumericBadge = true
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Una nota para ti (opcional)") },
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )

        val answeredDays = days
        val answeredEpisodes = episodes
        BrujulaPrimaryButton(
            text = when {
                answeredDays == null -> "Faltan los días"
                answeredEpisodes == null -> "Faltan las veces"
                else -> "Guardar"
            },
            enabled = answeredDays != null && answeredEpisodes != null,
            onClick = {
                if (answeredDays != null && answeredEpisodes != null) {
                    onSave(
                        MilestoneAnswers(
                            checkpointWeek = checkpointWeek,
                            daysUsed = answeredDays,
                            lossOfControlEpisodes = answeredEpisodes,
                            lossOfControlDefinition = definition,
                            wellbeing = wellbeing,
                            goalAttainment = goalAttainment,
                            note = note
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun LookbackCalendarGrid(
    lastDay: LocalDate,
    today: LocalDate,
    marked: Set<Long>,
    onToggle: (epochDay: Long) -> Unit
) {
    val colors = BrujulaDesign.colors
    val weeks = remember(lastDay) { LookbackCalendar.weeks(lastDay) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.clearAndSetSemantics { }) {
            WeekdayInitials.forEach { initial ->
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        weeks.forEach { week ->
            Row {
                week.forEach { day ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                isToday = day == today,
                                isMarked = day.toEpochDay() in marked,
                                onToggle = { onToggle(day.toEpochDay()) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    isToday: Boolean,
    isMarked: Boolean,
    onToggle: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    val spoken = remember(day) { SpokenDay.format(day) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .toggleable(value = isMarked, role = Role.Checkbox) {
                haptics.tick()
                onToggle()
            }
            .semantics { contentDescription = if (isToday) "Hoy, $spoken" else spoken }
            .padding(2.dp)
            .background(
                color = if (isMarked) colors.petroleumAccent.copy(alpha = 0.24f) else colors.surfaceElevated,
                shape = CircleShape
            )
            .border(
                width = if (isMarked || isToday) 1.4.dp else 0.6.dp,
                color = when {
                    isMarked -> colors.petroleumAccent
                    isToday -> colors.borderStrong
                    else -> colors.borderHairline.copy(alpha = 0.55f)
                },
                shape = CircleShape
            )
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isMarked) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isMarked) colors.inkPrimary else colors.inkSecondary,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/** Sin contestar no es cero: el primer toque en «menos» es el que lo deja en cero. */
@Composable
private fun EpisodeCounter(episodes: Int?, onChange: (Int) -> Unit) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (episodes == null) "Sin contestar" else countOf(episodes, "vez", "veces"),
            style = MaterialTheme.typography.titleSmall,
            color = if (episodes == null) colors.inkMuted else colors.inkPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        OutlinedIconButton(
            onClick = {
                haptics.tick()
                onChange(((episodes ?: 0) - 1).coerceAtLeast(0))
            },
            enabled = episodes != 0
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = if (episodes == null) "Ninguna vez" else "Una menos")
        }
        OutlinedIconButton(
            onClick = {
                haptics.tick()
                onChange((episodes ?: 0) + 1)
            }
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Una más")
        }
    }
}

private fun countOf(count: Int, one: String, many: String = one + "s"): String =
    "$count ${if (count == 1) one else many}"
