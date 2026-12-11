package com.smartchargingmode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
internal fun FreeWidgetCanvas(
    names: List<String>,
    values: Map<String, String>,
    placements: Map<String, WidgetPlacement>,
    textColor: Color,
    accent: Color,
    background: Color,
    opacity: Float,
    editing: Boolean = false,
    selected: String = BATTERY_WIDGET,
    onSelect: (String) -> Unit = {},
    onChange: (String, WidgetPlacement) -> Unit = { _, _ -> }
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(720.dp)
            .background(background, RoundedCornerShape(18.dp))
            .then(if (editing) Modifier.border(1.dp, accent.copy(alpha = .45f), RoundedCornerShape(18.dp)) else Modifier)
            .padding(6.dp)
    ) {
        val canvasWidth = maxWidth
        val canvasHeight = maxHeight
        val density = LocalDensity.current
        names.forEach { name ->
            key(name) {
                val p = (placements[name] ?: defaultPlacement(name)).sanitized()
                val cardWidth = canvasWidth * p.width
                val cardHeight = when (name) {
                    BATTERY_WIDGET -> 144.dp
                    "Temperature", "Display" -> 132.dp
                    else -> 112.dp
                }
                val travelX = (canvasWidth - cardWidth).coerceAtLeast(0.dp)
                val travelY = (canvasHeight - cardHeight).coerceAtLeast(0.dp)
                val xPx = with(density) { travelX.toPx() }
                val yPx = with(density) { travelY.toPx() }
                val currentPlacement by rememberUpdatedState(p)
                val changePlacement by rememberUpdatedState(onChange)
                val selectWidget by rememberUpdatedState(onSelect)
                val chosen = editing && selected == name
                val shape = RoundedCornerShape(16.dp)
                val gesture = if (editing) Modifier
                    .clickable { onSelect(name) }
                    .pointerInput(name, xPx, yPx) {
                        var working = currentPlacement
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                working = currentPlacement
                                selectWidget(name)
                            },
                            onDragEnd = { changePlacement(name, working) },
                            onDragCancel = { changePlacement(name, working) }
                        ) { change, amount ->
                            change.consume()
                            working = working.moved(amount.x, amount.y, xPx, yPx)
                            changePlacement(name, working)
                        }
                    } else Modifier
                Box(
                    Modifier.offset(x = travelX * p.x, y = travelY * p.y)
                        .width(cardWidth).height(cardHeight)
                        .zIndex(if (chosen) 1f else 0f)
                        .background(Color.Black.copy(alpha = opacity), shape)
                        .then(if (chosen) Modifier.border(2.dp, accent, shape) else Modifier)
                        .then(gesture),
                    contentAlignment = if (name == BATTERY_WIDGET) Alignment.Center else Alignment.TopStart
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(10.dp),
                        horizontalAlignment = if (name == BATTERY_WIDGET) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        Text(name, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        val baseSize = if (name == BATTERY_WIDGET) {
                            if (p.width < .65f) 38f else 52f
                        } else if (p.width < .65f) 13f else 16f
                        Text(values[name] ?: "Unavailable", color = textColor,
                            fontSize = (baseSize * p.scale).sp,
                            lineHeight = (baseSize * p.scale * 1.2f).sp,
                            fontWeight = if (name == BATTERY_WIDGET) FontWeight.Light else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlacementControls(
    names: List<String>,
    selected: String,
    placement: WidgetPlacement,
    onSelect: (String) -> Unit,
    onChange: (WidgetPlacement) -> Unit,
    onReset: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Text("Select a widget, then hold and drag it in the preview. Sliders also allow precise placement.", style = MaterialTheme.typography.bodySmall)
    Box {
        OutlinedButton(onClick = { menuOpen = true }) { Text(selected) }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            names.forEach { name ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(name); menuOpen = false })
            }
        }
    }
    Text("Width")
    Slider(value = placement.width, onValueChange = { onChange(placement.copy(width = it)) }, valueRange = .48f..1f)
    Text("Horizontal position")
    Slider(value = placement.x, onValueChange = { onChange(placement.copy(x = it)) }, enabled = placement.width < 1f)
    Text("Vertical position")
    Slider(value = placement.y, onValueChange = { onChange(placement.copy(y = it)) })
    Text("Individual text size")
    Slider(value = placement.scale, onValueChange = { onChange(placement.copy(scale = it)) }, valueRange = .8f..1.3f)
    OutlinedButton(onClick = onReset) { Text("Reset all positions and sizes") }
}
