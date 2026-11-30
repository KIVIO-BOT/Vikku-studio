package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LocalVikkuColors
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original geometric interlocking V-shaped brand emblem for VIKKU Studio.
 */
@Composable
fun VikkuLogoEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    glowEnabled: Boolean = true
) {
    val ext = LocalVikkuColors.current
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "VIKKU Studio geometric V emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height

        if (glowEnabled) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ext.accentPrimary.copy(alpha = 0.28f),
                        ext.accentSecondary.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.6f
                )
            )
        }

        // Outer faceted V left wing
        val leftWing = Path().apply {
            moveTo(w * 0.10f, h * 0.16f)
            lineTo(w * 0.30f, h * 0.16f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(
            path = leftWing,
            brush = Brush.linearGradient(
                colors = listOf(ElectricViolet, ext.accentPrimary, CobaltBlue),
                start = Offset(0f, 0f),
                end = Offset(w * 0.5f, h)
            )
        )

        // Outer faceted V right wing
        val rightWing = Path().apply {
            moveTo(w * 0.90f, h * 0.16f)
            lineTo(w * 0.70f, h * 0.16f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(
            path = rightWing,
            brush = Brush.linearGradient(
                colors = listOf(CyberCyan, CobaltBlue, ext.accentPrimary),
                start = Offset(w, 0f),
                end = Offset(w * 0.5f, h)
            )
        )

        // Inner interlocking geometric V prism
        val innerPrism = Path().apply {
            moveTo(w * 0.34f, h * 0.16f)
            lineTo(w * 0.44f, h * 0.16f)
            lineTo(w * 0.50f, h * 0.33f)
            lineTo(w * 0.56f, h * 0.16f)
            lineTo(w * 0.66f, h * 0.16f)
            lineTo(w * 0.50f, h * 0.52f)
            close()
        }
        drawPath(
            path = innerPrism,
            brush = Brush.verticalGradient(
                colors = listOf(CyberCyan.copy(alpha = 0.95f), ElectricViolet)
            )
        )

        // Crisp metallic wireframe highlight
        val edgeStroke = Path().apply {
            moveTo(w * 0.10f, h * 0.16f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.90f, h * 0.16f)
        }
        drawPath(
            path = edgeStroke,
            color = CyberCyan.copy(alpha = 0.7f),
            style = Stroke(width = w * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun VikkuSplashOverlay(
    visible: Boolean,
    animationsEnabled: Boolean,
    onDismissed: () -> Unit
) {
    var logoScaleTarget by remember { mutableStateOf(0.75f) }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 1.08f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 650 else 0, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (visible && logoScaleTarget > 0.8f) 1f else 0f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 500 else 0),
        label = "splashAlpha"
    )

    LaunchedEffect(visible) {
        if (visible) {
            logoScaleTarget = 1f
            delay(if (animationsEnabled) 1250L else 450L)
            onDismissed()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(350))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1A1438), ObsidianBlack),
                        radius = 900f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(32.dp)
            ) {
                VikkuLogoEmblem(
                    size = (108 * scale).dp,
                    glowEnabled = true
                )
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "VIKKU STUDIO",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 3.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    modifier = Modifier.alpha(textAlpha)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Create. Customize. Build.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        letterSpacing = 1.2.sp
                    ),
                    color = CyberCyan.copy(alpha = 0.9f),
                    modifier = Modifier.alpha(textAlpha)
                )
            }
        }
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlightBorder: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalVikkuColors.current
    val shape = RoundedCornerShape(18.dp)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(listOf(ext.accentPrimary.copy(alpha = 0.7f), ext.accentSecondary.copy(alpha = 0.6f)))
    } else {
        Brush.linearGradient(listOf(ext.borderSubtle, ext.borderSubtle.copy(alpha = 0.6f)))
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        shape = shape,
        color = ext.cardSurface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun StudioSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    actionTag: String = "section_action",
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .testTag(actionTag),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun StudioBadge(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AnimatedEmptyState(
    title: String,
    subtitle: String,
    icon: ImageVector,
    actionLabel: String? = null,
    actionTag: String = "empty_action_button",
    animationsEnabled: Boolean = true,
    onAction: (() -> Unit)? = null
) {
    val ext = LocalVikkuColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "emptyPulse")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    StudioCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val s = if (animationsEnabled) pulseScale else 1f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ext.accentPrimary.copy(alpha = 0.22f),
                                ext.accentSecondary.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        ),
                        radius = r * s
                    )
                    drawCircle(
                        color = ext.accentPrimary.copy(alpha = 0.35f),
                        radius = r * 0.72f,
                        style = Stroke(width = 2f)
                    )
                    val angleRad = Math.toRadians(if (animationsEnabled) orbitAngle.toDouble() else 45.0)
                    val dotX = center.x + (r * 0.72f) * cos(angleRad).toFloat()
                    val dotY = center.y + (r * 0.72f) * sin(angleRad).toFloat()
                    drawCircle(color = ext.accentCyan, radius = 6f, center = Offset(dotX, dotY))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ext.elevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ext.accentPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag(actionTag),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatTimestamp(millis: Long): String {
        val diff = System.currentTimeMillis() - millis
        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            else -> SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
        }
    }
}
