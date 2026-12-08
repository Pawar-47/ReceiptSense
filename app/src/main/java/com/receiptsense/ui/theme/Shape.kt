package com.receiptsense.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Samsung One UI 9 concentric continuous-corner shape system. */
val ReceiptSenseShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val OneUiCardRadius = 26.dp
val CardShape = RoundedCornerShape(26.dp)
val ControlShape = RoundedCornerShape(18.dp)
val PillShape = RoundedCornerShape(percent = 50)
