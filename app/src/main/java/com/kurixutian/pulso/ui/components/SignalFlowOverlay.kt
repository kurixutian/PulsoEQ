package com.kurixutian.pulso.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private const val FLOW_SEGMENTS = 28

@Composable
internal fun rememberSignalPathChain(cardBounds: List<Rect>): CachedSignalPathChain? {
    val density = LocalDensity.current
    return remember(cardBounds, density) {
        if (cardBounds.size != 4) return@remember null
        val cornerPx = with(density) { 16.dp.toPx() }
        val connXOff = with(density) { 29.dp.toPx() }
        val segments = mutableListOf<CachedSignalSegment>()
        var cursor = 0f
        cardBounds.forEachIndexed { idx, rect ->
            val cx = rect.left + connXOff
            val p = buildSignalCardBorderPath(rect, cornerPx, cx)
            val pm = PathMeasure().apply { setPath(p, false) }
            if (pm.length > 0f) {
                segments.add(CachedSignalSegment(pm, pm.length, cursor, cursor + pm.length))
                cursor += pm.length
            }
            if (idx < cardBounds.lastIndex) {
                val next = cardBounds[idx + 1]
                val bridge = Path().apply {
                    moveTo(cx, rect.bottom)
                    lineTo(next.left + connXOff, next.top)
                }
                val bm = PathMeasure().apply { setPath(bridge, false) }
                if (bm.length > 0f) {
                    segments.add(CachedSignalSegment(bm, bm.length, cursor, cursor + bm.length))
                    cursor += bm.length
                }
            }
        }
        CachedSignalPathChain(segments, cursor)
    }
}

@Composable
internal fun Modifier.drawSignalFlowOverlay(
    chain: CachedSignalPathChain?,
    animateFlow: Boolean,
    phaseProvider: () -> Float,
    accent: Color
): Modifier {
    val density = LocalDensity.current
    val segPath = remember { Path() }
    val bloomPaint = remember(accent, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(with(density) { 8.dp.toPx() }, BlurMaskFilter.Blur.NORMAL)
            color = accent.toArgb()
        }
    }
    val filamentPaint = remember(accent, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(with(density) { 2.dp.toPx() }, BlurMaskFilter.Blur.NORMAL)
            color = lerp(accent, Color.White, 0.55f).toArgb()
        }
    }

    return this.drawWithContent {
        drawContent()
        val phase = phaseProvider()
        val c = chain
        if (!animateFlow || phase < 0f || c == null || c.totalLength <= 0f) return@drawWithContent

        val fadeIn = (phase / 0.05f).coerceIn(0f, 1f)
        val fadeOut = ((1f - phase) / 0.06f).coerceIn(0f, 1f)
        val loopAlpha = minOf(fadeIn, fadeOut)
        if (loopAlpha <= 0.01f) return@drawWithContent

        val streak = 200.dp.toPx().coerceAtMost(c.totalLength * 0.45f)
        val head = phase * c.totalLength
        val tail = (head - streak).coerceAtLeast(0f)
        val span = head - tail
        val overlap = 2.dp.toPx()
        if (span <= 1f) return@drawWithContent

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            for (step in 0 until FLOW_SEGMENTS) {
                val t0 = step / FLOW_SEGMENTS.toFloat()
                val t1 = (step + 1) / FLOW_SEGMENTS.toFloat()
                val s0 = tail + span * t0
                val s1 = tail + span * t1 + if (step < FLOW_SEGMENTS - 1) overlap else 0f
                segPath.reset()
                for (seg in c.segments) {
                    val a = maxOf(s0, seg.cumStart)
                    val b = minOf(s1, seg.cumEnd)
                    if (b > a) seg.measure.getSegment(a - seg.cumStart, b - seg.cumStart, segPath, true)
                }
                if (segPath.isEmpty) continue
                val tm = (t0 + t1) * 0.5f
                val ease = tm * tm * tm
                val wPx = (0.9f + 1.3f * tm).dp.toPx()
                bloomPaint.alpha = (255f * 0.36f * ease * loopAlpha).toInt().coerceIn(0, 255)
                bloomPaint.strokeWidth = wPx * 4.5f
                nc.drawPath(segPath.asAndroidPath(), bloomPaint)
                filamentPaint.alpha = (255f * 0.82f * ease * loopAlpha).toInt().coerceIn(0, 255)
                filamentPaint.strokeWidth = wPx
                nc.drawPath(segPath.asAndroidPath(), filamentPaint)
            }
            val hLen = head.coerceIn(0f, c.totalLength)
            val tip = c.segments.firstOrNull { hLen <= it.cumEnd + 0.5f }
                ?.let { it.measure.getPosition((hLen - it.cumStart).coerceIn(0f, it.length)) }
            if (tip != null && !tip.isUnspecified) {
                bloomPaint.alpha = (255f * 0.34f * loopAlpha).toInt().coerceIn(0, 255)
                nc.drawCircle(tip.x, tip.y, 3.dp.toPx(), bloomPaint)
            }
        }
    }
}
