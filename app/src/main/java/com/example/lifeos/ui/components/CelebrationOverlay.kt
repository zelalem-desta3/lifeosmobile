package com.example.lifeos.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.lifeos.ui.theme.LocalLifeosColors
import kotlin.math.sin
import kotlin.random.Random

data class CelebrationEvent(
    val title: String,
    val subtitle: String,
    val scorePercent: Int? = null,
    val visualEffectsEnabled: Boolean = true,
)

private data class ConfettiParticle(
    val startX: Float,
    val velocityX: Float,
    val startY: Float,
    val speedY: Float,
    val sizeDp: Float,
    val spin: Float,
    val colorIndex: Int,
    val isCircle: Boolean,
)

@Composable
fun CelebrationOverlay(
    event: CelebrationEvent?,
    onDismiss: () -> Unit,
) {
    if (event == null) return
    val c = LocalLifeosColors.current
    val confettiColors = remember(c) {
        listOf(
            c.accent,
            c.warn,
            c.info,
            Color(0xFFFF7EB6),
            Color(0xFFA78BFA),
            Color(0xFF34D399),
        )
    }

    val particles = remember(event) {
        if (!event.visualEffectsEnabled) {
            emptyList()
        } else {
            val rng = Random(System.currentTimeMillis())
            List(56) {
                ConfettiParticle(
                    startX = rng.nextFloat(),
                    velocityX = (rng.nextFloat() - 0.5f) * 0.45f,
                    startY = -rng.nextFloat() * 0.35f,
                    speedY = 0.65f + rng.nextFloat() * 0.8f,
                    sizeDp = 6f + rng.nextFloat() * 7f,
                    spin = rng.nextFloat() * 360f,
                    colorIndex = rng.nextInt(confettiColors.size),
                    isCircle = rng.nextBoolean(),
                )
            }
        }
    }

    var targetProgress by remember(event) { mutableFloatStateOf(0f) }
    LaunchedEffect(event) {
        if (event.visualEffectsEnabled) targetProgress = 1f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (event.visualEffectsEnabled) 2400 else 1, easing = LinearEasing),
        label = "confetti_fall",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (event.visualEffectsEnabled && particles.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    particles.forEach { p ->
                        val x = (p.startX + p.velocityX * progress + 0.03f * sin(progress * 10f + p.spin)).coerceIn(0f, 1f) * w
                        val y = (p.startY + p.speedY * progress) * h
                        if (y in -40f..(h + 40f)) {
                            val sz = p.sizeDp.dp.toPx()
                            val col = confettiColors[p.colorIndex].copy(alpha = (1.15f - progress).coerceIn(0.25f, 1f))
                            if (p.isCircle) {
                                drawCircle(color = col, radius = sz * 0.5f, center = Offset(x, y))
                            } else {
                                rotate(degrees = p.spin + progress * 420f, pivot = Offset(x, y)) {
                                    drawRect(
                                        color = col,
                                        topLeft = Offset(x - sz * 0.5f, y - sz * 0.3f),
                                        size = Size(sz, sz * 0.6f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(24.dp),
                color = c.surface,
                tonalElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(c.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EmojiEvents,
                            contentDescription = "Celebration trophy",
                            tint = c.accent,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    if (event.scorePercent != null) {
                        RadialScoreGauge(
                            percent = event.scorePercent,
                            label = "Daily Score",
                            size = 110.dp,
                        )
                    }
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = event.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.sub,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    PrimaryBtn(
                        label = "Keep the momentum!",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "celebration_dismiss_btn",
                    )
                }
            }
        }
    }
}
