package com.hydropal.app.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Everything is stored in ml and kg. These only convert for display and input. */
enum class VolumeUnit(val label: String, private val mlPerUnit: Double, private val cupSizes: List<Int>) {
    ML("ml", 1.0, listOf(150, 250, 350, 500)),
    FL_OZ("fl oz", 29.5735, listOf(5, 8, 12, 16));

    val cupSizesMl: List<Int> get() = cupSizes.map(::toMl)

    fun fromMl(ml: Int): Int = (ml / mlPerUnit).roundToInt()

    fun toMl(value: Int): Int = (value * mlPerUnit).roundToInt()

    fun number(ml: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(fromMl(ml))

    fun format(ml: Int): String = "${number(ml)} $label"
}

enum class WeightUnit(val label: String, private val kgPerUnit: Double) {
    KG("kg", 1.0),
    LB("lb", 0.45359237);

    fun fromKg(kg: Double): Int = (kg / kgPerUnit).roundToInt()

    fun toKg(value: Int): Double = value * kgPerUnit
}
