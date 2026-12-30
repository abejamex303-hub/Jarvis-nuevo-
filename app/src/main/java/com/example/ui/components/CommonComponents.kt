package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.LayoutPreset
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.ApprovedLimeContainer
import com.example.ui.theme.ArmorDisabledBorder
import com.example.ui.theme.ArmorDisabledBottom
import com.example.ui.theme.ArmorDisabledInk
import com.example.ui.theme.ArmorDisabledTop
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldBright
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.GlowCrimson
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.GlowViolet
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.SurfaceOutlineBright
import com.example.ui.theme.VerifyAmber
import com.example.ui.theme.VerifyAmberContainer

/** Full-screen dark cyber-armor backdrop with energon violet nebula, hexagonal mesh, diagonal armor conduits, and scanlines. */
@Composable
fun AmbientEditorialBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .drawBehind {
                // Electric energon violet nebula upper-left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowViolet, Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.08f),
                        radius = size.width * 0.96f,
                    ),
                    radius = size.width * 0.96f,
                    center = Offset(size.width * 0.16f, size.height * 0.08f),
                )
                // Menacing crimson optic glow upper-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowCrimson, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.18f),
                        radius = size.width * 0.62f,
                    ),
                    radius = size.width * 0.62f,
                    center = Offset(size.width * 0.92f, size.height * 0.18f),
                )
                // Deep violet core energy wash bottom-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowViolet.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.86f),
                        radius = size.width * 0.82f,
                    ),
                    radius = size.width * 0.82f,
                    center = Offset(size.width * 0.85f, size.height * 0.86f),
                )
                // Subtle cold steel sensor wash bottom-left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowCyan, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.78f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                )
                // Subtle angled Cybertronian diamond/hex lattice lines
                val latticeColor = SurfaceOutlineBright.copy(alpha = 0.045f)
                val step = 54.dp.toPx()
                var offset = -size.height
                while (offset < size.width + size.height) {
                    drawLine(
                        color = latticeColor,
                        start = Offset(offset, 0f),
                        end = Offset(offset + size.height * 0.58f, size.height),
                        strokeWidth = 0.9f,
                    )
                    drawLine(
                        color = latticeColor,
                        start = Offset(offset, 0f),
                        end = Offset(offset - size.height * 0.58f, size.height),
                        strokeWidth = 0.9f,
                    )
                    offset += step
                }
                // Faint horizontal HUD scanlines
                val scanColor = Color.White.copy(alpha = 0.016f)
                val scanStep = 6.dp.toPx()
                var y = 0f
                while (y < size.height) {
                    drawLine(scanColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += scanStep
                }
                // Sharp glowing energon armor seam conduits
                drawLine(
                    color = EditorialGold.copy(alpha = 0.18f),
                    start = Offset(0f, size.height * 0.22f),
                    end = Offset(size.width * 0.34f, 0f),
                    strokeWidth = 2f,
                )
                drawLine(
                    color = SurfaceOutlineBright.copy(alpha = 0.12f),
                    start = Offset(0f, size.height * 0.235f),
                    end = Offset(size.width * 0.36f, 0f),
                    strokeWidth = 1f,
                )
                drawLine(
                    color = EditorialGold.copy(alpha = 0.16f),
                    start = Offset(size.width * 0.66f, size.height),
                    end = Offset(size.width, size.height * 0.72f),
                    strokeWidth = 2.2f,
                )
            },
    ) {
        content()
    }
}

