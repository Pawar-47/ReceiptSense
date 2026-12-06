package com.receiptsense.ui.icons

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The OEM receipt mark: the launcher icon drawn in Compose, for in-app branding, the onboarding
 * header, a splash screen and high-resolution bitmap export.
 *
 * It is the same drawing as `ic_launcher_foreground.xml`, on the same 108dp canvas: a crisp
 * white receipt with a royal blue outline and five scalloped top and bottom edges, a cyan scan
 * line across its middle, and an emerald warranty shield with a white check on its bottom-right.
 * Everything stays inside the 66dp safe zone (from 21 to 87), so no launcher mask clips it.
 */
@Composable
fun OemReceiptIcon(
    modifier: Modifier = Modifier,
    iconSize: Dp = 108.dp,
) {
    Canvas(modifier = modifier.size(iconSize)) {
        drawOemReceiptMark()
    }
}

/**
 * The same mark as a bitmap, for a splash screen, a share card or a store listing. The mark is
 * square, so [sizePx] is both its width and its height.
 */
fun oemReceiptIconBitmap(sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(bitmap.asImageBitmap()),
        size = Size(sizePx.toFloat(), sizePx.toFloat()),
    ) {
        drawOemReceiptMark()
    }
    return bitmap
}

/** The canvas the mark is drawn on, the same viewport as the launcher vector. */
private const val MarkSize = 108f

private val BgTopLeft = Color(0xFFF8FAFC)
private val BgBottomRight = Color(0xFFECEFF4)
private val ReceiptBlue = Color(0xFF0B57D0)
private val ReceiptFill = Color(0xFFFFFFFF)
private val ScanCyanCore = Color(0xFF38E8FF)
private val ScanCyanGlow = Color(0xFF00B8FF).copy(alpha = 0.32f)
private val ShieldGreenLeft = Color(0xFF16A34A)
private val ShieldGreenRight = Color(0xFF10B981)
private val SlipShadow = Color(0x140F172A)

/** One itemised line on the slip, in the mark's own 108dp coordinates. */
private class ItemBar(val left: Float, val top: Float, val width: Float, val height: Float)

private val ItemBars = listOf(
    ItemBar(40f, 32.6f, 26f, 2.6f),
    ItemBar(40f, 38.2f, 20f, 2.6f),
    ItemBar(40f, 43.8f, 24f, 2.6f),
    ItemBar(40f, 63.4f, 16f, 2.6f),
    ItemBar(40f, 69f, 12f, 2.6f),
)

private fun DrawScope.drawOemReceiptMark() {
    val unit = size.minDimension / MarkSize
    scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(BgTopLeft, BgBottomRight),
                start = Offset.Zero,
                end = Offset(MarkSize, MarkSize),
            ),
            size = Size(MarkSize, MarkSize),
        )

        val slip = slipPath()
        translate(top = 1.8f) { drawPath(slip, SlipShadow) }
        drawPath(slip, ReceiptFill)
        drawPath(
            path = slip,
            color = ReceiptBlue,
            style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        ItemBars.forEach { bar ->
            drawRoundRect(
                color = ReceiptBlue,
                topLeft = Offset(bar.left, bar.top),
                size = Size(bar.width, bar.height),
                cornerRadius = CornerRadius(bar.height / 2f),
            )
        }

        drawRoundRect(
            color = ScanCyanGlow,
            topLeft = Offset(26f, 49f),
            size = Size(56f, 11f),
            cornerRadius = CornerRadius(5.5f),
        )
        drawRoundRect(
            color = ScanCyanCore,
            topLeft = Offset(27f, 53f),
            size = Size(54f, 2.2f),
            cornerRadius = CornerRadius(1.1f),
        )

        val shield = shieldPath()
        drawPath(shield, Color.White, style = Stroke(width = 4.2f, join = StrokeJoin.Round))
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                colors = listOf(ShieldGreenLeft, ShieldGreenRight),
                start = Offset(56.5f, 61.5f),
                end = Offset(79.5f, 84.5f),
            ),
        )
        drawPath(
            path = checkPath(),
            color = Color.White,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** The slip: five scallops along the top and the bottom, straight sides between them. */
private fun slipPath(): Path = Path().apply {
    moveTo(34f, 27f)
    var x = 34f
    repeat(5) {
        cubicTo(x + 2.6f, 23.1f, x + 5.4f, 23.1f, x + 8f, 27f)
        x += 8f
    }
    lineTo(74f, 81f)
    x = 74f
    repeat(5) {
        cubicTo(x - 2.6f, 84.9f, x - 5.4f, 84.9f, x - 8f, 81f)
        x -= 8f
    }
    close()
}

/** The warranty shield, its top corners square and its foot a curve to a point. */
private fun shieldPath(): Path = Path().apply {
    moveTo(56.5f, 61.5f)
    lineTo(79.5f, 61.5f)
    lineTo(79.5f, 69.6f)
    cubicTo(79.5f, 76.9f, 74.3f, 82.1f, 68f, 84.5f)
    cubicTo(61.7f, 82.1f, 56.5f, 76.9f, 56.5f, 69.6f)
    close()
}

/** The check inside the shield, drawn as a white round-capped stroke. */
private fun checkPath(): Path = Path().apply {
    moveTo(62.4f, 70.8f)
    lineTo(66.2f, 74.6f)
    lineTo(73.6f, 65.8f)
}
