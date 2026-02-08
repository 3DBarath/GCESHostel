package com.barath.gceshostel.ui.theme

// 1. CLEAN IMPORTS: Remove "android.graphics.Canvas/Paint/Shape"
// We only want androidx.compose.ui.graphics.*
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

// --- Shape Tokens ---
val ShapeSmall = RoundedCornerShape(8.dp)
val ShapeMedium = RoundedCornerShape(12.dp)
val ShapeLarge = RoundedCornerShape(16.dp)
val ShapeExtraLarge = RoundedCornerShape(28.dp)
val ShapeGigantic = RoundedCornerShape(32.dp)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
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
        val path = polygon.toPath() // This returns an Android Path
        val matrix = Matrix()       // Use standard Android Matrix

        // Calculate how much to scale the shape to fit the container
        val bounds = polygon.calculateBounds()
        val width = bounds[2] - bounds[0]
        val height = bounds[3] - bounds[1]

        // Fit to the box size
        val scaleX = if (width > 0) size.width / width else 1f
        val scaleY = if (height > 0) size.height / height else 1f

        // Center the shape (library shapes are often centered at 0,0)
        matrix.postScale(scaleX, scaleY)
        matrix.postTranslate(size.width / 2f, size.height / 2f)

        path.transform(matrix)

        return Outline.Generic(path.asComposePath())
    }
}