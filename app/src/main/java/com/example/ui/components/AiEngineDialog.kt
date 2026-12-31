package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AiSkill
import com.example.core.CustomVoiceConfig
import com.example.core.MAX_SKILL_CHARS
import com.example.core.SecondaryAiConfig
import com.example.core.SecondaryProvider
import com.example.core.SkillScope
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.OverlordCrimsonContainer
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.SurfaceCardSolid
import com.example.ui.theme.VerifyAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiEngineDialog(
    initialConfig: SecondaryAiConfig,
    savedKeysByFamily: Map<String, String>,
    skills: List<AiSkill>,
    testing: Boolean,
    testStatus: String?,
    testSuccess: Boolean?,
    onDismiss: () -> Unit,
    onTest: (SecondaryAiConfig) -> Unit,
    onSave: (SecondaryAiConfig) -> Unit,
    onClearKey: (String) -> Unit,
    onToggleSkill: (String) -> Unit,
    onAddSkill: (String, String, SkillScope) -> Unit,
    onUpdateSkill: (String, String, String, SkillScope) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onImportSkillMarkdown: (List<Uri>) -> Unit = {},
    customVoiceConfig: CustomVoiceConfig = CustomVoiceConfig(),
    testingCustomVoice: Boolean = false,
    customVoiceTestStatus: String? = null,
    customVoiceTestSuccess: Boolean? = null,
    onTestCustomVoice: (CustomVoiceConfig) -> Unit = {},
    onSaveCustomVoice: (CustomVoiceConfig) -> Unit = {},
    onClearCustomVoice: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val skillMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onImportSkillMarkdown(uris)
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    val keyCache = remember(savedKeysByFamily) {
        androidx.compose.runtime.mutableStateMapOf(
            "GROQ" to savedKeysByFamily["GROQ"].orEmpty(),
            "GEMINI" to savedKeysByFamily["GEMINI"].orEmpty(),
        ).apply {
            this[initialConfig.provider.family] = initialConfig.apiKey
        }
    }
    var showKey by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    // Custom skill form state
    var showSkillEditor by remember { mutableStateOf(false) }
    var editingSkillId by remember { mutableStateOf<String?>(null) }
    var skillName by remember { mutableStateOf("") }
    var skillInstructions by remember { mutableStateOf("") }
    var skillScope by remember { mutableStateOf(SkillScope.CHAT_AND_MANUALS) }

    LaunchedEffect(initialConfig.apiKey, initialConfig.provider.family) {
        if (initialConfig.apiKey.isEmpty() && draft.provider.family == initialConfig.provider.family && draft.apiKey.isNotEmpty()) {
            draft = draft.copy(apiKey = "")
            keyCache[draft.provider.family] = ""
        }
    }

    val activeSkillsCount = skills.count { it.enabled }
    val dialogShape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 4.dp, bottomStart = 4.dp)
    val providerShort = draft.provider.shortLabel
    val bannerColor = if (draft.isConfigured) ApprovedLime else OverlordCrimson
    val bannerText = if (draft.isConfigured) {
        "${providerShort.uppercase()} ACTIVO · ${draft.model.uppercase()}"
    } else {
        "FALTA CLAVE API DE ${providerShort.uppercase()}"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = dialogShape,
                color = SurfaceCardSolid,
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .heightIn(max = 720.dp)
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
                            SectionEyebrow("CONFIGURACIÓN DE IA Y VOZ", accent = EditorialGold)
                            Text(
                                text = "Motores, habilidades y voz",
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

                    // 2-tab armored switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f))
                            .border(0.8.dp, GlassTopHighlight, CutCornerShape(8.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            0 to "Motores",
                            1 to "Skills ($activeSkillsCount)",
                            2 to "Voz",
                        ).forEach { (tabIdx, title) ->
                            val selected = selectedTab == tabIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .background(if (selected) EditorialGold else Color.Transparent)
                                    .clickable { selectedTab = tabIdx }
                                    .testTag("ai_dialog_tab_$tabIdx"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) EditorialGoldOn else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        // Status banner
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

                        val bothSaved = keyCache["GROQ"].orEmpty().isNotBlank() &&
                            keyCache["GEMINI"].orEmpty().isNotBlank()

                        Text(
                            text = "Elegí tu motor gratuito. Groq no pide tarjeta y da 200.000 tokens gratis por día por modelo. Si cargás Groq y Gemini, JARVIS cambia solo cuando uno se llena o se satura.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (bothSaved) {
                            Surface(
                                shape = CutCornerShape(6.dp),
                                color = ApprovedLime.copy(alpha = 0.12f),
                                border = BorderStroke(0.9.dp, ApprovedLime.copy(alpha = 0.48f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Respaldo automático activo: Groq ↔ Gemini",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApprovedLime,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }

                        // Provider model selector (Groq Gratis + Gemini)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SecondaryProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = draft.provider == provider,
                                    onClick = {
                                        keyCache[draft.provider.family] = draft.apiKey
                                        val nextKey = keyCache[provider.family].orEmpty()
                                        draft = draft.copy(
                                            provider = provider,
                                            endpoint = provider.defaultEndpoint,
                                            model = provider.defaultModel,
                                            apiKey = nextKey,
                                        )
                                    },
                                    label = { Text(provider.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (provider.family == "GEMINI") {
                                            ResearchCyan.copy(alpha = 0.22f)
                                        } else {
                                            EditorialGold.copy(alpha = 0.22f)
                                        },
                                        selectedLabelColor = if (provider.family == "GEMINI") {
                                            ResearchCyan
                                        } else {
                                            EditorialGold
                                        },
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

                        // Simple 3-step guide + 1-tap open key console
                        Surface(
                            shape = CutCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                            border = BorderStroke(0.9.dp, GlassTopHighlight),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (draft.provider.family == "GROQ") {
                                        "1. Tocá el botón y entrá con Google (sin tarjeta).\n2. Tocá «Create API Key» y copiá la clave (gsk_...).\n3. Volvé y tocá «PEGAR» acá abajo."
                                    } else {
                                        "1. Tocá el botón y entrá con Google.\n2. Creá una clave nueva (AIza...) y copiala.\n3. Volvé y tocá «PEGAR» acá abajo."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(draft.provider.consoleUrl)),
                                            )
                                        }
                                    },
                                    shape = CutCornerShape(8.dp),
                                    border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("ai_get_key_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = EditorialGold,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (draft.provider.family == "GROQ") {
                                            "OBTENER CLAVE GRATIS DE GROQ"
                                        } else {
                                            "OBTENER CLAVE DE GEMINI"
                                        },
                                        color = EditorialGold,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draft.apiKey,
                                onValueChange = {
                                    draft = draft.copy(apiKey = it)
                                    keyCache[draft.provider.family] = it
                                },
                                label = { Text(draft.provider.keyLabel) },
                                placeholder = { Text(draft.provider.keyHint) },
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
                                    .weight(1f)
                                    .testTag("ai_key_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotBlank()) {
                                        draft = draft.copy(apiKey = pasted)
                                        keyCache[draft.provider.family] = pasted
                                    }
                                },
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("ai_paste_key_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Pegar clave",
                                    tint = ResearchCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Expandable advanced endpoint / model overrides for power users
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
                                text = "Ajustes avanzados (URL y modelo)",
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
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = draft.endpoint,
                                    onValueChange = { draft = draft.copy(endpoint = it) },
                                    label = { Text("URL HTTPS de $providerShort") },
                                    placeholder = { Text(draft.provider.defaultEndpoint) },
                                    singleLine = true,
                                    shape = CutCornerShape(8.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_endpoint_input"),
                                )
                                OutlinedTextField(
                                    value = draft.model,
                                    onValueChange = { draft = draft.copy(model = it) },
                                    label = { Text("Modelo de $providerShort") },
                                    placeholder = { Text(draft.provider.defaultModel) },
                                    singleLine = true,
                                    shape = CutCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_model_input"),
                                )
                            }
                        }

                        Text(
                            text = "Tu clave se guarda únicamente en este teléfono. Nunca se sube a ningún servidor externo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (draft.apiKey.isNotBlank() || keyCache[draft.provider.family].orEmpty().isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        val fam = draft.provider.family
                                        keyCache[fam] = ""
                                        draft = draft.copy(apiKey = "")
                                        onClearKey(fam)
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
                    } else if (selectedTab == 1) {
                        // ---- SKILLS TAB ----
                        Surface(
                            shape = CutCornerShape(6.dp),
                            color = VerifyAmber.copy(alpha = 0.12f),
                            border = BorderStroke(0.9.dp, VerifyAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Activá solo las habilidades que necesites, porque cada una suma tokens. Son instrucciones de texto: no ejecutan programas ni abren archivos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VerifyAmber,
                                modifier = Modifier.padding(10.dp),
                            )
                        }

                        SectionEyebrow("INCLUIDAS", accent = ResearchCyan)
                        skills.filter { it.isBuiltIn }.forEach { skill ->
                            SkillItemCard(
                                skill = skill,
                                onToggle = { onToggleSkill(skill.id) },
                                onEdit = null,
                                onDelete = null,
                            )
                        }

                        SectionEyebrow("TUS HABILIDADES", accent = EditorialGold)
                        val customSkills = skills.filterNot { it.isBuiltIn }
                        if (customSkills.isEmpty() && !showSkillEditor) {
                            Text(
                                text = "Todavía no agregaste habilidades propias. Podés escribir o pegar instrucciones de hasta 4.000 caracteres.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        customSkills.forEach { skill ->
                            SkillItemCard(
                                skill = skill,
                                onToggle = { onToggleSkill(skill.id) },
                                onEdit = {
                                    editingSkillId = skill.id
                                    skillName = skill.name
                                    skillInstructions = skill.instructions
                                    skillScope = skill.scope
                                    showSkillEditor = true
                                },
                                onDelete = { onDeleteSkill(skill.id) },
                            )
                        }

                        if (showSkillEditor) {
                            Surface(
                                shape = CutCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = if (editingSkillId == null) "Nueva habilidad" else "Editar habilidad",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EditorialGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    OutlinedTextField(
                                        value = skillName,
                                        onValueChange = { skillName = it.take(60) },
                                        label = { Text("Nombre") },
                                        placeholder = { Text("Ej: Tono formal, Resumen ejecutivo...") },
                                        singleLine = true,
                                        shape = CutCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("skill_name_input"),
                                    )
                                    OutlinedTextField(
                                        value = skillInstructions,
                                        onValueChange = { skillInstructions = it.take(MAX_SKILL_CHARS) },
                                        label = { Text("Instrucciones (${skillInstructions.length} / $MAX_SKILL_CHARS)") },
                                        placeholder = { Text("Escribí o pegá el texto de la habilidad...") },
                                        minLines = 3,
                                        maxLines = 7,
                                        shape = CutCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("skill_instructions_input"),
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SkillScope.entries.forEach { scopeOption ->
                                            FilterChip(
                                                selected = skillScope == scopeOption,
                                                onClick = { skillScope = scopeOption },
                                                label = { Text(scopeOption.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = ResearchCyan.copy(alpha = 0.2f),
                                                    selectedLabelColor = ResearchCyan,
                                                ),
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                showSkillEditor = false
                                                editingSkillId = null
                                                skillName = ""
                                                skillInstructions = ""
                                            },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                val currentId = editingSkillId
                                                if (currentId == null) {
                                                    onAddSkill(skillName, skillInstructions, skillScope)
                                                } else {
                                                    onUpdateSkill(currentId, skillName, skillInstructions, skillScope)
                                                }
                                                showSkillEditor = false
                                                editingSkillId = null
                                                skillName = ""
                                                skillInstructions = ""
                                            },
                                            enabled = skillName.isNotBlank() && skillInstructions.isNotBlank(),
                                            shape = CutCornerShape(8.dp),
                                            border = BorderStroke(1.dp, ApprovedLime.copy(alpha = 0.7f)),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("save_skill_button"),
                                        ) {
                                            Text("GUARDAR", color = ApprovedLime)
                                        }
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    skillMarkdownLauncher.launch(
                                        arrayOf(
                                            "text/markdown",
                                            "text/x-markdown",
                                            "text/plain",
                                            "application/octet-stream",
                                        ),
                                    )
                                },
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("import_skill_md_button"),
                            ) {
                                Icon(
                                    imageVector = AlienIcons.MarkdownDoc,
                                    contentDescription = "Cargar habilidad .md",
                                    tint = ResearchCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Cargar habilidad (.md)",
                                    color = ResearchCyan,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Text(
                                text = "Acepta archivos .md o SKILL.md (con o sin cabecera YAML).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    editingSkillId = null
                                    skillName = ""
                                    skillInstructions = ""
                                    skillScope = SkillScope.CHAT_AND_MANUALS
                                    showSkillEditor = true
                                },
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_custom_skill_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = EditorialGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Agregar habilidad",
                                    color = EditorialGold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.End)
                                .height(48.dp)
                                .testTag("skills_done_button"),
                        ) {
                            Text("LISTO", color = MaterialTheme.colorScheme.onSurface)
                        }
                    } else {
                        CustomVoiceSettingsTab(
                            initialConfig = customVoiceConfig,
                            testing = testingCustomVoice,
                            testStatus = customVoiceTestStatus,
                            testSuccess = customVoiceTestSuccess,
                            onTest = onTestCustomVoice,
                            onSave = onSaveCustomVoice,
                            onClear = onClearCustomVoice,
                            onDismiss = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillItemCard(
    skill: AiSkill,
    onToggle: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val accent = if (skill.scope == SkillScope.CHAT_ONLY) ResearchCyan else ApprovedLime
    Surface(
        shape = CutCornerShape(8.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 0.9.dp,
            color = if (skill.enabled) accent.copy(alpha = 0.65f) else GlassTopHighlight,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = skill.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusBadge(
                            text = skill.scope.label,
                            containerColor = accent.copy(alpha = 0.14f),
                            contentColor = accent,
                        )
                    }
                    Text(
                        text = skill.description.ifBlank { skill.instructions.take(100) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = skill.enabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("skill_switch_${skill.id}"),
                )
            }
            if (onEdit != null || onDelete != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (onEdit != null) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Editar habilidad",
                                tint = ResearchCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar habilidad",
                                tint = OverlordCrimson,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
