package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.CustomVoiceConfig
import com.example.core.CustomVoiceProvider
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.OverlordCrimsonContainer
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.VerifyAmber
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomVoiceSettingsTab(
    initialConfig: CustomVoiceConfig,
    testing: Boolean,
    testStatus: String?,
    testSuccess: Boolean?,
    onTest: (CustomVoiceConfig) -> Unit,
    onSave: (CustomVoiceConfig) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var showKey by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    val statusColor = when {
        draft.enabled && draft.isConfigured -> ApprovedLime
        draft.enabled && !draft.isConfigured -> VerifyAmber
        else -> ResearchCyan
    }
    val statusText = when {
        draft.enabled && draft.isConfigured ->
            "VOZ PERSONALIZADA LISTA · ${draft.provider.shortLabel.uppercase()}"
        draft.enabled && !draft.isConfigured ->
            "FALTA URL HTTPS${if (draft.provider.keyRequired) " O CLAVE" else ""}"
        else -> "USANDO VOZ INTEGRADA DEL TELÉFONO"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Status banner
        Surface(
            shape = CutCornerShape(6.dp),
            color = statusColor.copy(alpha = 0.14f),
            border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.55f)),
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
                        .background(statusColor),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Enable toggle
        Surface(
            shape = CutCornerShape(8.dp),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
            border = BorderStroke(0.8.dp, GlassTopHighlight),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Usar voz clonada personalizada",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Si el servidor no responde, JARVIS usa la voz del teléfono como respaldo automático.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = draft.enabled,
                    onCheckedChange = { draft = draft.copy(enabled = it) },
                    modifier = Modifier.testTag("custom_voice_enabled_switch"),
                )
            }
        }

        // Provider selector
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomVoiceProvider.entries.forEach { provider ->
                FilterChip(
                    selected = draft.provider == provider,
                    onClick = {
                        draft = draft.copy(
                            provider = provider,
                            endpoint = if (draft.endpoint.isBlank() ||
                                CustomVoiceProvider.entries.any { it.defaultEndpoint == draft.endpoint }
                            ) {
                                provider.defaultEndpoint
                            } else {
                                draft.endpoint
                            },
                            model = provider.defaultModel,
                        )
                    },
                    label = { Text(provider.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EditorialGold.copy(alpha = 0.22f),
                        selectedLabelColor = EditorialGold,
                    ),
                    modifier = Modifier.testTag("voice_provider_${provider.name}"),
                )
            }
        }

        Text(
            text = draft.provider.description,
            style = MaterialTheme.typography.bodySmall,
            color = ResearchCyan,
        )

        // Endpoint URL
        OutlinedTextField(
            value = draft.endpoint,
            onValueChange = { draft = draft.copy(endpoint = it) },
            label = { Text("URL HTTPS del endpoint TTS") },
            placeholder = { Text(draft.provider.endpointHint) },
            singleLine = true,
            shape = CutCornerShape(8.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_voice_endpoint_input"),
        )

        // Voice ID
        OutlinedTextField(
            value = draft.voiceId,
            onValueChange = { draft = draft.copy(voiceId = it) },
            label = {
                Text(
                    if (draft.provider == CustomVoiceProvider.ELEVENLABS) {
                        "ID de voz"
                    } else {
                        "ID de voz (opcional)"
                    },
                )
            },
            placeholder = {
                Text(
                    when (draft.provider) {
                        CustomVoiceProvider.GEA_STUDIO -> "ej. jarvis_es"
                        CustomVoiceProvider.OPENAI_COMPATIBLE -> "ej. onyx"
                        CustomVoiceProvider.ELEVENLABS -> "ej. pNInz6obpgDQGcFmaJgB"
                    },
                )
            },
            singleLine = true,
            shape = CutCornerShape(8.dp),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = null,
                    tint = ResearchCyan,
                    modifier = Modifier.size(18.dp),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_voice_id_input"),
        )

        // API Key (optional for GEA Voice Studio)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft.apiKey,
                onValueChange = { draft = draft.copy(apiKey = it) },
                label = {
                    Text(
                        if (draft.provider.keyRequired) "Clave API de voz" else "Clave API (opcional)",
                    )
                },
                placeholder = { Text("Bearer token o xi-api-key") },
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
                        modifier = Modifier.testTag("custom_voice_toggle_key"),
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
                    .weight(1f)
                    .testTag("custom_voice_key_input"),
            )
            OutlinedButton(
                onClick = {
                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                    if (pasted.isNotBlank()) draft = draft.copy(apiKey = pasted)
                },
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.7f)),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("custom_voice_paste_key"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentPaste,
                    contentDescription = "Pegar clave de voz",
                    tint = ResearchCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Speech speed slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Velocidad de lectura",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = String.format(Locale.US, "%.2fx", draft.speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = EditorialGold,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = draft.speed,
                onValueChange = { draft = draft.copy(speed = it.coerceIn(0.7f, 1.4f)) },
                valueRange = 0.7f..1.4f,
                modifier = Modifier.testTag("custom_voice_speed_slider"),
            )
        }

        // Expandable model field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CutCornerShape(6.dp))
                .clickable { showAdvanced = !showAdvanced }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Ajustes avanzados (modelo TTS)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (showAdvanced) "Ocultar ajustes avanzados" else "Mostrar ajustes avanzados",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = showAdvanced) {
            OutlinedTextField(
                value = draft.model,
                onValueChange = { draft = draft.copy(model = it) },
                label = { Text("Modelo TTS (opcional)") },
                placeholder = { Text(draft.provider.defaultModel.ifBlank { "ej. openvoice-v2" }) },
                singleLine = true,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_voice_model_input"),
            )
        }

        Text(
            text = "Tu URL y clave se guardan únicamente en este teléfono. Cuando despliegues gea-voice-studio con POST /v1/tts, pega su URL aquí.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!testStatus.isNullOrBlank()) {
            val statusTint = when (testSuccess) {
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
                border = BorderStroke(0.9.dp, statusTint.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = testStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusTint,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // Test audio button
        OutlinedButton(
            onClick = { onTest(draft) },
            enabled = !testing && draft.isConfigured,
            shape = CutCornerShape(8.dp),
            border = BorderStroke(1.dp, ResearchCyan.copy(alpha = if (draft.isConfigured) 0.7f else 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("custom_voice_test_button"),
        ) {
            if (testing) {
                CircularProgressIndicator(
                    color = ResearchCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.VolumeUp,
                    contentDescription = null,
                    tint = if (draft.isConfigured) ResearchCyan else Color.Gray,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (testing) "GENERANDO MUESTRA..." else "PROBAR VOZ",
                color = if (draft.isConfigured) ResearchCyan else Color.Gray,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (draft.endpoint.isNotBlank() || draft.apiKey.isNotBlank() || draft.voiceId.isNotBlank()) {
                TextButton(
                    onClick = {
                        draft = CustomVoiceConfig()
                        onClear()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("custom_voice_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = OverlordCrimson,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Restablecer", color = OverlordCrimson)
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("custom_voice_cancel_button"),
            ) {
                Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        GradientPrimaryButton(
            text = "GUARDAR VOZ",
            onClick = { onSave(draft) },
            modifier = Modifier.testTag("custom_voice_save_button"),
        )
    }
}
