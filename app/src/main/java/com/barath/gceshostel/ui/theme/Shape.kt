package com.barath.gceshostel.ui.theme

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

val ShapeExtraSmall = RoundedCornerShape(6.dp)
val ShapeSmall = RoundedCornerShape(10.dp)
val ShapeMedium = RoundedCornerShape(14.dp)
val ShapeLarge = RoundedCornerShape(20.dp)
val ShapeExtraLarge = RoundedCornerShape(28.dp)

@Deprecated("Use ShapeExtraLarge", ReplaceWith("ShapeExtraLarge"))
val ShapeGigantic = ShapeExtraLarge

// Standardized Hostel UI surface shapes (6 / 10 / 14 / 20 / 28 dp + Pill)
val ShapeHeroCard = ShapeExtraLarge
val ShapeBentoTile = ShapeLarge
val ShapeInnerSlot = ShapeMedium
val ShapePill = RoundedCornerShape(100.dp)

val AppShapes = Shapes(
    extraSmall = ShapeExtraSmall,
    small = ShapeSmall,
    medium = ShapeMedium,
    large = ShapeLarge,
    extraLarge = ShapeExtraLarge
)

/**
 * Consolidated polygon definitions & cached [Path]s so layout/draw passes never re-allocate
 * [RoundedPolygon.toPath] on every frame.
 */
object HostelPolygons {
    val HeroStar: RoundedPolygon by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 12,
            innerRadius = 0.7f,
            rounding = CornerRounding(radius = 0.4f)
        )
    }

    val BurstStar: RoundedPolygon by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 8,
            innerRadius = 0.5f,
            rounding = CornerRounding(radius = 0.2f)
        )
    }

    val OrganicStar: RoundedPolygon by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 5,
            innerRadius = 0.75f,
            rounding = CornerRounding(radius = 1f)
        )
    }

    val SoftStar: RoundedPolygon by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 5,
            innerRadius = 0.4f,
            rounding = CornerRounding(radius = 0.3f)
        )
    }

    val ScallopedPath: Path by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 12,
            innerRadius = 0.74f,
            rounding = CornerRounding(radius = 0.42f)
        ).toPath().asComposePath()
    }

    val LoaderStarPath: Path by lazy(LazyThreadSafetyMode.NONE) {
        RoundedPolygon.star(
            numVerticesPerRadius = 12,
            innerRadius = 0.6f,
            rounding = CornerRounding(radius = 0.5f)
        ).toPath().asComposePath()
    }
}

class PolygonShape(private val polygon: RoundedPolygon) : Shape {
    private val basePath: AndroidPath by lazy(LazyThreadSafetyMode.NONE) { polygon.toPath() }
    private val bounds: FloatArray by lazy(LazyThreadSafetyMode.NONE) { polygon.calculateBounds() }
    private val reusableMatrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val width = bounds[2] - bounds[0]
        val height = bounds[3] - bounds[1]

        val scaleX = if (width > 0f) size.width / width else 1f
        val scaleY = if (height > 0f) size.height / height else 1f

        reusableMatrix.reset()
        reusableMatrix.postScale(scaleX, scaleY)
        reusableMatrix.postTranslate(size.width / 2f, size.height / 2f)

        val transformed = AndroidPath(basePath)
        transformed.transform(reusableMatrix)

        return Outline.Generic(transformed.asComposePath())
    }
}
