package com.hydropal.app.domain

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitsAndMoodTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val schedule = DaySchedule(LocalTime.of(7, 0), LocalTime.of(23, 0))

    private fun mood(time: String, countedMl: Int) =
        droplet(LocalDateTime.parse("2026-12-23T$time").atZone(zone).toInstant(), zone, schedule, countedMl, 2000)

    @Test
    fun `amounts are shown in the chosen unit`() {
        assertEquals("1,250 ml", VolumeUnit.ML.format(1250))
        assertEquals("42 fl oz", VolumeUnit.FL_OZ.format(1250))
    }

    @Test
    fun `fluid ounce cup sizes show as whole numbers`() {
        assertEquals(listOf(5, 8, 12, 16), VolumeUnit.FL_OZ.cupSizesMl.map(VolumeUnit.FL_OZ::fromMl))
    }

    @Test
    fun `weights convert both ways`() {
        assertEquals(54, WeightUnit.KG.fromKg(54.0))
        assertEquals(119, WeightUnit.LB.fromKg(54.0))
        assertEquals(119, WeightUnit.LB.fromKg(WeightUnit.LB.toKg(119)))
    }

    @Test
    fun `mood compares progress with the time of day`() {
        // By 14:30 half of the 15 reminder hours are gone, so about 1000 ml is expected.
        assertEquals(DropletMood.HAPPY, mood("14:30", 1000))
        assertEquals(DropletMood.OKAY, mood("14:30", 700))
        assertEquals(DropletMood.THIRSTY, mood("14:30", 300))
    }

    @Test
    fun `morning with no drinks is not a failure`() {
        assertEquals(DropletMood.HAPPY, mood("07:10", 0))
    }

    @Test
    fun `sleeps at night and celebrates a reached goal`() {
        assertEquals(DropletMood.SLEEPING, mood("23:30", 500))
        assertEquals(DropletMood.SLEEPING, mood("05:00", 0))
        assertEquals(DropletMood.CELEBRATING, mood("14:30", 2000))
    }
}
