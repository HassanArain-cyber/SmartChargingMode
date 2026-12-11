package com.smartchargingmode

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PremiumDashboard(
    percent: Int?, status: String, plugged: Boolean,
    names: List<String>, values: Map<String, String>,
    showBattery: Boolean, textColor: Color, accent: Color,
    batteryScale: Float, widgetScale: Float, opacity: Float
) {
    val muted = textColor.copy(alpha = .68f)
    val progress by animateFloatAsState((percent ?: 0).coerceIn(0, 100) / 100f, label = "battery")
    if (showBattery) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(216.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val line = 8.dp.toPx()
                    val inset = 13.dp.toPx()
                    val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
                    val origin = Offset(inset, inset)
                    drawArc(textColor.copy(alpha = .12f), -90f, 360f, false, origin, arcSize, style = Stroke(line, cap = StrokeCap.Round))
                    if (progress > 0f) drawArc(Brush.sweepGradient(listOf(accent.copy(alpha = .45f), accent, accent)), -90f, 360f * progress, false, origin, arcSize, style = Stroke(line, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (plugged) "⚡  POWER CONNECTED" else "ON BATTERY", color = accent, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
                    Text(percent?.let { "$it%" } ?: "—", color = textColor, fontSize = (55 * batteryScale).coerceAtMost(74f).sp, fontWeight = FontWeight.Light)
                    Text(status, color = muted, fontSize = 13.sp)
                }
            }
        }
    }
    val shape = RoundedCornerShape(22.dp)
    val surface = Color.Black.copy(alpha = opacity.coerceIn(.15f, .95f))
    names.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { name ->
                val value = values[name] ?: "Unavailable"
                val lines = value.split("\n", limit = 2)
                val main = lines.first().substringBefore(" · battery-side").substringBefore(" · average")
                val detail = when {
                    lines.size > 1 -> lines[1]
                    name == "Estimated power" && value.contains("average") -> "Battery-side · average"
                    name == "Estimated power" -> "Battery-side estimate"
                    name == "Current" && value.contains("average") -> "Average reading"
                    else -> null
                }
                Column(Modifier.weight(1f).background(surface, shape).border(1.dp, textColor.copy(alpha = .10f), shape).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(name.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .8.sp)
                    Text(main, color = textColor, fontSize = ((if (name == "Display") 16f else 23f) * widgetScale).sp, fontWeight = FontWeight.Medium)
                    if (detail != null) Text(detail, color = muted, fontSize = (11 * widgetScale).sp, lineHeight = (15 * widgetScale).sp)
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
