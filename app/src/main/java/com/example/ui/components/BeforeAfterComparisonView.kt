package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSurface
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive Before / After comparison viewport that renders both Original and Enhanced
 * bitmaps at identical aspect-preserved dimensions and clips along a draggable vertical split divider.
 */
@Composable
fun BeforeAfterComparisonView(
    originalBitmap: Bitmap,
    enhancedBitmap: Bitmap,
    splitFraction: Float,
    onSplitFractionChange: (Float) -> Unit,
    isHoldingOriginalOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    var containerWidthPx by remember { mutableFloatStateOf(1f) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }

    val origImage = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val enhImage = remember(enhancedBitmap) { enhancedBitmap.asImageBitmap() }

    val effectiveFraction = if (isHoldingOriginalOnly) 1.0f else splitFraction.coerceIn(0.02f, 0.98f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(LumoraBackground)
            .border(1.dp, Color(0xFF232B3A), RoundedCornerShape(16.dp))
            .onSizeChanged { size ->
                containerWidthPx = size.width.toFloat().coerceAtLeast(1f)
                containerHeightPx = size.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / containerWidthPx).coerceIn(0.02f, 0.98f)
                    onSplitFractionChange(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / containerWidthPx).coerceIn(0.02f, 0.98f)
                    onSplitFractionChange(fraction)
                }
            }
            .testTag("before_after_comparison_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasW = size.width
            val canvasH = size.height
            val bmpW = origImage.width.toFloat().coerceAtLeast(1f)
            val bmpH = origImage.height.toFloat().coerceAtLeast(1f)

            val scale = min(canvasW / bmpW, canvasH / bmpH)
            val drawW = (bmpW * scale).roundToInt()
            val drawH = (bmpH * scale).roundToInt()
            val offsetX = ((canvasW - drawW) / 2f).roundToInt()
            val offsetY = ((canvasH - drawH) / 2f).roundToInt()

            val dstOffset = IntOffset(offsetX, offsetY)
            val dstSize = IntSize(drawW, drawH)

            // 1. Draw full Enhanced image (Right side / base)
            drawImage(
                image = enhImage,
                dstOffset = dstOffset,
                dstSize = dstSize
            )

            // 2. Clip left side to splitX and draw Original untouched image at exact matched coordinates
            val splitX = canvasW * effectiveFraction
            clipRect(left = 0f, top = 0f, right = splitX, bottom = canvasH) {
                drawImage(
                    image = origImage,
                    dstOffset = dstOffset,
                    dstSize = dstSize
                )
            }

            // 3. Draw vertical comparison line
            drawLine(
                color = LumoraPrimaryAccent,
                start = Offset(splitX, 0f),
                end = Offset(splitX, canvasH),
                strokeWidth = 2.5.dp.toPx()
            )
        }

        // Top floating BEFORE / AFTER badges
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .background(LumoraSurface.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "BEFORE • ORIGINAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraPrimaryText
                )
            }

            Box(
                modifier = Modifier
                    .background(LumoraSurface.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
                    .border(1.dp, LumoraSecondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "AFTER • NATURAL PRO",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraSecondaryAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Draggable thumb handle on the divider line
        val density = LocalDensity.current
        val handleSizePx = with(density) { 44.dp.toPx() }
        val splitXPx = containerWidthPx * effectiveFraction
        val offsetXInt = (splitXPx - handleSizePx / 2f).roundToInt()
        val offsetYInt = ((containerHeightPx - handleSizePx) / 2f).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetXInt, offsetYInt) }
                .size(44.dp)
                .clip(CircleShape)
                .background(LumoraPrimaryAccent)
                .border(2.dp, LumoraPrimaryText, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CompareArrows,
                contentDescription = "Drag Before After Split Handle",
                tint = LumoraBackground,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
