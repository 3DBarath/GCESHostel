package com.barath.gceshostel.ui.theme

import android.graphics.Matrix
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

val ShapeSmall = RoundedCornerShape(10.dp)
val ShapeMedium = RoundedCornerShape(14.dp)
val ShapeLarge = RoundedCornerShape(20.dp)
val ShapeExtraLarge = RoundedCornerShape(28.dp)
val ShapeGigantic = RoundedCornerShape(32.dp)

// Standardized Hostel UI surface shapes
val ShapeHeroCard = RoundedCornerShape(28.dp)
val ShapeBentoTile = RoundedCornerShape(22.dp)
val ShapeInnerSlot = RoundedCornerShape(14.dp)
val ShapePill = RoundedCornerShape(100.dp)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = ShapeSmall,
    medium = ShapeMedium,
    large = ShapeLarge,
    extraLarge = ShapeExtraLarge
)

class PolygonShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = polygon.toPath()
        val matrix = Matrix()

        val bounds = polygon.calculateBounds()
        val width = bounds[2] - bounds[0]
        val height = bounds[3] - bounds[1]

        val scaleX = if (width > 0) size.width / width else 1f
        val scaleY = if (height > 0) size.height / height else 1f

        matrix.postScale(scaleX, scaleY)
        matrix.postTranslate(size.width / 2f, size.height / 2f)

        path.transform(matrix)

        return Outline.Generic(path.asComposePath())
    }
}