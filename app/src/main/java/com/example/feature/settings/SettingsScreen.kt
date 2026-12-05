package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.camera.CameraHardwareProfile
import com.example.data.local.AISettingsEntity
import com.example.data.local.CameraSettingsEntity
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSuccess
import com.example.ui.theme.LumoraSurface
import kotlin.math.roundToInt

@Composable
fun LumoraSettingsScreen(
    cameraSettings: CameraSettingsEntity,
    aiSettings: AISettingsEntity,
    hardwareProfiles: List<CameraHardwareProfile>,
    availableStorageMb: Long,
    photoCount: Int,
    onUpdateCameraSettings: ((CameraSettingsEntity) -> CameraSettingsEntity) -> Unit,
    onUpdateAISettings: ((AISettingsEntity) -> AISettingsEntity) -> Unit
) {
    val primaryHw = hardwareProfiles.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("settings_screen")
    ) {
        Text(
            text = "Camera & AI Architecture Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = LumoraPrimaryText
        )
        Text(
            text = "Hardware capabilities, non-destructive output format, and privacy controls",
            style = MaterialTheme.typography.bodyMedium,
            color = LumoraSecondaryText
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 1. Queried Camera2 Hardware Capabilities Card
        SettingsSectionCard(title = "1. QUERIED OPTICAL HARDWARE CAPABILITIES") {
            if (primaryHw != null) {
                HardwareSpecRow("Primary Sensor", primaryHw.lensFacingLabel)
                HardwareSpecRow("Camera2 Hardware Level", primaryHw.hardwareLevelLabel)
                HardwareSpecRow("Max JPEG Sensor Output", primaryHw.maxJpegResolution)
                HardwareSpecRow(
                    "RAW / DNG Sensor Support",
                    if (primaryHw.supportsRawDng) "Supported (JPEG + DNG)" else "Not Supported by Hardware (Graceful JPEG Fallback)"
                )
                HardwareSpecRow(
                    "Ultra HDR (JPEG_R) Support",
                    if (primaryHw.supportsUltraHdrJpegR) "Supported (10-bit Gainmap)" else "Standard SDR Output"
                )
                HardwareSpecRow("Max Optical/Digital Zoom", "${primaryHw.maxDigitalZoom}x")
                HardwareSpecRow("AE Compensation Range", primaryHw.exposureCompensationRangeLabel)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Capture Resolution, Output Format & Quality
        SettingsSectionCard(title = "2. CAPTURE RESOLUTION & OUTPUT FORMAT") {
            Text(
                text = "Target Sensor Resolution",
                style = MaterialTheme.typography.labelLarge,
                color = LumoraPrimaryText
            )
            val resolutions = primaryHw?.supportedResolutions ?: listOf("4032x3024", "3840x2160", "2560x1920")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
            ) {
                resolutions.take(3).forEach { res ->
                    FilterChip(
                        selected = cameraSettings.resolution.contains(res),
                        onClick = { onUpdateCameraSettings { it.copy(resolution = res) } },
                        label = { Text(res) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LumoraPrimaryAccent,
                            selectedLabelColor = LumoraBackground
                        )
                    )
                }
            }

            // JPEG Export Quality Slider (85% to 100%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("JPEG Export Quality (Never Downscaled)", style = MaterialTheme.typography.labelLarge, color = LumoraPrimaryText)
                Text("${cameraSettings.jpegQuality}%", style = MaterialTheme.typography.labelMedium, color = LumoraSecondaryAccent)
            }
            Slider(
                value = cameraSettings.jpegQuality.toFloat(),
                onValueChange = { q -> onUpdateCameraSettings { it.copy(jpegQuality = q.roundToInt()) } },
                valueRange = 85f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = LumoraPrimaryAccent,
                    activeTrackColor = LumoraPrimaryAccent
                )
            )

            SettingsToggleRow(
                title = "RAW / DNG Capture Preference",
                subtitle = if (primaryHw?.supportsRawDng == true) {
                    "Capture simultaneous DNG + JPEG when supported"
                } else {
                    "Sensor does not expose RAW_SENSOR; safely defaults to maximum quality JPEG"
                },
                checked = cameraSettings.rawEnabled,
                onCheckedChange = { enabled -> onUpdateCameraSettings { it.copy(rawEnabled = enabled) } }
            )

            SettingsToggleRow(
                title = "Ultra HDR Gainmap Preference",
                subtitle = "Enable Android 14+ JPEG_R Ultra HDR when supported across output pipeline",
                checked = cameraSettings.hdrPreference,
                onCheckedChange = { enabled -> onUpdateCameraSettings { it.copy(hdrPreference = enabled) } }
            )

            SettingsToggleRow(
                title = "Composition Grid Overlay",
                subtitle = "Display Rule-of-Thirds alignment grid on live viewfinder",
                checked = cameraSettings.gridEnabled,
                onCheckedChange = { enabled -> onUpdateCameraSettings { it.copy(gridEnabled = enabled) } }
            )

            SettingsToggleRow(
                title = "Camera Shutter Sound",
                subtitle = "Play acoustic shutter click when device ringer is normal",
                checked = cameraSettings.shutterSoundEnabled,
                onCheckedChange = { enabled -> onUpdateCameraSettings { it.copy(shutterSoundEnabled = enabled) } }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Natural Pro Engine & Hybrid AI Settings
        SettingsSectionCard(title = "3. NATURAL PRO ENGINE & HYBRID AI PRIVACY") {
            SettingsToggleRow(
                title = "Auto-Enhance Captures with Natural Pro",
                subtitle = "Automatically render the 17-stage Natural Pro version while saving the original separately",
                checked = aiSettings.autoEnhancementEnabled,
                onCheckedChange = { enabled -> onUpdateAISettings { it.copy(autoEnhancementEnabled = enabled) } }
            )

            // Default Enhancement Intensity (0..100)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Default Natural Pro Intensity", style = MaterialTheme.typography.labelLarge, color = LumoraPrimaryText)
                Text("${aiSettings.enhancementIntensity}%", style = MaterialTheme.typography.labelMedium, color = LumoraSecondaryAccent)
            }
            Slider(
                value = aiSettings.enhancementIntensity.toFloat(),
                onValueChange = { v -> onUpdateAISettings { it.copy(enhancementIntensity = v.roundToInt()) } },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = LumoraSecondaryAccent,
                    activeTrackColor = LumoraSecondaryAccent
                ),
                modifier = Modifier.testTag("settings_default_intensity_slider")
            )

            SettingsToggleRow(
                title = "On-Device Local Scene & Face Protection",
                subtitle = "Run offline luminance/chromaticity analysis & facial skin protection masks locally",
                checked = aiSettings.localAnalysisEnabled,
                onCheckedChange = { enabled -> onUpdateAISettings { it.copy(localAnalysisEnabled = enabled) } }
            )

            SettingsToggleRow(
                title = "Explicit Cloud Gemini Analysis Consent",
                subtitle = "Allow on-demand cloud Gemini scene recommendations & Creative AI Lab via Firebase AI Logic + App Check",
                checked = aiSettings.cloudAnalysisEnabled,
                onCheckedChange = { enabled -> onUpdateAISettings { it.copy(cloudAnalysisEnabled = enabled) } }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Storage Management & Privacy Transparency
        SettingsSectionCard(title = "4. STORAGE MANAGEMENT & PRIVACY ARCHITECTURE") {
            HardwareSpecRow("Available Device Storage", "$availableStorageMb MB free")
            HardwareSpecRow("Dual-File Photo Pairs Stored", "$photoCount pairs (Original + Natural Pro)")
            HardwareSpecRow("Non-Destructive Guarantee", "Active (Original URI never overwritten)")
            HardwareSpecRow("Cloud Security Attestation", "Firebase App Check + Zero hardcoded keys")
            HardwareSpecRow("Application Build Version", "Lumora AI Camera v1.0.0 (API 36)")
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LumoraSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = LumoraSecondaryAccent
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun HardwareSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LumoraSecondaryText,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = LumoraPrimaryText,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = LumoraPrimaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LumoraSecondaryText
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumoraBackground,
                checkedTrackColor = LumoraSuccess
            )
        )
    }
}
