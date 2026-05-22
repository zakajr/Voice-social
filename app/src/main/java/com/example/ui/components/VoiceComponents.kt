package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.service.GeminiService
import kotlin.math.sin

// --- Palette Accent Colors for Voice Social ---
val NeonCyan = Color(0xFF00E5FF)
val ElectricViolet = Color(0xFFD500F9)
val CharcoalDark = Color(0xFF121214)
val CharcoalGray = Color(0xFF1E1E22)
val SoftObsidian = Color(0xFF2B2B33)
val BrightOrange = Color(0xFFFF6D00)

/**
 * Status indicator telling the user if the AI Gemini Transcribing Engine is fully wired up or running offline.
 */
@Composable
fun GeminiStatusBanner(modifier: Modifier = Modifier) {
    val isConfigured = remember { GeminiService.isApiKeyConfigured() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .testTag("gemini_status_banner"),
        color = if (isConfigured) Color(0xFF0A2F1D) else Color(0xFF3E2714),
        border = BorderStroke(1.dp, if (isConfigured) Color(0xFF1E7044) else Color(0xFFB25E14))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isConfigured) Icons.Default.AutoAwesome else Icons.Default.Warning,
                contentDescription = "API Status",
                tint = if (isConfigured) NeonCyan else BrightOrange,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = if (isConfigured) "Gemini Live API Connected" else "Gemini Demo Mode Active",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = if (isConfigured) 
                        "AI models are ready for real-time speech-to-text transcriptions." 
                        else "Simulated fallback active. Add 'GEMINI_API_KEY' in the AI Studio Secrets panel for real-time voice recording!",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

/**
 * A beautiful animated dynamic waveform visualizer.
 * Displays interactive bars for played audio or recorded volumes.
 */
@Composable
fun WaveformVisualizer(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    colorBrush: Brush = Brush.linearGradient(listOf(NeonCyan, ElectricViolet))
) {
    val transition = rememberInfiniteTransition(label = "wave_pulsing")
    val waveOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = Math.PI.toFloat() * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "offset"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val barCount = 45
        val spacing = 5.dp.toPx()
        val totalSpacing = spacing * (barCount - 1)
        val barWidth = (width - totalSpacing) / barCount

        for (i in 0 until barCount) {
            // Get base amplitude from input list or fallback to high-fidelity simulated noise
            val baseAmp = if (amplitudes.isNotEmpty()) {
                val index = (i * amplitudes.size / barCount).coerceIn(0, amplitudes.lastIndex)
                amplitudes[index]
            } else {
                // Ambient steady-state resting sound wave
                val waveFactor = sin(i.toDouble() / 5.0 + (if (isPlaying) waveOffset.toDouble() else 0.0))
                (0.18f + 0.12f * waveFactor.toFloat()).coerceIn(0.01f, 1f)
            }

            // Apply slight random noise if playing to make visualizer feel organic
            val dynamicModifier = if (isPlaying) {
                (0.85f + 0.3f * sin((i * 1.5 + waveOffset * 1.8).toFloat())).coerceIn(0.2f, 1.2f)
            } else 1.0f

            val finalHeight = (baseAmp * height * dynamicModifier).coerceIn(4.dp.toPx(), height)
            val left = i * (barWidth + spacing)
            val top = (height - finalHeight) / 2f

            drawRoundRect(
                brush = colorBrush,
                topLeft = Offset(left, top),
                size = Size(barWidth, finalHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2, barWidth / 2)
            )
        }
    }
}

/**
 * Highly decorative and modern voice pulse ripples.
 * Shows glowing rings around active participants when they are speaking.
 */
@Composable
fun GlowingVoiceRipple(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    rippleColor: Color = NeonCyan,
    content: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulse_ripple")
    val scale1 by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseOutQuad),
            repeatMode = RepeatMode.Restart
        ),
        label = "s1"
    )
    val alpha1 by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseOutQuad),
            repeatMode = RepeatMode.Restart
        ),
        label = "a1"
    )

    val scale2 by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseOutQuad),
            repeatMode = RepeatMode.Restart
        ),
        label = "s2"
    )
    val alpha2 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseOutQuad),
            repeatMode = RepeatMode.Restart
        ),
        label = "a2"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (isActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Ring 1
                drawCircle(
                    color = rippleColor,
                    radius = (size.width / 2f) * scale1,
                    alpha = alpha1,
                    style = Stroke(width = 2.dp.toPx())
                )
                // Ring 2
                drawCircle(
                    color = rippleColor,
                    radius = (size.width / 2f) * scale2,
                    alpha = alpha2,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        content()
    }
}

/**
 * Avatar displaying custom stylized letter icons for the design mockup.
 */
@Composable
fun StylizedUserAvatar(
    name: String,
    size: Dp = 48.dp,
    borderGlow: Boolean = false,
    glowColor: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    val letter = name.trim().firstOrNull()?.toString()?.uppercase() ?: "?"
    
    // Nice consistent dark palette backgrounds
    val backgroundBrush = remember(name) {
        val color1 = when (name.length % 5) {
            0 -> Color(0xFF00B0FF)
            1 -> Color(0xFFFF3D00)
            2 -> Color(0xFFFFEB3B)
            3 -> Color(0xFF00E676)
            else -> Color(0xFFD500F9)
        }
        val color2 = when (name.length % 3) {
            0 -> Color(0xFF4A148C)
            1 -> Color(0xFF0D47A1)
            else -> Color(0xFF1B5E20)
        }
        Brush.sweepGradient(listOf(color1, color2, color1))
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (borderGlow) Modifier.border(2.5.dp, glowColor, CircleShape) else Modifier
            )
            .padding(if (borderGlow) 3.dp else 0.dp)
            .clip(CircleShape)
            .background(backgroundBrush),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontSize = (size.value * 0.45f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}
