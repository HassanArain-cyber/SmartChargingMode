package com.smartchargingmode

internal const val BATTERY_WIDGET = "Battery percentage"
internal val dashboardWidgetNames = listOf(BATTERY_WIDGET, "Temperature", "Voltage", "Current", "Estimated power", "Status", "Display")

internal data class WidgetPlacement(
    val x: Float = 0f, val y: Float = 0f, val width: Float = 1f, val scale: Float = 1f
) {
    fun sanitized() = WidgetPlacement(
        x.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
        y.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
        width.takeIf { it.isFinite() }?.coerceIn(.48f, 1f) ?: 1f,
        scale.takeIf { it.isFinite() }?.coerceIn(.8f, 1.3f) ?: 1f
    )
    fun moved(dx: Float, dy: Float, travelX: Float, travelY: Float): WidgetPlacement =
        copy(x = if (travelX > 0f) x + dx / travelX else x,
             y = if (travelY > 0f) y + dy / travelY else y).sanitized()
    fun encode() = listOf(x, y, width, scale).joinToString(",")
}

internal fun parsePlacement(raw: String?, fallback: WidgetPlacement): WidgetPlacement {
    val parts = raw?.split(",")?.mapNotNull { it.toFloatOrNull() }
    if (parts == null || parts.size != 4 || parts.any { !it.isFinite() }) return fallback
    return WidgetPlacement(parts[0], parts[1], parts[2], parts[3]).sanitized()
}

internal fun defaultPlacement(name: String): WidgetPlacement = when (name) {
    BATTERY_WIDGET -> WidgetPlacement(0f, 0f, 1f)
    "Temperature" -> WidgetPlacement(0f, .28f, 1f)
    "Voltage" -> WidgetPlacement(0f, .50f, .48f)
    "Current" -> WidgetPlacement(1f, .50f, .48f)
    "Estimated power" -> WidgetPlacement(0f, .72f, .48f)
    "Status" -> WidgetPlacement(1f, .72f, .48f)
    else -> WidgetPlacement(0f, 1f, 1f)
}