/** Original angular faceted mecha-warlord shield crest with glowing energon core. */
@Composable
fun CyberWarlordCrest(
    modifier: Modifier = Modifier,
    accentColor: Color = EditorialGold,
    eyeColor: Color = Color(0xFFFF274E),
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        // Outer angular crown shield silhouette
        val shield = Path().apply {
            moveTo(cx - w * 0.44f, h * 0.12f)
            lineTo(cx - w * 0.18f, h * 0.24f)
            lineTo(cx, h * 0.04f)
            lineTo(cx + w * 0.18f, h * 0.24f)
            lineTo(cx + w * 0.44f, h * 0.12f)
            lineTo(cx + w * 0.36f, h * 0.62f)
            lineTo(cx, h * 0.96f)
            lineTo(cx - w * 0.36f, h * 0.62f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(
                listOf(Color(0xFF281A45), ObsidianCanvas),
            ),
        )
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(
                listOf(SurfaceOutlineBright, accentColor, EditorialGoldDeep),
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (w * 0.065f).coerceAtLeast(1.4f)),
        )

        // Central ridge chevron
        val centerRidge = Path().apply {
            moveTo(cx, h * 0.16f)
            lineTo(cx + w * 0.12f, h * 0.42f)
            lineTo(cx, h * 0.80f)
            lineTo(cx - w * 0.12f, h * 0.42f)
            close()
        }
        drawPath(
            path = centerRidge,
            color = accentColor.copy(alpha = 0.28f),
        )

        // Twin slanted crimson predator optics
        val leftEye = Path().apply {
            moveTo(cx - w * 0.29f, h * 0.42f)
            lineTo(cx - w * 0.09f, h * 0.50f)
            lineTo(cx - w * 0.24f, h * 0.56f)
            close()
        }
        val rightEye = Path().apply {
            moveTo(cx + w * 0.29f, h * 0.42f)
            lineTo(cx + w * 0.09f, h * 0.50f)
            lineTo(cx + w * 0.24f, h * 0.56f)
            close()
        }
        drawPath(leftEye, color = eyeColor)
        drawPath(rightEye, color = eyeColor)
    }
}

@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CutCornerShape(4.dp),
        color = containerColor,
        border = BorderStroke(0.8.dp, contentColor.copy(alpha = 0.5f)),
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/** Beveled chamfered titanium armor panel with steel-to-crimson rim and subtle corner targeting ticks. */
@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color = SurfaceCard,
    cornerRadius: Dp = 14.dp,
    showBrackets: Boolean = borderColor != null,
    content: @Composable () -> Unit,
) {
    val cut = cornerRadius.coerceAtMost(16.dp)
    val shape = CutCornerShape(topStart = cut, bottomEnd = cut, topEnd = 3.dp, bottomStart = 3.dp)
    val strokeBrush = if (borderColor != null) {
        Brush.linearGradient(
            listOf(borderColor.copy(alpha = 0.9f), borderColor.copy(alpha = 0.28f), borderColor.copy(alpha = 0.7f)),
        )
    } else {
        Brush.verticalGradient(listOf(GlassTopHighlight, GlassBottomFade))
    }
    val fillBrush = Brush.verticalGradient(
        listOf(
            SurfaceCardElevated.copy(alpha = 0.88f),
            containerColor.copy(alpha = 0.94f),
        ),
    )
    val bracketColor = borderColor ?: SurfaceOutlineBright.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = strokeBrush, shape = shape)
            .drawWithContent {
                drawContent()
                if (showBrackets) {
                    val len = 10.dp.toPx()
                    val strokeW = 2.dp.toPx()
                    // Top-right crisp L-bracket
                    drawLine(bracketColor, Offset(size.width - len, 2f), Offset(size.width - 2f, 2f), strokeW)
                    drawLine(bracketColor, Offset(size.width - 2f, 2f), Offset(size.width - 2f, len), strokeW)
                    // Bottom-left crisp L-bracket
                    drawLine(bracketColor, Offset(2f, size.height - len), Offset(2f, size.height - 2f), strokeW)
                    drawLine(bracketColor, Offset(2f, size.height - 2f), Offset(len, size.height - 2f), strokeW)
                }
            },
    ) {
        content()
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    accent: Color = EditorialGold,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Slanted mecha chevron marker
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(14.dp)
                    .drawBehind {
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width * 0.58f, 0f)
                            lineTo(size.width, size.height)
                            lineTo(size.width * 0.42f, size.height)
                            close()
                        }
                        drawPath(path, color = accent)
                    },
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
        }
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** High-energy chamfered crimson plasma CTA button with steel highlight edge and reactor glow shadow. */
@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    colors: List<Color> = listOf(EditorialGoldBright, EditorialGold, EditorialGoldDeep),
    contentColor: Color = EditorialGoldOn,
) {
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(colors)
    } else {
        Brush.horizontalGradient(listOf(ArmorDisabledTop, ArmorDisabledBottom))
    }
    val fgColor = if (enabled) contentColor else ArmorDisabledInk

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = colors.first().copy(alpha = 0.55f),
                        spotColor = colors.first().copy(alpha = 0.55f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 0.9.dp,
                color = if (enabled) Color.White.copy(alpha = 0.35f) else ArmorDisabledBorder,
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Miniature armored datapad / dossier cover thumbnail for the shelf and vault. */
@Composable
fun BookCoverThumbnail(
    coverColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
) {
    val shape = CutCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 9.dp, bottomEnd = 4.dp)
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 68.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(coverColor.copy(alpha = 0.98f), ObsidianCanvas.copy(alpha = 0.95f)),
                ),
            )
            .border(0.9.dp, accentColor.copy(alpha = 0.45f), shape),
    ) {
        // Vertical glowing energy spine
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(accentColor),
        )
        // Brushed steel right rim
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(1.5.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.2f)),
        )
        Column(
            modifier = Modifier
                .padding(start = 10.dp, top = 11.dp, end = 6.dp, bottom = 8.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.85f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(2.5.dp)
                        .background(accentColor.copy(alpha = 0.95f)),
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                )
            }
        }
    }
}

