package com.hydropal.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.hydropal.app.domain.DropletMood

private const val VIEW_WIDTH = 228f
private const val VIEW_HEIGHT = 260f
private const val VIEW_LEFT = 4f
private const val WATER_BOTTOM = 248f
private const val WATER_TRAVEL = 246f

internal val Water = Color(0xFF54C5D2)
private val BackWave = Color(0xFF8EDFE3)
private val Face = Color(0xFF12454F)
private val Cheek = Color(0xFFFFAB7E)
private val Tongue = Color(0xFFFF8F6B)
private val Spark = Color(0xFFF2C230)
private val DeepTeal = Color(0xFF1F93A6)

internal const val DROP_PATH = "M112 14C124 52 204 104 204 166c0 52-42 82-94 82s-94-30-94-82C16 104 100 56 112 14Z"

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

internal val DropletBody = path(DROP_PATH)
private val WaveBack = path("M-60 10q35-18 70 0t70 0 70 0 70 0 70 0V300H-60Z")
private val WaveFront = path("M-90 20q35-16 70 0t70 0 70 0 70 0 70 0V300H-90Z")
private val SadBrows = path("M62 146l20-7M158 146l-20-7")
private val JoyEyes = path("M63 164q13-18 26 0M131 164q13-18 26 0")
private val ShutEyes = path("M63 160q13 12 26 0M131 160q13 12 26 0")
private val Frown = path("M98 194q12-11 24 0")
private val Smile = path("M97 181q13 12 26 0")
private val OpenMouth = path("M95 177q15 20 30 0Z")
private val BigMouth = path("M88 174h44c0 34-44 34-44 0Z")
private val TongueShape = path("M99 192q11-8 22 0-11 9-22 0Z")
private val Snores = path("M172 62h18l-18 20h18M198 26h13l-13 15h13")
private val SparksWarm = path("M34 50l-12-14M186 48l12-14")
private val SparksGold = path("M14 92-2 88M206 90l16-4")
private val SparksCool = path("M62 26 58 8M160 24l5-17")

/** The mascot. [fill] is real progress from 0 to 1. With animations off in Android, changes are instant. */
@Composable
fun Droplet(mood: DropletMood, fill: Float, modifier: Modifier = Modifier, description: String? = mood.description) {
    val level by animateFloatAsState(
        targetValue = fill.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
        label = "water level",
    )
    val semantics = if (description == null) {
        Modifier
    } else {
        Modifier.semantics {
            contentDescription = description
            role = Role.Image
        }
    }
    Canvas(modifier.aspectRatio(VIEW_WIDTH / VIEW_HEIGHT).then(semantics)) { drawDroplet(mood, level) }
}

/** Also used by the widget, which draws onto a bitmap. */
fun DrawScope.drawDroplet(mood: DropletMood, level: Float) {
    val scale = size.width / VIEW_WIDTH
    withTransform({
        scale(scale, scale, Offset.Zero)
        translate(VIEW_LEFT, 0f)
    }) {
        drawPath(DropletBody, Color.White)
        drawPath(DropletBody, Color.White, style = Stroke(width = 16f, join = StrokeJoin.Round))
        clipPath(DropletBody) {
            translate(top = WATER_BOTTOM - level * WATER_TRAVEL) {
                drawPath(WaveBack, BackWave)
                drawPath(WaveFront, Water)
            }
        }
        drawFace(mood)
        drawOval(Cheek, Offset(41f, 176f), Size(26f, 16f))
        drawOval(Cheek, Offset(153f, 176f), Size(26f, 16f))
        if (mood == DropletMood.CELEBRATING) {
            line(SparksWarm, Tongue, 8f)
            line(SparksGold, Spark, 8f)
            line(SparksCool, DeepTeal, 8f)
        }
        if (mood == DropletMood.SLEEPING) line(Snores, DeepTeal, 6f)
    }
}

private fun DrawScope.drawFace(mood: DropletMood) = when (mood) {
    DropletMood.THIRSTY -> {
        eye(76f, 164f, 9f, 11f)
        eye(144f, 164f, 9f, 11f)
        line(SadBrows)
        line(Frown)
    }
    DropletMood.OKAY -> {
        brightEyes()
        line(Smile)
    }
    DropletMood.HAPPY -> {
        brightEyes()
        mouth(OpenMouth)
    }
    DropletMood.CELEBRATING -> {
        line(JoyEyes)
        mouth(BigMouth)
        drawPath(TongueShape, Tongue)
    }
    DropletMood.SLEEPING -> {
        line(ShutEyes)
        eye(110f, 184f, 6f, 5f)
    }
}

private fun DrawScope.brightEyes() {
    eye(76f, 160f, 10f, 13f)
    eye(144f, 160f, 10f, 13f)
    drawCircle(Color.White, 4f, Offset(79f, 155f))
    drawCircle(Color.White, 4f, Offset(147f, 155f))
}

private fun DrawScope.eye(x: Float, y: Float, radiusX: Float, radiusY: Float) =
    drawOval(Face, Offset(x - radiusX, y - radiusY), Size(radiusX * 2, radiusY * 2))

private fun DrawScope.mouth(shape: Path) {
    drawPath(shape, Face)
    drawPath(shape, Face, style = Stroke(width = 5f, join = StrokeJoin.Round))
}

private fun DrawScope.line(shape: Path, color: Color = Face, width: Float = 7f) =
    drawPath(shape, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))

val DropletMood.description: String
    get() = when (this) {
        DropletMood.THIRSTY -> "Your droplet looks thirsty"
        DropletMood.OKAY -> "Your droplet is okay"
        DropletMood.HAPPY -> "Your droplet is happy"
        DropletMood.CELEBRATING -> "Your droplet is celebrating"
        DropletMood.SLEEPING -> "Your droplet is sleeping"
    }
