package com.example.feature.editor

import android.graphics.Bitmap
import com.example.core.processing.PipelineProgress
import com.example.core.processing.classNormalizedFaceRegion
import com.example.data.local.EditHistoryEntity
import com.example.data.local.PhotoEntity
import com.example.domain.entity.EnhancementParameters

data class EditorSnapshot(
    val profileName: String,
    val parameters: EnhancementParameters,
    val intensity: Int
)

/**
 * Reusable non-destructive editing state model for the Lumora Photo Editor.
 * Ensures the original bitmap and originalUri are never overwritten.
 */
data class PhotoEditorUiState(
    val photoEntity: PhotoEntity? = null,
    val originalBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val activeProfileName: String = "Natural Pro",
    val activeParameters: EnhancementParameters = EnhancementParameters.naturalProDefault(),
    val intensity: Int = 80,
    val splitSliderFraction: Float = 0.50f,
    val showOriginalHold: Boolean = false,
    val detectedFaces: List<classNormalizedFaceRegion> = emptyList(),
    val detectedSkinPercent: Int = 0,
    val processingTimeMs: Long = 0L,
    val undoStack: List<EditorSnapshot> = emptyList(),
    val redoStack: List<EditorSnapshot> = emptyList(),
    val persistedHistory: List<EditHistoryEntity> = emptyList(),
    val isProcessing: Boolean = false,
    val pipelineProgress: PipelineProgress? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}
