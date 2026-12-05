package com.example.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.entity.EnhancementParameters
import com.example.ui.components.BeforeAfterComparisonView
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraError
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSecondarySurface
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSuccess
import com.example.ui.theme.LumoraSurface
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LumoraPhotoEditorScreen(
    editorState: PhotoEditorUiState,
    onSplitFractionChange: (Float) -> Unit,
    onHoldOriginalChange: (Boolean) -> Unit,
    onIntensityChange: (Int) -> Unit,
    onApplyPreset: (String, EnhancementParameters, Int) -> Unit,
    onResetToOriginal: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveAndExport: (Boolean) -> Unit,
    onSharePhoto: () -> Unit,
    onLaunchAiStudio: () -> Unit
) {
    val context = LocalContext.current
    var liveSliderValue by remember(editorState.intensity) { mutableIntStateOf(editorState.intensity) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("photo_editor_screen")
    ) {
        // 1. Top Editor Bar: Photo Title, Undo/Redo, Reset Original, Share, Export
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = editorState.photoEntity?.title ?: "Lumora Natural Pro Editor",
                    style = MaterialTheme.typography.titleMedium,
                    color = LumoraPrimaryText,
                    maxLines = 1
                )
                val dims = editorState.photoEntity?.let { "${it.width}×${it.height} • ${it.isoInfo} • ${it.shutterInfo}" }
                    ?: "Non-Destructive Dual-File Workflow"
                Text(
                    text = dims,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumoraSecondaryText
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = editorState.canUndo && !editorState.isProcessing,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo Edit",
                        tint = if (editorState.canUndo) LumoraPrimaryText else LumoraSecondaryText.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = editorState.canRedo && !editorState.isProcessing,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo Edit",
                        tint = if (editorState.canRedo) LumoraPrimaryText else LumoraSecondaryText.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = onResetToOriginal,
                    enabled = !editorState.isProcessing,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = "Reset to Original",
                        tint = LumoraSecondaryAccent
                    )
                }

                IconButton(
                    onClick = { onSharePhoto() },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Photograph",
                        tint = LumoraPrimaryText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Main Interactive Before / After Comparison Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val origBmp = editorState.originalBitmap
            val enhBmp = editorState.enhancedBitmap
            if (origBmp != null && enhBmp != null) {
                BeforeAfterComparisonView(
                    originalBitmap = origBmp,
                    enhancedBitmap = enhBmp,
                    splitFraction = editorState.splitSliderFraction,
                    onSplitFractionChange = onSplitFractionChange,
                    isHoldingOriginalOnly = editorState.showOriginalHold,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LumoraSurface),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LumoraPrimaryAccent)
                }
            }

            // Bottom-left telemetry badge + Bottom-right "Hold Original" button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(LumoraBackground.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = null,
                        tint = LumoraSecondaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Skin Mask ${editorState.detectedSkinPercent}% • ${editorState.processingTimeMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumoraPrimaryText
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (editorState.showOriginalHold) LumoraPrimaryAccent else LumoraBackground.copy(alpha = 0.85f)
                        )
                        .border(1.dp, LumoraPrimaryAccent, RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onHoldOriginalChange(true)
                                    tryAwaitRelease()
                                    onHoldOriginalChange(false)
                                }
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("editor_hold_original_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Hold to View Full Original",
                            tint = if (editorState.showOriginalHold) LumoraBackground else LumoraPrimaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "HOLD ORIGINAL",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (editorState.showOriginalHold) LumoraBackground else LumoraPrimaryAccent
                        )
                    }
                }
            }

            if (editorState.isProcessing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(LumoraSurface.copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                        .border(1.dp, LumoraPrimaryAccent, RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = LumoraPrimaryAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Rendering Natural Pro Pipeline...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraPrimaryText
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Status / Error Banner
        editorState.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = LumoraSuccess,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        editorState.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.labelMedium,
                color = LumoraError,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        // 3. Natural Pro Telemetry Strip (Contrast, Vibrance, Highlights, Shadows, Sharpening, NR)
        val p = editorState.activeParameters
        val scale = liveSliderValue / 100f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ParameterTelemetryChip("Contrast", formatPct(p.contrastAdjustment * scale))
            ParameterTelemetryChip("Vibrance", formatPct(p.vibranceAdjustment * scale))
            ParameterTelemetryChip("Saturation", formatPct(p.saturationAdjustment * scale))
            ParameterTelemetryChip("Highlights", formatPct(p.highlightAdjustment * scale))
            ParameterTelemetryChip("Shadows", formatPct(p.shadowAdjustment * scale))
            ParameterTelemetryChip("Greens", formatPct(p.greenAdjustment * scale))
            ParameterTelemetryChip("Skies", formatPct(p.blueAdjustment * scale))
            ParameterTelemetryChip("Sharpen", formatPct(p.sharpeningAmount * scale))
            ParameterTelemetryChip("Noise Red.", formatPct(p.noiseReductionAmount * scale))
        }

        // 4. Enhancement Intensity Slider (0 to 100)
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NATURAL PRO INTENSITY (${editorState.activeProfileName})",
                        style = MaterialTheme.typography.labelLarge,
                        color = LumoraPrimaryText
                    )
                    Text(
                        text = if (liveSliderValue == 0) "0% (ORIGINAL)" else "$liveSliderValue%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (liveSliderValue == 0) LumoraSecondaryText else LumoraSecondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = liveSliderValue.toFloat(),
                    onValueChange = { liveSliderValue = it.roundToInt() },
                    onValueChangeFinished = { onIntensityChange(liveSliderValue) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = LumoraPrimaryAccent,
                        activeTrackColor = LumoraPrimaryAccent,
                        inactiveTrackColor = LumoraSecondarySurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_intensity_slider")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Calibrated Non-Generative Profile Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(
                Triple("Natural Pro", EnhancementParameters.naturalProDefault(), 82),
                Triple("Portrait Skin Safe", EnhancementParameters.portraitSkinSafePreset(), 84),
                Triple("Deep Foliage", EnhancementParameters.deepFoliageLandscapePreset(), 88),
                Triple("Golden Hour", EnhancementParameters.goldenHourPreset(), 85),
                Triple("Low-Light Night", EnhancementParameters.lowLightNightPreset(), 86),
                Triple("Original (0%)", EnhancementParameters.naturalProDefault(), 0)
            )
            presets.forEach { (name, presetParams, defaultInt) ->
                val isSelected = editorState.activeProfileName.startsWith(name) ||
                    (defaultInt == 0 && editorState.intensity == 0)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) LumoraPrimaryAccent else LumoraSecondarySurface)
                        .border(
                            1.dp,
                            if (isSelected) LumoraPrimaryAccent else LumoraElevatedBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onApplyPreset(name, presetParams, defaultInt) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("editor_preset_${name.lowercase().replace(" ", "_")}")
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) LumoraBackground else LumoraPrimaryText,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 6. Bottom Action Buttons: Tune in AI Studio | Save & Export High-Res to MediaStore
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onLaunchAiStudio,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("editor_open_ai_studio_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = LumoraSecondaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI Studio Tune",
                    style = MaterialTheme.typography.labelLarge,
                    color = LumoraPrimaryText
                )
            }

            Button(
                onClick = { onSaveAndExport(true) },
                enabled = !editorState.isProcessing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LumoraPrimaryAccent,
                    contentColor = LumoraBackground
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("editor_save_export_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Export High-Res",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ParameterTelemetryChip(label: String, valueText: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(LumoraSecondarySurface, RoundedCornerShape(8.dp))
            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LumoraSecondaryText
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = LumoraSecondaryAccent
        )
    }
}

private fun formatPct(value: Float): String {
    val pct = (value * 100f).roundToInt()
    return String.format(Locale.US, "%+d%%", pct)
}
