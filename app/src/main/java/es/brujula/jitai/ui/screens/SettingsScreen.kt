package es.brujula.jitai.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaGhostButton
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.BrujulaTagPill
import es.brujula.jitai.core.model.ThemePreference
import es.brujula.jitai.core.privacy.isDeviceSecure
import es.brujula.jitai.ui.BrujulaUiState
import es.brujula.jitai.ui.components.BrujulaLinkRow
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: BrujulaUiState,
    onSaveExperimentalRules: (
        cravingThreshold: Int,
        controlThreshold: Int,
        maxDailyNotifications: Int,
        quietStartHour: Int,
        quietEndHour: Int
    ) -> Unit,
    onToggleDiscreetMode: (Boolean) -> Unit,
    onToggleScreenShield: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleOptionalGps: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleLargeText: (Boolean) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onTestNeutralNotification: () -> Unit,
    onResumeFourHourPause: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDesign: () -> Unit,
    onOpenTour: () -> Unit,
    onOpenWhy: () -> Unit,
    onRestartShowcase: () -> Unit,
    onWipeAllLocalData: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val context = LocalContext.current

    // Se vuelve a mirar al regresar: puede venir de poner el PIN en los ajustes del teléfono.
    var deviceSecure by remember { mutableStateOf(isDeviceSecure(context)) }
    LifecycleResumeEffect(Unit) {
        deviceSecure = isDeviceSecure(context)
        onPauseOrDispose { }
    }

    var expandSensitivity by rememberSaveable { mutableStateOf(false) }
    var confirmWipeDialog by rememberSaveable { mutableStateOf(false) }
    var confirmRestartDialog by rememberSaveable { mutableStateOf(false) }

    var cravingThreshold by rememberSaveable(state.settings.cravingThreshold) {
        mutableIntStateOf(state.settings.cravingThreshold)
    }
    var controlThreshold by rememberSaveable(state.settings.controlThreshold) {
        mutableIntStateOf(state.settings.controlThreshold)
    }
    var maxDaily by rememberSaveable(state.settings.maxDailyNotifications) {
        mutableIntStateOf(state.settings.maxDailyNotifications)
    }
    var quietStart by rememberSaveable(state.settings.quietHoursStartHour) {
        mutableIntStateOf(state.settings.quietHoursStartHour)
    }
    var quietEnd by rememberSaveable(state.settings.quietHoursEndHour) {
        mutableIntStateOf(state.settings.quietHoursEndHour)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onToggleOptionalGps(granted)
    }

    val isPaused = state.settings.pausedUntilMillis > System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Ajustes",
            subtitle = "Todo permanece únicamente en tu teléfono."
        )

        // 1. Aspecto y comodidad visual
        BrujulaSurface(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "Aspecto",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePreference.entries.forEach { pref ->
                    BrujulaTagPill(
                        label = pref.label,
                        selected = state.settings.themePreference == pref,
                        onClick = { onSelectTheme(pref) }
                    )
                }
            }

            QuietSettingRow(
                title = "Modo discreto",
                subtitle = "Textos neutros en pantalla y avisos",
                checked = state.settings.discreetModeEnabled,
                onCheckedChange = onToggleDiscreetMode
            )

            QuietSettingRow(
                title = "Respuesta háptica sutil",
                subtitle = "Vibración suave al deslizar o respirar",
                checked = state.settings.hapticsEnabled,
                onCheckedChange = onToggleHaptics
            )

            QuietSettingRow(
                title = "Tipografía más amplia",
                subtitle = "Mayor cuerpo de lectura",
                checked = state.settings.largeTextEnabled,
                onCheckedChange = onToggleLargeText,
                showTopDivider = true
            )
        }

        // 2. Privacidad y permisos opcionales
        BrujulaSurface(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "Avisos y privacidad",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )

            QuietSettingRow(
                title = "Avisos suaves",
                subtitle = "Máximo ${state.settings.maxDailyNotifications} al día, sin insistencia",
                checked = state.settings.notificationsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggleNotifications(enabled)
                    }
                },
                showTopDivider = false
            )

            QuietSettingRow(
                title = "Ubicación local opcional",
                subtitle = "Solo para tus espacios configurados",
                checked = state.settings.optionalGpsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        onToggleOptionalGps(false)
                    }
                }
            )

            QuietSettingRow(
                title = "Proteger la pantalla",
                subtitle = "Sin capturas ni vista previa en recientes",
                checked = state.settings.screenShieldEnabled,
                onCheckedChange = onToggleScreenShield
            )

            QuietSettingRow(
                title = "Pedir desbloqueo al entrar",
                subtitle = if (deviceSecure) {
                    "Con tu huella, tu cara o el PIN del teléfono"
                } else {
                    "Antes pon un bloqueo de pantalla en el teléfono"
                },
                checked = state.settings.appLockEnabled && deviceSecure,
                onCheckedChange = onToggleAppLock,
                enabled = deviceSecure
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrujulaTagPill(
                    label = "Probar aviso discreto",
                    icon = Icons.Outlined.NotificationsNone,
                    onClick = onTestNeutralNotification
                )
                if (isPaused) {
                    BrujulaTagPill(
                        label = "Quitar pausa de 4 h",
                        selected = true,
                        onClick = onResumeFourHourPause
                    )
                }
            }
        }

        // 3. Sensibilidad del motor JITAI (plegada por defecto para evitar ruido)
        BrujulaSurface(
            contentPadding = PaddingValues(20.dp),
            onClick = { expandSensitivity = !expandSensitivity }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sensibilidad del acompañamiento",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Umbrales experimentales y horas de silencio",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
                Icon(
                    imageVector = if (expandSensitivity) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = colors.inkMuted
                )
            }

            AnimatedVisibility(visible = expandSensitivity) {
                Column(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Estos valores son configuraciones personales y experimentales, no criterios diagnósticos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )

                    Column {
                        Text(
                            text = "Ofrecer apoyo a partir de impulso: $cravingThreshold / 10",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkPrimary
                        )
                        Slider(
                            value = cravingThreshold.toFloat(),
                            onValueChange = { cravingThreshold = it.roundToInt().coerceIn(5, 9) },
                            valueRange = 5f..9f,
                            steps = 3
                        )
                    }

                    Column {
                        Text(
                            text = "Ofrecer apoyo si el margen baja a: $controlThreshold / 10",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkPrimary
                        )
                        Slider(
                            value = controlThreshold.toFloat(),
                            onValueChange = { controlThreshold = it.roundToInt().coerceIn(1, 5) },
                            valueRange = 1f..5f,
                            steps = 3
                        )
                    }

                    Column {
                        Text(
                            text = "Tope diario de avisos: $maxDaily",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkPrimary
                        )
                        Slider(
                            value = maxDaily.toFloat(),
                            // Uno o dos: para no recibir ninguno está el interruptor de avisos.
                            onValueChange = { maxDaily = it.roundToInt().coerceIn(1, 2) },
                            valueRange = 1f..2f,
                            steps = 0
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Silencio desde ${"%02d:00".format(quietStart)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Slider(
                                value = quietStart.toFloat(),
                                onValueChange = { quietStart = it.roundToInt().coerceIn(0, 23) },
                                valueRange = 0f..23f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hasta ${"%02d:00".format(quietEnd)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Slider(
                                value = quietEnd.toFloat(),
                                onValueChange = { quietEnd = it.roundToInt().coerceIn(0, 23) },
                                valueRange = 0f..23f
                            )
                        }
                    }

                    BrujulaPrimaryButton(
                        text = "Guardar sensibilidad",
                        onClick = {
                            onSaveExperimentalRules(
                                cravingThreshold,
                                controlThreshold,
                                maxDaily,
                                quietStart,
                                quietEnd
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Datos locales y borrado completo
        BrujulaSurface(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "Tus datos",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sin cuentas ni nube. Puedes preparar una página para llevar a consulta o vaciar la aplicación cuando quieras.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
            if (state.settings.showcaseDataActive) {
                Spacer(modifier = Modifier.height(10.dp))
                ShowcaseDataNote()
            }
            Spacer(modifier = Modifier.height(14.dp))

            BrujulaGhostButton(
                text = "Resumen para enfermería",
                icon = Icons.Outlined.Description,
                onClick = onOpenSummary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            BrujulaGhostButton(
                text = "Reiniciar la demostración",
                icon = Icons.Outlined.Replay,
                onClick = { confirmRestartDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            BrujulaGhostButton(
                text = "Borrar todos mis datos",
                icon = Icons.Outlined.DeleteOutline,
                accentColor = colors.coralAccent,
                onClick = { confirmWipeDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 5. Qué es esto y cómo decide: lo que busca quien llega de visita
        BrujulaSurface(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "Sobre Brújula",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            BrujulaLinkRow(
                title = "Ver cómo funciona",
                subtitle = "Un recorrido de un minuto",
                icon = Icons.Outlined.PlayArrow,
                onClick = onOpenTour
            )
            BrujulaLinkRow(
                title = "Por qué decide lo que decide",
                subtitle = "Las reglas y cada decisión, a la vista",
                icon = Icons.Outlined.Visibility,
                onClick = onOpenWhy,
                showTopDivider = true
            )
            BrujulaLinkRow(
                title = "Diseño y evidencia",
                subtitle = "De la propuesta académica a la app, con sus límites",
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                onClick = onOpenDesign,
                showTopDivider = true
            )
            BrujulaLinkRow(
                title = "Acerca de este prototipo",
                subtitle = "Qué es, qué no es y qué hace con tus datos",
                icon = Icons.Outlined.Info,
                onClick = onOpenAbout,
                showTopDivider = true
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (confirmRestartDialog) {
        AlertDialog(
            onDismissRequest = { confirmRestartDialog = false },
            title = { Text("¿Reiniciar la demostración?") },
            text = {
                Text(
                    text = "Se borrará lo que haya ahora, también lo que hayas anotado tú, y volverán " +
                        "las tres semanas inventadas del principio.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRestartShowcase()
                        confirmRestartDialog = false
                    }
                ) {
                    Text("Reiniciar", color = colors.coralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestartDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (confirmWipeDialog) {
        AlertDialog(
            onDismissRequest = { confirmWipeDialog = false },
            title = { Text("¿Borrar todos los datos?") },
            text = {
                Text(
                    text = "Se eliminarán tus registros, espacios, plan del día, reflexiones y preferencias guardadas en este teléfono.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onWipeAllLocalData()
                        confirmWipeDialog = false
                    }
                ) {
                    Text("Borrar todo", color = colors.coralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipeDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun QuietSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showTopDivider: Boolean = true,
    enabled: Boolean = true
) {
    val colors = BrujulaDesign.colors
    if (showTopDivider) {
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.45f), thickness = 0.6.dp)
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        // El interruptor solo dibuja: quien responde al toque es la fila entera.
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}
