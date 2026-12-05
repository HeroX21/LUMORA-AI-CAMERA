package com.example.feature.studio

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ai.CreativeAspectRatio
import com.example.core.ai.CreativeImageModel
import com.example.core.ai.CreativeImageSize
import com.example.data.local.AISettingsEntity
import com.example.ui.CreativeLabUiState
import com.example.ui.StudioCritiqueUiState
import com.example.ui.StudioSceneUiState
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraError
import com.example.ui.theme.LumoraGoldenWarning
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
fun LumoraAIStudioScreen(
    aiSettings: AISettingsEntity,
    studioTargetBitmap: Bitmap?,
    studioEnhancedPreview: Bitmap?,
    studioSceneState: StudioSceneUiState,
    studioCritiqueState: StudioCritiqueUiState,
    creativeLabState: CreativeLabUiState,
    onToggleCloudConsent: (Boolean) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onRunLocalAnalysis: () -> Unit,
    onRunCloudGeminiSceneAnalysis: () -> Unit,
    onRunHighThinkingCritique: (String) -> Unit,
    onGenerateCreativeImage: (String, Boolean, CreativeImageModel, CreativeImageSize, CreativeAspectRatio) -> Unit,
    onSaveCreativeResultToGallery: () -> Unit,
    onOpenInEditor: () -> Unit
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportPhotoUri(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .testTag("ai_studio_screen")
    ) {
        // Top Header + Cloud Consent Switch + Photo Picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lumora Hybrid AI Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumoraPrimaryText
                )
                Text(
                    text = "On-Device Local Intelligence + Protected Firebase AI Logic",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraSecondaryText
                )
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("studio_pick_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Upload Photo for Analysis",
                    tint = LumoraPrimaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upload Photo", color = LumoraPrimaryText)
            }
        }

        // Explicit Cloud Processing Consent Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = if (aiSettings.cloudAnalysisEnabled) LumoraSecondaryAccent else LumoraSecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Cloud Gemini Analysis Consent",
                            style = MaterialTheme.typography.labelLarge,
                            color = LumoraPrimaryText
                        )
                        Text(
                            text = if (aiSettings.cloudAnalysisEnabled) {
                                "Consented • Protected by Firebase App Check"
                            } else {
                                "Offline Local Mode Only (Enable to use Gemini Cloud)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (aiSettings.cloudAnalysisEnabled) LumoraSecondaryAccent else LumoraSecondaryText
                        )
                    }
                }
                Switch(
                    checked = aiSettings.cloudAnalysisEnabled,
                    onCheckedChange = onToggleCloudConsent,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LumoraBackground,
                        checkedTrackColor = LumoraSecondaryAccent
                    ),
                    modifier = Modifier.testTag("studio_cloud_consent_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Studio Mode Tabs: Tab 0 = Scene Intelligence & Deep Critique | Tab 1 = Creative AI Lab
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = LumoraSurface,
            contentColor = LumoraPrimaryAccent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                text = {
                    Text(
                        "1. Scene Intelligence & Critique",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("studio_tab_scene_intelligence")
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                text = {
                    Text(
                        "2. Creative AI Lab (Generative)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("studio_tab_creative_lab")
            )
        }

        if (selectedTabIndex == 0) {
            SceneIntelligenceTabContent(
                studioTargetBitmap = studioTargetBitmap,
                studioEnhancedPreview = studioEnhancedPreview,
                studioSceneState = studioSceneState,
                studioCritiqueState = studioCritiqueState,
                onRunLocalAnalysis = onRunLocalAnalysis,
                onRunCloudGeminiSceneAnalysis = onRunCloudGeminiSceneAnalysis,
                onRunHighThinkingCritique = onRunHighThinkingCritique,
                onOpenInEditor = onOpenInEditor
            )
        } else {
            CreativeAILabTabContent(
                studioTargetBitmap = studioTargetBitmap,
                creativeLabState = creativeLabState,
                onGenerateCreativeImage = onGenerateCreativeImage,
                onSaveCreativeResultToGallery = onSaveCreativeResultToGallery
            )
        }
    }
}

@Composable
private fun SceneIntelligenceTabContent(
    studioTargetBitmap: Bitmap?,
    studioEnhancedPreview: Bitmap?,
    studioSceneState: StudioSceneUiState,
    studioCritiqueState: StudioCritiqueUiState,
    onRunLocalAnalysis: () -> Unit,
    onRunCloudGeminiSceneAnalysis: () -> Unit,
    onRunHighThinkingCritique: (String) -> Unit,
    onOpenInEditor: () -> Unit
) {
    var customCritiqueQuestion by remember {
        mutableStateOf("Evaluate dynamic range, highlight roll-off, skin-tone accuracy, and composition balance.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
        // Side-by-Side Original vs Natural Pro Enhanced Previews
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LumoraSurface)
                    .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
            ) {
                if (studioTargetBitmap != null) {
                    Image(
                        bitmap = remember(studioTargetBitmap) { studioTargetBitmap.asImageBitmap() },
                        contentDescription = "Original Photograph",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(LumoraBackground.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("ORIGINAL", style = MaterialTheme.typography.labelSmall, color = LumoraPrimaryText)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LumoraSurface)
                    .border(1.dp, LumoraSecondaryAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                val previewBmp = studioEnhancedPreview ?: studioTargetBitmap
                if (previewBmp != null) {
                    Image(
                        bitmap = remember(previewBmp) { previewBmp.asImageBitmap() },
                        contentDescription = "Natural Pro Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(LumoraBackground.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("NATURAL PRO", style = MaterialTheme.typography.labelSmall, color = LumoraSecondaryAccent)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Action Row: Local On-Device Analysis vs Cloud Gemini Structured Analysis
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onRunLocalAnalysis,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("studio_run_local_analysis_button")
            ) {
                Icon(Icons.Default.Memory, contentDescription = null, tint = LumoraSecondaryAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Local Analysis", color = LumoraPrimaryText)
            }

            Button(
                onClick = onRunCloudGeminiSceneAnalysis,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LumoraPrimaryAccent,
                    contentColor = LumoraBackground
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("studio_run_gemini_scene_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gemini Tune", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Scene Analysis & Validated EnhancementParameters Output Card
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                when (studioSceneState) {
                    is StudioSceneUiState.Idle -> {
                        Text(
                            text = "Tap 'Local Analysis' for offline scene classification or 'Gemini Tune' for cloud structured parameter recommendations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraSecondaryText
                        )
                    }
                    is StudioSceneUiState.AnalyzingLocal -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = LumoraSecondaryAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Running on-device histogram & facial skin-region detection...", color = LumoraPrimaryText)
                        }
                    }
                    is StudioSceneUiState.AnalyzingCloudGemini -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = LumoraPrimaryAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Gemini analyzing scene & validating EnhancementParameters JSON...", color = LumoraPrimaryText)
                        }
                    }
                    is StudioSceneUiState.Error -> {
                        Text(
                            text = "Error: ${studioSceneState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraError
                        )
                    }
                    is StudioSceneUiState.Success -> {
                        val p = studioSceneState.parameters
                        Text(
                            text = studioSceneState.sourceLabel.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelMedium,
                            color = LumoraSecondaryAccent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Scene: ${p.sceneType.displayName} • Lighting: ${p.lightingType.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = LumoraPrimaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = p.recommendationSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraSecondaryText
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Validated Parameter Grid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioParamBadge("Exposure", p.exposureAdjustment)
                            StudioParamBadge("Temp", p.temperatureAdjustment)
                            StudioParamBadge("Highlights", p.highlightAdjustment)
                            StudioParamBadge("Shadows", p.shadowAdjustment)
                            StudioParamBadge("Contrast", p.contrastAdjustment)
                            StudioParamBadge("Vibrance", p.vibranceAdjustment)
                            StudioParamBadge("Greens", p.greenAdjustment)
                            StudioParamBadge("Blues", p.blueAdjustment)
                            StudioParamBadge("Sharpen", p.sharpeningAmount)
                            StudioParamBadge("Noise Red.", p.noiseReductionAmount)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onOpenInEditor,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Compare & Fine-Tune in Before/After Editor", color = LumoraPrimaryAccent)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Deep High-Thinking Photographic Critique Section (ThinkingLevel.HIGH)
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = LumoraPrimaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Deep Thinking Photographic Critique (ThinkingLevel.HIGH)",
                            style = MaterialTheme.typography.titleMedium,
                            color = LumoraPrimaryText
                        )
                        Text(
                            text = "Advanced optical reasoning for complex lighting, composition, and grading questions",
                            style = MaterialTheme.typography.labelSmall,
                            color = LumoraSecondaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = customCritiqueQuestion,
                    onValueChange = { customCritiqueQuestion = it },
                    label = { Text("Ask an optical or grading question about this photo") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LumoraPrimaryAccent,
                        unfocusedBorderColor = LumoraElevatedBorder,
                        focusedTextColor = LumoraPrimaryText,
                        unfocusedTextColor = LumoraPrimaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_critique_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onRunHighThinkingCritique(customCritiqueQuestion) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumoraSecondaryAccent,
                        contentColor = LumoraBackground
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_run_critique_button")
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Run High-Thinking Optical Critique", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (studioCritiqueState) {
                    is StudioCritiqueUiState.Idle -> Unit
                    is StudioCritiqueUiState.Thinking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = LumoraSecondaryAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Deep reasoning active (ThinkingLevel.HIGH)... evaluating optical characteristics...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumoraSecondaryAccent
                            )
                        }
                    }
                    is StudioCritiqueUiState.Streaming -> {
                        Text(
                            text = studioCritiqueState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraPrimaryText
                        )
                    }
                    is StudioCritiqueUiState.Success -> {
                        Text(
                            text = studioCritiqueState.fullCritique,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraPrimaryText
                        )
                    }
                    is StudioCritiqueUiState.Error -> {
                        Text(
                            text = "Critique Error: ${studioCritiqueState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreativeAILabTabContent(
    studioTargetBitmap: Bitmap?,
    creativeLabState: CreativeLabUiState,
    onGenerateCreativeImage: (String, Boolean, CreativeImageModel, CreativeImageSize, CreativeAspectRatio) -> Unit,
    onSaveCreativeResultToGallery: () -> Unit
) {
    var promptText by remember {
        mutableStateOf("A serene alpine glass cabin at golden hour surrounded by deep emerald pine trees and realistic azure sky")
    }
    var useCurrentPhotoAsReference by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(CreativeImageModel.NANO_BANANA) }
    var selectedSize by remember { mutableStateOf(CreativeImageSize.SIZE_1K) }
    var selectedAspectRatio by remember { mutableStateOf(CreativeAspectRatio.RATIO_4_3) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
        // Explicit Separation Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(LumoraSecondarySurface, RoundedCornerShape(12.dp))
                .border(1.dp, LumoraGoldenWarning.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Text(
                text = "CREATIVE AI LAB (GENERATIVE SANDBOX) • Completely separated from the non-generative Natural Pro camera pipeline. Generated concepts never overwrite your original photographs.",
                style = MaterialTheme.typography.labelSmall,
                color = LumoraGoldenWarning
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Prompt Input + Image-to-Image Reference Toggle
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Creative Prompt (Create or Edit Image)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LumoraPrimaryAccent,
                        unfocusedBorderColor = LumoraElevatedBorder,
                        focusedTextColor = LumoraPrimaryText,
                        unfocusedTextColor = LumoraPrimaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creative_lab_prompt_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Use Active Photo as Reference (Image-to-Image Edit)",
                            style = MaterialTheme.typography.labelLarge,
                            color = LumoraPrimaryText
                        )
                        Text(
                            text = if (useCurrentPhotoAsReference) {
                                "Editing active studio photo with prompt"
                            } else {
                                "Synthesizing new image from text prompt"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LumoraSecondaryText
                        )
                    }
                    Switch(
                        checked = useCurrentPhotoAsReference,
                        onCheckedChange = { useCurrentPhotoAsReference = it },
                        modifier = Modifier.testTag("creative_lab_use_reference_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Model Selector: Nano Banana 2.1 vs Gemini 3 Pro Image
                Text(
                    text = "GENERATIVE MODEL",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraSecondaryAccent
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    CreativeImageModel.entries.forEach { model ->
                        FilterChip(
                            selected = selectedModel == model,
                            onClick = { selectedModel = model },
                            label = { Text(model.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LumoraPrimaryAccent,
                                selectedLabelColor = LumoraBackground
                            ),
                            modifier = Modifier.testTag("creative_model_${model.name}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Image Resolution Selector (1K, 2K, 4K)
                Text(
                    text = "OUTPUT RESOLUTION SIZE (1K / 2K / 4K)",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraSecondaryAccent
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    CreativeImageSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = selectedSize == sizeOption,
                            onClick = { selectedSize = sizeOption },
                            label = { Text(sizeOption.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LumoraSecondaryAccent,
                                selectedLabelColor = LumoraBackground
                            ),
                            modifier = Modifier.testTag("creative_size_${sizeOption.name}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Aspect Ratio Selector (1:1, 2:3, 3:2, 3:4, 4:3, 9:16, 16:9, 21:9)
                Text(
                    text = "ASPECT RATIO (1:1, 2:3, 3:2, 3:4, 4:3, 9:16, 16:9, 21:9)",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraSecondaryAccent
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp)
                ) {
                    CreativeAspectRatio.entries.forEach { ratioOption ->
                        FilterChip(
                            selected = selectedAspectRatio == ratioOption,
                            onClick = { selectedAspectRatio = ratioOption },
                            label = { Text(ratioOption.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LumoraPrimaryAccent,
                                selectedLabelColor = LumoraBackground
                            ),
                            modifier = Modifier.testTag("creative_ratio_${ratioOption.label}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        onGenerateCreativeImage(
                            promptText,
                            useCurrentPhotoAsReference,
                            selectedModel,
                            selectedSize,
                            selectedAspectRatio
                        )
                    },
                    enabled = creativeLabState !is CreativeLabUiState.Generating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumoraPrimaryAccent,
                        contentColor = LumoraBackground
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("creative_lab_generate_button")
                ) {
                    Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (useCurrentPhotoAsReference) "Remix Photo with Gemini" else "Synthesize Image",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Output Viewport
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                when (creativeLabState) {
                    is CreativeLabUiState.Idle -> {
                        Text(
                            text = "Select model, resolution (1K/2K/4K), and aspect ratio above, then tap Synthesize.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraSecondaryText
                        )
                    }
                    is CreativeLabUiState.Generating -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = LumoraPrimaryAccent)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Synthesizing high-resolution image (typically takes 30–60s)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumoraPrimaryText
                            )
                        }
                    }
                    is CreativeLabUiState.Error -> {
                        Text(
                            text = "Generation Error: ${creativeLabState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraError
                        )
                    }
                    is CreativeLabUiState.Success -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Image(
                                bitmap = remember(creativeLabState.bitmap) {
                                    creativeLabState.bitmap.asImageBitmap()
                                },
                                contentDescription = "Generated Creative AI Image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onSaveCreativeResultToGallery,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LumoraSuccess,
                                    contentColor = LumoraBackground
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Gallery & MediaStore", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioParamBadge(name: String, value: Float) {
    val pct = (value * 100f).roundToInt()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(LumoraSecondarySurface, RoundedCornerShape(8.dp))
            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text = name, style = MaterialTheme.typography.labelSmall, color = LumoraSecondaryText)
        Text(
            text = String.format(Locale.US, "%+d%%", pct),
            style = MaterialTheme.typography.labelMedium,
            color = LumoraPrimaryAccent,
            fontWeight = FontWeight.Bold
        )
    }
}
