package com.unival.iotmanager.ui.theme

import androidx.compose.ui.graphics.Color
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.domain.model.SoilCondition

// Brand palette: red primary, white surfaces, grey secondary, green/yellow/red status.
val RedPrimary = Color(0xFFB3261E)
val RedPrimaryDark = Color(0xFFFFB4AB)
val RedContainer = Color(0xFFFFDAD6)
val RedContainerDark = Color(0xFF93000A)

val SuccessGreen = Color(0xFF2E7D32)
val SuccessGreenDark = Color(0xFF81C784)
val SuccessContainer = Color(0xFFD7F5DC)
val SuccessContainerDark = Color(0xFF1B5E20)

val WarningAmber = Color(0xFFF9A825)
val WarningAmberDark = Color(0xFFFFD54F)
val WarningContainer = Color(0xFFFFF3CD)
val WarningContainerDark = Color(0xFF5D4200)

val DangerRed = Color(0xFFD32F2F)
val DangerRedDark = Color(0xFFEF9A9A)
val DangerContainer = Color(0xFFFFE1E1)
val DangerContainerDark = Color(0xFF6B1F1F)

val NeutralGrey = Color(0xFF6F7276)
val SurfaceGrey = Color(0xFFF4F4F5)
val OutlineGrey = Color(0xFFD9D9DD)
val DarkBackground = Color(0xFF121214)
val DarkSurface = Color(0xFF1C1C1F)

fun SoilCondition?.indicatorColor(): Color = when (this) {
    SoilCondition.DRY -> DangerRed
    SoilCondition.IDEAL -> SuccessGreen
    SoilCondition.WET -> WarningAmber
    null -> NeutralGrey
}

fun ConnectionStatus.indicatorColor(): Color = when (this) {
    ConnectionStatus.ONLINE -> SuccessGreen
    ConnectionStatus.OFFLINE -> DangerRed
    ConnectionStatus.UNKNOWN -> NeutralGrey
}
