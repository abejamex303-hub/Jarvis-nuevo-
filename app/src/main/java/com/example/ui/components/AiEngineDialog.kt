package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SecondaryAiConfig
import com.example.core.SecondaryProvider
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.OverlordCrimsonContainer
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.SurfaceCardSolid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiEngineDialog(
    initialConfig: SecondaryAiConfig,
    primaryAvailable: Boolean,
    testing: Boolean,
    testStatus: String?,
    testSuccess: Boolean?,
    onDismiss: () -> Unit,
    onTest: (SecondaryAiConfig) -> Unit,
    onSave: (SecondaryAiConfig) -> Unit,
    onClearKey: () -> Unit,
) {
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var showKey by remember { mutableStateOf(false) }

    // Sync key clearing triggered from ViewModel
    LaunchedEffect(initialConfig.apiKey) {
        if (initialConfig.apiKey.isEmpty() && draft.apiKey.isNotEmpty()) {
            draft = draft.copy(apiKey = "", preferSecondary = false)
        }
    }

    val dialogShape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 4.dp, bottomStart = 4.dp)
    val bannerColor = when {
        draft.isConfigured && draft.preferSecondary -> ResearchCyan
        draft.isConfigured && draft.autoFallback -> ApprovedLime
        primaryAvailable -> ApprovedLime
        else -> OverlordCrimson
    }
    val bannerText = when {
        draft.isConfigured && draft.preferSecondary -> "PRIORIDAD: ${draft.provider.label.uppercase()}"
        draft.isConfigured && draft.autoFallback && primaryAvailable -> "MODO DUAL: FIREBASE + ${draft.provider.label.uppercase()}"
        draft.isConfigured && !primaryAvailable -> "ACTIVO: ${draft.provider.label.uppercase()}"
        primaryAvailable -> "SOLO FIREBASE IA (SIN RESPALDO)"
        else -> "SIN MOTOR DE IA ACTIVO"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = dialogShape,
                color = SurfaceCardSolid,
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(EditorialGold.copy(alpha = 0.85f), GlassTopHighlight, ResearchCyan.copy(alpha = 0.5f), GlassBottomFade),
                        ),
                        shape = dialogShape,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionEyebrow("MOTORES DE IA", accent = EditorialGold)
                            Text(
                                text = "Configurar motor secundario",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("ai_dialog_close"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar configuración",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Active status banner
                    Surface(
                        shape = CutCornerShape(6.dp),
                        color = bannerColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.9.dp, bannerColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(bannerColor),
                            )
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = bannerColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Text(
                        text = "Usá un proveedor compatible con OpenAI para seguir redactando si Firebase agota tokens o falla App Check en el APK instalado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Provider selector
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SecondaryProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = draft.provider == provider,
                                onClick = {
                                    draft = if (provider == SecondaryProvider.CUSTOM) {
                                        draft.copy(provider = provider)
                                    } else {
                                        draft.copy(
                                            provider = provider,
                                            endpoint = provider.defaultEndpoint,
                                            model = provider.defaultModel,
                                        )
                                    }
                                },
                                label = { Text(provider.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EditorialGold.copy(alpha = 0.2f),
                                    selectedLabelColor = EditorialGold,
                                ),
                                modifier = Modifier.testTag("ai_provider_${provider.name}"),
                            )
                        }
                    }

                    Text(
                        text = draft.provider.hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = ResearchCyan,
                    )

                    // Endpoint URL
                    OutlinedTextField(
                        value = draft.endpoint,
                        onValueChange = { draft = draft.copy(endpoint = it) },
                        label = { Text("URL HTTPS del endpoint") },
                        placeholder = { Text("https://api.groq.com/openai/v1/chat/completions") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_endpoint_input"),
                    )

                    // Model name
                    OutlinedTextField(
                        value = draft.model,
                        onValueChange = { draft = draft.copy(model = it) },
                        label = { Text("Modelo") },
                        placeholder = { Text("llama-3.3-70b-versatile") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_model_input"),
                    )

                    // API key with visibility toggle
                    OutlinedTextField(
                        value = draft.apiKey,
                        onValueChange = { draft = draft.copy(apiKey = it) },
                        label = { Text("Clave API (solo en tu teléfono)") },
                        placeholder = { Text("Pega tu clave aquí") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = EditorialGold,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showKey = !showKey },
                                modifier = Modifier.testTag("ai_toggle_key_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showKey) "Ocultar clave" else "Mostrar clave",
                                )
                            }
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_key_input"),
                    )

                    Text(
                        text = "Tu clave se guarda únicamente de forma local en este dispositivo y no se sube a ningún servidor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Auto fallback toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Respaldo automático",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Si Firebase falla o agota tokens, cambia solo al motor secundario.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = draft.autoFallback,
                            onCheckedChange = { draft = draft.copy(autoFallback = it) },
                            modifier = Modifier.testTag("ai_auto_fallback_switch"),
                        )
                    }

                    // Prefer secondary toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Usar secundario por defecto",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Prioriza siempre el motor secundario (sin búsqueda web en vivo).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = draft.preferSecondary && draft.isConfigured,
                            onCheckedChange = { draft = draft.copy(preferSecondary = it) },
                            enabled = draft.isConfigured,
                            modifier = Modifier.testTag("ai_prefer_secondary_switch"),
                        )
                    }

                    // Connection test feedback
                    if (!testStatus.isNullOrBlank()) {
                        val statusColor = when (testSuccess) {
                            true -> ApprovedLime
                            false -> OverlordCrimson
                            null -> ResearchCyan
                        }
                        val statusBg = when (testSuccess) {
                            true -> ApprovedLime.copy(alpha = 0.12f)
                            false -> OverlordCrimsonContainer
                            null -> ResearchCyanContainer
                        }
                        Surface(
                            shape = CutCornerShape(6.dp),
                            color = statusBg,
                            border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = testStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    // Test connection button
                    OutlinedButton(
                        onClick = { onTest(draft) },
                        enabled = !testing && draft.isConfigured,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, ResearchCyan.copy(alpha = if (draft.isConfigured) 0.7f else 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_test_connection_button"),
                    ) {
                        if (testing) {
                            CircularProgressIndicator(
                                color = ResearchCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.NetworkCheck,
                                contentDescription = null,
                                tint = if (draft.isConfigured) ResearchCyan else Color.Gray,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (testing) "PROBANDO..." else "PROBAR CONEXIÓN",
                            color = if (draft.isConfigured) ResearchCyan else Color.Gray,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    // Footer actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (draft.apiKey.isNotBlank() || initialConfig.apiKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    draft = draft.copy(apiKey = "", preferSecondary = false)
                                    onClearKey()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ai_clear_key_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = OverlordCrimson,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Limpiar clave", color = OverlordCrimson)
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_cancel_button"),
                        ) {
                            Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    GradientPrimaryButton(
                        text = "GUARDAR CONFIGURACIÓN",
                        icon = Icons.Outlined.Key,
                        onClick = { onSave(draft) },
                        modifier = Modifier.testTag("ai_save_button"),
                    )
                }
            }
        }
    }
}
