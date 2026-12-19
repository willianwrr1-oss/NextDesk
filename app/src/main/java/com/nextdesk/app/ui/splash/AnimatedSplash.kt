package com.nextdesk.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nextdesk.app.core.theme.NexusColors

/**
 * Abertura de ~2 s desenhada em vetor (Canvas): a folha entra, o N é traçado, o nome aparece.
 * Geometria em coordenadas 0..100, igual ao ícone (brand/nexus-icon.svg).
 */
@Composable
fun AnimatedSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 2000, easing = LinearEasing))
        onFinished()
    }
    val t = progress.value
    val pageT = phase(t, 0f, 0.3f)
    val nT = phase(t, 0.3f, 0.6f)
    val textT = phase(t, 0.6f, 0.9f)

    Column(
        Modifier.fillMaxSize().background(NexusColors.AzulNoite),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(180.dp)) {
            val s = size.minDimension / 100f
            val pageScale = 0.8f + 0.2f * pageT
            scale(pageScale, pivot = center) {
                drawRoundRect(
                    color = Color.White.copy(alpha = pageT),
                    topLeft = Offset(26f * s, 20f * s),
                    size = Size(52f * s, 60f * s),
                    cornerRadius = CornerRadius(8f * s),
                )
                listOf(33f, 50f, 67f).forEach { y ->
                    drawCircle(NexusColors.Turquesa.copy(alpha = pageT), radius = 4f * s, center = Offset(26f * s, y * s))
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
        Text(
            text = "NextDesk",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.alpha(textT),
        )
    }
}

private fun phase(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)
