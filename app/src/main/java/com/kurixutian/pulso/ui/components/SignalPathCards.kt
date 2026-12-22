package com.kurixutian.pulso.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.ui.theme.LocalAppUiFontFamily
import com.kurixutian.pulso.ui.theme.TabularTelemetry

@Composable
internal fun SignalPathStageRow(
    stageTitle: String,
    primaryLine: String,
    secondaryLine: String,
    icon: ImageVector,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    fill: Color,
    border: Color,
    showConnectorBelow: Boolean,
    onCardCoordinates: (LayoutCoordinates) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .onGloballyPositioned(onCardCoordinates)
                .clip(RoundedCornerShape(16.dp))
                .background(fill)
                .liquidGlassBorder(0.5.dp, border, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stageTitle,
                    fontFamily = LocalAppUiFontFamily.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = subtleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = primaryLine,
                    style = TabularTelemetry.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (secondaryLine.isNotBlank()) {
                    Text(
                        text = secondaryLine,
                        style = TabularTelemetry.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                        color = subtleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showConnectorBelow) {
            Box(
                modifier = Modifier
                    .padding(start = 26.dp)
                    .width(6.dp)
                    .height(14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .background(accentColor.copy(alpha = 0.30f))
                )
            }
        }
    }
}

internal class CachedSignalSegment(
    val measure: PathMeasure,
    val length: Float,
    val cumStart: Float,
    val cumEnd: Float
)

internal class CachedSignalPathChain(
    val segments: List<CachedSignalSegment>,
    val totalLength: Float
)

internal fun buildSignalCardBorderPath(rect: Rect, corner: Float, connectorX: Float): Path {
    val c = corner.coerceIn(0f, minOf(rect.width, rect.height) / 2f)
    val x = connectorX.coerceIn(rect.left + c, rect.right - c)
    val topRight = Rect(rect.right - 2f * c, rect.top, rect.right, rect.top + 2f * c)
    val bottomRight = Rect(rect.right - 2f * c, rect.bottom - 2f * c, rect.right, rect.bottom)
    val bottomLeft = Rect(rect.left, rect.bottom - 2f * c, rect.left + 2f * c, rect.bottom)
    val topLeft = Rect(rect.left, rect.top, rect.left + 2f * c, rect.top + 2f * c)
    return Path().apply {
        moveTo(x, rect.top)
        lineTo(rect.right - c, rect.top)
        arcTo(topRight, 270f, 90f, false)
        lineTo(rect.right, rect.bottom - c)
        arcTo(bottomRight, 0f, 90f, false)
        lineTo(rect.left + c, rect.bottom)
        arcTo(bottomLeft, 90f, 90f, false)
        lineTo(rect.left, rect.top + c)
        arcTo(topLeft, 180f, 90f, false)
        lineTo(x, rect.top)
        lineTo(rect.left + c, rect.top)
        arcTo(topLeft, 270f, -90f, false)
        lineTo(rect.left, rect.bottom - c)
        arcTo(bottomLeft, 180f, -90f, false)
        lineTo(x, rect.bottom)
    }
}
