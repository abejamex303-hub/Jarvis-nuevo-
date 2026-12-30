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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.LayoutPreset
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.ApprovedLimeContainer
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
import com.example.ui.theme.VerifyAmber
import com.example.ui.theme.VerifyAmberContainer

/** Full-screen atmospheric obsidian violet backdrop with soft ambient glows and hairline editorial grid. */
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
                // Soft violet halo top-left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowViolet, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.06f),
                        radius = size.width * 0.85f,
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.12f, size.height * 0.06f),
                )
                // Warm crimson nebula top-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowCrimson, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.18f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.18f),
                )
                // Deep cyan undertone lower-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlowCyan, Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.86f),
                        radius = size.width * 0.75f,
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.78f, size.height * 0.86f),
                )
                // Whisper-subtle vertical editorial margin hairlines
                val gridColor = Color.White.copy(alpha = 0.024f)
                val step = 52.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 0.8f,
                    )
                    x += step
                }
            },
    ) {
        content()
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
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(0.75.dp, contentColor.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Glassmorphic editorial panel with top-lit gradient hairline border. */
@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color = SurfaceCard,
    cornerRadius: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val strokeBrush = if (borderColor != null) {
        Brush.verticalGradient(
            listOf(borderColor.copy(alpha = 0.85f), borderColor.copy(alpha = 0.35f)),
        )
    } else {
        Brush.verticalGradient(listOf(GlassTopHighlight, GlassBottomFade))
    }
    val fillBrush = Brush.verticalGradient(
        listOf(
            SurfaceCardElevated.copy(alpha = 0.82f),
            containerColor.copy(alpha = 0.90f),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = strokeBrush, shape = shape),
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
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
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

/** High-impact gold gradient CTA button with crisp shadow elevation. */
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
    val shape = RoundedCornerShape(14.dp)
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(colors)
    } else {
        Brush.horizontalGradient(
            listOf(Color(0xFF3E334D), Color(0xFF342A42)),
        )
    }
    val fgColor = if (enabled) contentColor else Color(0xFF9185A6)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        ambientColor = colors.last().copy(alpha = 0.45f),
                        spotColor = colors.last().copy(alpha = 0.45f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgBrush)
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

/** Miniature vertical book-cover thumbnail used on the Home shelf and Library vault. */
@Composable
fun BookCoverThumbnail(
    coverColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
) {
    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp)
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 68.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(coverColor.copy(alpha = 0.98f), coverColor.copy(alpha = 0.78f)),
                ),
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape),
    ) {
        // Spine stripe
        Box(
            modifier = Modifier
                .width(6.dp)
                .fillMaxHeight()
                .background(accentColor),
        )
        // Subtle page-edge sheen on the right
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.22f)),
        )
        Column(
            modifier = Modifier
                .padding(start = 11.dp, top = 11.dp, end = 6.dp, bottom = 8.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.85f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor.copy(alpha = 0.9f)),
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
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
                                .width(3.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(EditorialGold),
                        )
                        Text(
                            text = clean.trimStart('#').trim(),
                            style = MaterialTheme.typography.titleMedium,
                            color = EditorialGold,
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
                        shape = RoundedCornerShape(14.dp),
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
                                .clip(CircleShape)
                                .background(ResearchCyan),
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
                            shape = RoundedCornerShape(6.dp),
                            color = EditorialGold.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = m.groupValues[1].trimEnd('.', ')'),
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGold,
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
