package com.example.feature.pets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.model.PetMood
import com.example.core.model.PetType
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LocalVikkuColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ParticleSeed(
    val xFraction: Float,
    val phase: Float,
    val speed: Float,
    val radius: Float,
    val isBubble: Boolean,
    val tintIndex: Int
)

/**
 * Lightweight background ambient bubbles and tech particles.
 */
@Composable
fun FloatingParticlesLayer(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val ext = LocalVikkuColors.current
    val seeds = remember {
        listOf(
            ParticleSeed(0.08f, 0.1f, 0.7f, 8f, true, 0),
            ParticleSeed(0.18f, 0.6f, 0.5f, 3.5f, false, 2),
            ParticleSeed(0.28f, 0.3f, 0.8f, 11f, true, 1),
            ParticleSeed(0.41f, 0.85f, 0.6f, 4f, false, 0),
            ParticleSeed(0.55f, 0.2f, 0.45f, 9f, true, 2),
            ParticleSeed(0.67f, 0.5f, 0.75f, 3f, false, 1),
            ParticleSeed(0.79f, 0.9f, 0.55f, 12f, true, 0),
            ParticleSeed(0.90f, 0.4f, 0.65f, 4f, false, 2),
            ParticleSeed(0.14f, 0.75f, 0.5f, 5f, false, 1),
            ParticleSeed(0.84f, 0.15f, 0.7f, 6f, true, 1)
        )
    }

    val infinite = rememberInfiniteTransition(label = "ambientParticles")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particleCycle"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val colors = listOf(ext.accentPrimary, ext.accentSecondary, ext.accentCyan)
        val alphaScale = if (ext.isDark) 0.22f else 0.15f
        for (p in seeds) {
            val t = (progress * p.speed + p.phase) % 1f
            val y = size.height * (1.05f - t * 1.1f)
            val drift = sin(t * 2f * PI.toFloat() + p.phase * 6f) * 18f
            val x = size.width * p.xFraction + drift
            val col = colors[p.tintIndex % colors.size].copy(alpha = alphaScale)
            if (p.isBubble) {
                drawCircle(
                    color = col,
                    radius = p.radius * density * 0.5f,
                    center = Offset(x, y),
                    style = Stroke(width = 1.5f)
                )
            } else {
                drawCircle(
                    color = col.copy(alpha = alphaScale * 1.4f),
                    radius = p.radius * density * 0.4f,
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * Interactive vector-drawn animated pet companion (Cat, Fox, or Bunny)
 * with blinking, walking, sleeping, jumping, and tap reactions.
 */
@Composable
fun PetCompanionBanner(
    petType: PetType,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (petType == PetType.NONE) return

    val ext = LocalVikkuColors.current
    var mood by remember(petType) { mutableStateOf(PetMood.IDLE) }
    var tapCount by remember { mutableIntStateOf(0) }
    var isBlinking by remember { mutableStateOf(false) }
    var showTip by remember { mutableStateOf(false) }

    val tips = remember(petType) {
        when (petType) {
            PetType.CAT -> listOf(
                "Viki says: Ready to inspect an APK!",
                "Purr-fect syntax keeps builds clean.",
                "Originals stay untouched in your workspace.",
                "Tap me to jump or nap!"
            )
            PetType.FOX -> listOf(
                "Kitsune says: Swift offline signing engaged.",
                "Check resources.arsc in APK Studio!",
                "Export clean source ZIPs anytime.",
                "Local-only processing, zero cloud needed."
            )
            PetType.BUNNY -> listOf(
                "Lumi says: Hop into Code Studio!",
                "Autosave protects every edit locally.",
                "Try custom Mod Profiles in Tools!",
                "Tap to switch my mood!"
            )
            PetType.NONE -> emptyList()
        }
    }

    // Periodic blinking loop
    LaunchedEffect(petType, animationsEnabled, mood) {
        if (!animationsEnabled) {
            isBlinking = false
            return@LaunchedEffect
        }
        while (true) {
            delay(3200L)
            if (mood != PetMood.SLEEPING) {
                isBlinking = true
                delay(140L)
                isBlinking = false
            }
        }
    }

    // Autonomous subtle mood rotation if user hasn't tapped recently
    LaunchedEffect(petType, animationsEnabled, tapCount) {
        if (!animationsEnabled) {
            mood = PetMood.IDLE
            return@LaunchedEffect
        }
        if (tapCount > 0) {
            delay(1800L)
            showTip = false
        }
        while (true) {
            delay(6500L)
            mood = when (mood) {
                PetMood.IDLE -> PetMood.WALKING
                PetMood.WALKING -> PetMood.SLEEPING
                PetMood.SLEEPING -> PetMood.IDLE
                PetMood.JUMPING, PetMood.HAPPY -> PetMood.IDLE
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "petAnim")
    val walkCycle by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "walkCycle"
    )
    val breatheCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breatheCycle"
    )

    val jumpOffsetY by animateFloatAsState(
        targetValue = if (mood == PetMood.JUMPING || mood == PetMood.HAPPY) -14f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "jumpY"
    )

    val walkX = if (animationsEnabled && mood == PetMood.WALKING) walkCycle * 10f else 0f
    val bobY = if (animationsEnabled && mood == PetMood.WALKING) -kotlin.math.abs(sin(walkCycle * PI)).toFloat() * 4f else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                tapCount++
                mood = if (tapCount % 2 == 1) PetMood.JUMPING else PetMood.HAPPY
                showTip = true
            }
            .testTag("pet_companion_card")
            .semantics { contentDescription = "${petType.displayName} ${petType.role}, tap to interact" },
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(ext.accentPrimary.copy(alpha = 0.4f), ext.accentSecondary.copy(alpha = 0.3f))
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .offset {
                        IntOffset(
                            x = walkX.roundToInt(),
                            y = (jumpOffsetY + bobY).roundToInt()
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(54.dp)) {
                    drawPetCharacter(
                        petType = petType,
                        mood = mood,
                        isBlinking = isBlinking,
                        breathe = if (animationsEnabled) breatheCycle else 0f,
                        accentPrimary = ext.accentPrimary,
                        accentSecondary = ext.accentSecondary,
                        accentCyan = ext.accentCyan
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = petType.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ext.accentPrimary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accentPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = if (showTip && tips.isNotEmpty()) {
                    tips[tapCount % tips.size]
                } else {
                    "${petType.role} • Tap to play or react"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = mood == PetMood.SLEEPING && animationsEnabled,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = "Zzz",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.accentCyan,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawPetCharacter(
    petType: PetType,
    mood: PetMood,
    isBlinking: Boolean,
    breathe: Float,
    accentPrimary: Color,
    accentSecondary: Color,
    accentCyan: Color
) {
    val w = size.width
    val h = size.height
    val sleepSquash = if (mood == PetMood.SLEEPING) 0.08f * breathe else 0.03f * breathe

    val bodyColor: Color
    val earInner: Color
    val bellyColor: Color
    when (petType) {
        PetType.CAT -> {
            bodyColor = Color(0xFF312E59)
            earInner = accentPrimary
            bellyColor = Color(0xFF4C4685)
        }
        PetType.FOX -> {
            bodyColor = Color(0xFFEA580C)
            earInner = Color(0xFF1E293B)
            bellyColor = Color(0xFFFDF2E9)
        }
        PetType.BUNNY -> {
            bodyColor = Color(0xFFD8D4F2)
            earInner = Color(0xFFF472B6)
            bellyColor = Color(0xFFF8FAFC)
        }
        PetType.NONE -> return
    }

    // Subtle ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.25f),
        topLeft = Offset(w * 0.18f, h * 0.84f),
        size = Size(w * 0.64f, h * 0.11f)
    )

    // Tail
    val tailWag = if (mood == PetMood.HAPPY || mood == PetMood.JUMPING) breathe * 0.12f else 0f
    val tailPath = Path().apply {
        moveTo(w * 0.72f, h * 0.72f)
        quadraticTo(
            w * 0.94f,
            h * (0.58f - tailWag),
            w * 0.86f,
            h * (0.42f - tailWag)
        )
    }
    drawPath(
        path = tailPath,
        color = if (petType == PetType.FOX) Color(0xFFF8FAFC) else bodyColor,
        style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
    )

    // Torso
    val torsoTop = h * (0.52f + sleepSquash)
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(w * 0.24f, torsoTop),
        size = Size(w * 0.52f, h * 0.34f - sleepSquash * h * 0.5f),
        cornerRadius = CornerRadius(w * 0.2f, w * 0.2f)
    )
    drawOval(
        color = bellyColor.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.35f, torsoTop + h * 0.08f),
        size = Size(w * 0.30f, h * 0.20f)
    )

    // Ears
    when (petType) {
        PetType.CAT, PetType.FOX -> {
            val leftEar = Path().apply {
                moveTo(w * 0.24f, h * 0.38f)
                lineTo(w * 0.20f, h * 0.12f)
                lineTo(w * 0.42f, h * 0.28f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(w * 0.76f, h * 0.38f)
                lineTo(w * 0.80f, h * 0.12f)
                lineTo(w * 0.58f, h * 0.28f)
                close()
            }
            drawPath(leftEar, color = bodyColor)
            drawPath(rightEar, color = bodyColor)

            val leftInner = Path().apply {
                moveTo(w * 0.26f, h * 0.35f)
                lineTo(w * 0.24f, h * 0.18f)
                lineTo(w * 0.38f, h * 0.29f)
                close()
            }
            val rightInner = Path().apply {
                moveTo(w * 0.74f, h * 0.35f)
                lineTo(w * 0.76f, h * 0.18f)
                lineTo(w * 0.62f, h * 0.29f)
                close()
            }
            drawPath(leftInner, color = earInner)
            drawPath(rightInner, color = earInner)
        }
        PetType.BUNNY -> {
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(w * 0.28f, h * 0.04f),
                size = Size(w * 0.15f, h * 0.34f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(w * 0.57f, h * 0.04f),
                size = Size(w * 0.15f, h * 0.34f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            drawRoundRect(
                color = earInner.copy(alpha = 0.7f),
                topLeft = Offset(w * 0.32f, h * 0.09f),
                size = Size(w * 0.07f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = earInner.copy(alpha = 0.7f),
                topLeft = Offset(w * 0.61f, h * 0.09f),
                size = Size(w * 0.07f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
        }
        PetType.NONE -> Unit
    }

    // Head
    drawOval(
        color = bodyColor,
        topLeft = Offset(w * 0.20f, h * 0.26f),
        size = Size(w * 0.60f, h * 0.40f)
    )

    // Fox cheeks / visor accent
    if (petType == PetType.FOX) {
        drawOval(
            color = bellyColor,
            topLeft = Offset(w * 0.25f, h * 0.46f),
            size = Size(w * 0.50f, h * 0.18f)
        )
    }

    // Eyes
    val eyeY = h * 0.44f
    val leftEyeX = w * 0.37f
    val rightEyeX = w * 0.63f
    if (mood == PetMood.SLEEPING || isBlinking) {
        drawLine(
            color = accentCyan,
            start = Offset(leftEyeX - w * 0.05f, eyeY),
            end = Offset(leftEyeX + w * 0.05f, eyeY),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = accentCyan,
            start = Offset(rightEyeX - w * 0.05f, eyeY),
            end = Offset(rightEyeX + w * 0.05f, eyeY),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    } else if (mood == PetMood.HAPPY || mood == PetMood.JUMPING) {
        val eyeColor = if (petType == PetType.CAT) accentCyan else accentSecondary
        drawArc(
            color = eyeColor,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(leftEyeX - w * 0.05f, eyeY - h * 0.04f),
            size = Size(w * 0.10f, h * 0.08f),
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
        drawArc(
            color = eyeColor,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(rightEyeX - w * 0.05f, eyeY - h * 0.04f),
            size = Size(w * 0.10f, h * 0.08f),
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
        // Sparkle burst
        drawCircle(color = accentCyan, radius = 3f, center = Offset(w * 0.14f, h * 0.22f))
        drawCircle(color = accentPrimary, radius = 3f, center = Offset(w * 0.86f, h * 0.20f))
    } else {
        val eyeColor = if (petType == PetType.CAT) CyberCyan else Color(0xFF0F172A)
        drawCircle(color = eyeColor, radius = w * 0.048f, center = Offset(leftEyeX, eyeY))
        drawCircle(color = eyeColor, radius = w * 0.048f, center = Offset(rightEyeX, eyeY))
        drawCircle(color = Color.White, radius = w * 0.016f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
        drawCircle(color = Color.White, radius = w * 0.016f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
    }

    // Little nose
    drawCircle(
        color = if (petType == PetType.BUNNY) Color(0xFFF472B6) else Color(0xFF0F172A),
        radius = w * 0.025f,
        center = Offset(w * 0.50f, h * 0.52f)
    )
}