@Composable
fun PresetCoverThumbnail(preset: LayoutPreset, pageEstimate: Int) {
    BookCoverThumbnail(
        coverColor = Color(preset.coverBgHex),
        accentColor = Color(preset.accentHex),
        badgeText = if (pageEstimate > 0) "${pageEstimate}p" else "PDF",
    )
}

/** Renders editorial markup (## subheadings, bullets, numbered steps, > TIP:, > IMPORTANTE:, [VERIFICAR]). */
@Composable
fun FormattedManualPreview(
    text: String,
    modifier: Modifier = Modifier,
) {
    val numberedRegex = Regex("^(\\d+[.)])\\s+(.+)$")
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            val clean = line.replace("**", "").replace("__", "").replace("`", "")
            when {
                clean.startsWith("## ") || clean.startsWith("### ") -> {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(16.dp)
                                .background(EditorialGold),
                        )
                        Text(
                            text = clean.trimStart('#').trim(),
                            style = MaterialTheme.typography.titleMedium,
                            color = EditorialGoldBright,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                clean.startsWith("> ") -> {
                    val body = clean.removePrefix("> ").trim()
                    val upper = body.uppercase()
                    val isWarning = upper.startsWith("IMPORTANTE:") ||
                        upper.startsWith("ADVERTENCIA:") ||
                        upper.startsWith("PRECAUCIÓN:")
                    val content = if (body.contains(":")) body.substringAfter(":").trim() else body
                    Surface(
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        color = if (isWarning) VerifyAmberContainer else ResearchCyanContainer,
                        border = BorderStroke(1.dp, (if (isWarning) VerifyAmber else ResearchCyan).copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (isWarning) Icons.Outlined.WarningAmber else Icons.Outlined.Lightbulb,
                                contentDescription = null,
                                tint = if (isWarning) VerifyAmber else ResearchCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isWarning) "IMPORTANTE" else "CONSEJO PRÁCTICO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isWarning) VerifyAmber else ResearchCyan,
                                )
                                Text(
                                    text = content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                clean.startsWith("- ") || clean.startsWith("* ") || clean.startsWith("• ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(6.dp)
                                .clip(CutCornerShape(2.dp))
                                .background(EditorialGold),
                        )
                        Text(
                            text = clean.substring(2).trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                numberedRegex.matches(clean) -> {
                    val m = numberedRegex.matchEntire(clean)!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(
                            shape = CutCornerShape(3.dp),
                            color = EditorialGold.copy(alpha = 0.16f),
                            border = BorderStroke(0.6.dp, EditorialGold.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = m.groupValues[1].trimEnd('.', ')'),
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGoldBright,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = m.groupValues[2].trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                else -> {
                    val hasVerify = clean.contains("[VERIFICAR", ignoreCase = true)
                    Text(
                        text = clean,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasVerify) VerifyAmber else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun ApprovalPill(isApproved: Boolean) {
    StatusBadge(
        text = if (isApproved) "APROBADO" else "POR REVISAR",
        containerColor = if (isApproved) ApprovedLimeContainer else VerifyAmberContainer,
        contentColor = if (isApproved) ApprovedLime else VerifyAmber,
    )
}
