package com.nextdesk.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nextdesk.app.core.theme.NexusColors

/** Duração total da abertura. Um toque na tela pula. */
private const val SPLASH_MS = 1300

/**
 * Abertura rápida (~1,3 s), desenhada em vetor: o ícone surge com um leve crescimento, o N é traçado,
 * um anel turquesa se expande e some, e o nome aparece. A tela do sistema fica só com o fundo azul,
 * então não há troca entre imagem e animação.
 * Geometria em coordenadas 0..100, igual ao ícone (brand/nexus-icon.svg).
 */
@Composable
fun AnimatedSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = SPLASH_MS, easing = LinearEasing))
        onFinished()
    }
    val t = progress.value
    val iconT = smooth(phase(t, 0.00f, 0.30f))
    val nT = smooth(phase(t, 0.12f, 0.45f))
    val ringT = phase(t, 0.15f, 0.75f)
    val nameT = smooth(phase(t, 0.35f, 0.55f))
    val outT = smooth(phase(t, 0.86f, 1f))

    Box(
        Modifier
            .fillMaxSize()
            .alpha(1f - outT)
            .background(NexusColors.AzulNoite)
            .pointerInput(Unit) { detectTapGestures { onFinished() } },
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(200.dp)) {
                val s = size.minDimension / 100f
                if (ringT in 0.001f..0.999f) {
                    drawCircle(
                        color = NexusColors.Turquesa.copy(alpha = 0.8f * (1f - ringT)),
                        radius = (24f + 30f * ringT) * s,
                        center = Offset(50f * s, 50f * s),
                        style = Stroke(width = 1.5f * s),
                    )
                }
                scale(0.7f + 0.3f * iconT, pivot = center) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = iconT),
                        topLeft = Offset(26f * s, 20f * s),
                        size = Size(52f * s, 60f * s),
                        cornerRadius = CornerRadius(8f * s),
                    )
                    listOf(33f, 50f, 67f).forEach { y ->
                        drawCircle(NexusColors.Turquesa.copy(alpha = iconT), radius = 4f * s, center = Offset(26f * s, y * s))
                    }
                }
                if (nT > 0f) {
                    val full = Path().apply {
                        moveTo(39f * s, 68f * s)
                        lineTo(39f * s, 33f * s)
                        lineTo(65f * s, 68f * s)
                        lineTo(65f * s, 33f * s)
                    }
                    val measure = PathMeasure().apply { setPath(full, false) }
                    val partial = Path()
                    measure.getSegment(0f, measure.length * nT, partial, true)
                    drawPath(
                        partial,
                        color = NexusColors.AzulPauta,
                        style = Stroke(width = 7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "NextDesk",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    alpha = nameT
                    translationY = (1f - nameT) * 10.dp.toPx()
                },
            )
        }
    }
}

private fun phase(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

/** Suaviza a entrada e a saída de cada etapa (smoothstep). */
private fun smooth(x: Float): Float = x * x * (3f - 2f * x)
