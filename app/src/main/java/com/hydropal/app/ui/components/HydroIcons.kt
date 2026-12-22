package com.hydropal.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.hydropal.app.domain.DrinkType

/** One drawn set: 24 dp, one stroke width, round ends. */
object HydroIcons {
    val Home = icon("Home", "M12 3c1 3 6 7 6 11.5a6 6 0 0 1-12 0C6 10 11 6 12 3Z")
    val History = icon("History", "M5 20v-7M12 20V5M19 20v-10")
    val Badges = icon("Badges", "M12 3.5a5.5 5.500 0 1 0 0 11a5.500 5.500 0 1 0 0-11ZM8.500 14l-1.500 7 5-3 5 3-1.500-7")
    val Settings = icon(
        "Settings",
        "M4 7h9M19 7h1M4 17h1M11 17h9M16 4.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5ZM8 14.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5Z",
    )
    val Back = icon("Back", "M14 6l-6 6 6 6")
    val Forward = icon("Forward", "M10 6l6 6-6 6")
    val Check = icon("Check", "M5 13l4 4L19 7")
    val Plus = icon("Plus", "M12 5v14M5 12h14")
    val Minus = icon("Minus", "M5 12h14")
    val Cup = icon("Cup", "M5 3h14l-2 18H7Z")
    private val Glass = icon("Glass", "M6 4h12l-1.500 16h-9ZM7 11h10")
    private val Fizz = icon("Fizz", "M6 4h12l-1.500 16h-9ZM10 10v.01M14 9v.01M12 14v.01M10 17v.01")
    private val Bottle = icon("Bottle", "M10 3h4v4l2 3v10H8V10l2-3ZM8 14h8")
    private val Mug = icon("Mug", "M5 8h11v8a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4ZM16 10h2a2.500 2.500 0 0 1 0 5h-2M9 3v2M12 3v2")
    private val Can = icon("Can", "M7 5h10v14H7ZM7 8h10M9 3h6")

    fun of(type: DrinkType): ImageVector = when (type) {
        DrinkType.WATER, DrinkType.MILK, DrinkType.JUICE -> Glass
        DrinkType.SPARKLING_WATER -> Fizz
        DrinkType.SPORTS_DRINK -> Bottle
        DrinkType.TEA, DrinkType.COFFEE -> Mug
        DrinkType.SOFT_DRINK -> Can
    }

    private fun icon(name: String, data: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(data),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}

val DrinkType.label: String
    get() = when (this) {
        DrinkType.WATER -> "Water"
        DrinkType.SPARKLING_WATER -> "Sparkling"
        DrinkType.SPORTS_DRINK -> "Sports drink"
        DrinkType.TEA -> "Tea"
        DrinkType.COFFEE -> "Coffee"
        DrinkType.MILK -> "Milk"
        DrinkType.JUICE -> "Juice"
        DrinkType.SOFT_DRINK -> "Soft drink"
    }
