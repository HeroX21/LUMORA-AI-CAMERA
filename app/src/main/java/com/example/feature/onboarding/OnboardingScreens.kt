package com.example.feature.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSecondarySurface
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSuccess
import com.example.ui.theme.LumoraSurface

@Composable
fun LumoraSplashScreen() {
    val transition = rememberInfiniteTransition(label = "splash_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aperture_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        LumoraSecondarySurface,
                        LumoraBackground
                    )
                )
            )
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .scale(pulseScale)
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(LumoraPrimaryAccent, LumoraSecondaryAccent)
                        )
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(LumoraBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Camera,
                    contentDescription = "Lumora AI Camera Aperture Emblem",
                    tint = LumoraPrimaryAccent,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "LUMORA AI CAMERA",
                style = MaterialTheme.typography.headlineLarge,
                color = LumoraPrimaryText,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Capture Reality. Enhance Naturally.",
                style = MaterialTheme.typography.bodyLarge,
                color = LumoraSecondaryAccent
            )

            Spacer(modifier = Modifier.height(32.dp))

            CircularProgressIndicator(
                color = LumoraPrimaryAccent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun LumoraOnboardingScreen(
    isCameraPermissionGranted: Boolean,
    onRequestCameraPermission: () -> Unit,
    onFinishOnboarding: (Boolean) -> Unit
) {
    var cloudConsentChecked by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .testTag("onboarding_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .background(LumoraSecondarySurface, RoundedCornerShape(50))
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Camera,
                contentDescription = null,
                tint = LumoraSecondaryAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "COMPUTATIONAL PHOTOGRAPHY ENGINE",
                style = MaterialTheme.typography.labelMedium,
                color = LumoraSecondaryAccent
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "LUMORA AI CAMERA",
            style = MaterialTheme.typography.displayLarge,
            color = LumoraPrimaryText,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Capture Reality. Enhance Naturally.",
            style = MaterialTheme.typography.titleMedium,
            color = LumoraPrimaryAccent,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        OnboardingFeatureCard(
            icon = Icons.Default.AutoAwesome,
            title = "1. Natural Pro Non-Generative Engine",
            description = "17-stage deterministic pipeline calibrated for rich emerald greens, warm golden-hour highlights, realistic blue skies, and natural skin protection—with zero hallucinated objects or plastic skin."
        )

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingFeatureCard(
            icon = Icons.Default.Shield,
            title = "2. 100% Non-Destructive Original Protection",
            description = "Every capture saves the untouched original photograph and the Natural Pro enhanced version separately. Enhancement is 100% reversible from 0 to 100 intensity."
        )

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingFeatureCard(
            icon = Icons.Default.Memory,
            title = "3. Offline-First Local Intelligence",
            description = "On-device face skin-masking, histogram dynamic range analysis, and tiled high-resolution processing run locally without requiring an internet connection."
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Cloud consent card
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSurface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = LumoraPrimaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "4. Optional Cloud Gemini Analysis",
                            style = MaterialTheme.typography.titleMedium,
                            color = LumoraPrimaryText
                        )
                    }
                    Switch(
                        checked = cloudConsentChecked,
                        onCheckedChange = { cloudConsentChecked = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = LumoraBackground,
                            checkedTrackColor = LumoraPrimaryAccent
                        ),
                        modifier = Modifier.testTag("onboarding_cloud_consent_switch")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "When enabled, you can manually request Gemini Scene Intelligence, Deep Photographic Critique, or Creative AI Lab synthesis in AI Studio (protected by Firebase App Check). No photo is ever uploaded silently.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraSecondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Camera Permission card
        Card(
            colors = CardDefaults.cardColors(containerColor = LumoraSecondarySurface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Camera Optical Access",
                        style = MaterialTheme.typography.titleMedium,
                        color = LumoraPrimaryText
                    )
                    Text(
                        text = if (isCameraPermissionGranted) {
                            "Camera permission granted & ready."
                        } else {
                            "Required for live CameraX viewfinder & capture."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isCameraPermissionGranted) LumoraSuccess else LumoraSecondaryText
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                if (isCameraPermissionGranted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Camera Permission Granted",
                        tint = LumoraSuccess,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Button(
                        onClick = onRequestCameraPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LumoraPrimaryAccent,
                            contentColor = LumoraBackground
                        ),
                        modifier = Modifier.testTag("request_camera_permission_button")
                    ) {
                        Text("Grant Camera", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onFinishOnboarding(cloudConsentChecked) },
            colors = ButtonDefaults.buttonColors(
                containerColor = LumoraPrimaryAccent,
                contentColor = LumoraBackground
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_continue_button")
        ) {
            Text(
                text = "Launch Lumora AI Camera",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LumoraSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LumoraSecondarySurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LumoraSecondaryAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumoraPrimaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraSecondaryText
                )
            }
        }
    }
}
