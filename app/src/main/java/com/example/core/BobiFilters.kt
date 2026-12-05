package com.example.core

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class BobiFilterPreset(
    val name: String,
    val matrix: FloatArray?,
    val blurRadius: Dp = 0.dp
) {
    fun toColorFilter(): ColorFilter? = matrix?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
}

object BobiFilters {
    val all: List<BobiFilterPreset> = listOf(
        BobiFilterPreset("Original", null),
        BobiFilterPreset(
            "Bright",
            floatArrayOf(
                1.18f, 0f, 0f, 0f, 18f,
                0f, 1.18f, 0f, 0f, 18f,
                0f, 0f, 1.18f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Warm Coffee",
            floatArrayOf(
                1.15f, 0.08f, 0f, 0f, 12f,
                0.05f, 1.02f, 0f, 0f, 6f,
                0f, 0f, 0.85f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Coffee Milk",
            floatArrayOf(
                1.08f, 0.06f, 0.04f, 0f, 16f,
                0.04f, 1.0f, 0.04f, 0f, 12f,
                0.02f, 0.04f, 0.90f, 0f, 4f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Cold",
            floatArrayOf(
                0.92f, 0f, 0f, 0f, -4f,
                0f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 1.18f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Black & White",
            floatArrayOf(
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Vintage",
            floatArrayOf(
                0.95f, 0.12f, 0.05f, 0f, 10f,
                0.05f, 0.90f, 0.05f, 0f, 6f,
                0.02f, 0.08f, 0.72f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Neon",
            floatArrayOf(
                1.35f, 0f, 0f, 0f, -12f,
                0f, 1.30f, 0f, 0f, -10f,
                0f, 0f, 1.40f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset("Blur", null, blurRadius = 8.dp),
        BobiFilterPreset(
            "Sepia",
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Golden Hour",
            floatArrayOf(
                1.22f, 0.1f, 0f, 0f, 14f,
                0.04f, 1.08f, 0f, 0f, 8f,
                0f, 0f, 0.80f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Soft Rose",
            floatArrayOf(
                1.12f, 0.04f, 0.06f, 0f, 16f,
                0.02f, 0.98f, 0.04f, 0f, 8f,
                0.04f, 0.02f, 1.05f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Espresso",
            floatArrayOf(
                1.25f, 0.05f, 0f, 0f, -20f,
                0.05f, 1.10f, 0f, 0f, -20f,
                0f, 0f, 0.90f, 0f, -20f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Latte Cream",
            floatArrayOf(
                1.05f, 0.05f, 0.05f, 0f, 22f,
                0.04f, 1.02f, 0.04f, 0f, 18f,
                0.02f, 0.02f, 0.95f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Crisp",
            floatArrayOf(
                1.28f, -0.05f, -0.05f, 0f, -8f,
                -0.05f, 1.28f, -0.05f, 0f, -8f,
                -0.05f, -0.05f, 1.28f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        BobiFilterPreset(
            "Retro Film",
            floatArrayOf(
                1.04f, 0.06f, 0.02f, 0f, 8f,
                0.02f, 1.05f, 0.04f, 0f, 4f,
                0.06f, 0.04f, 0.92f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )

    fun byName(name: String): BobiFilterPreset = all.firstOrNull { it.name == name } ?: all.first()
}
