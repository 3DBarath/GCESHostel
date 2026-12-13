package com.barath.gceshostel.ui.screen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSkyTest {
    @Test fun sunriseAndSunsetUseCampusTime() {
        assertFalse(skyTime(299).daylight)
        assertTrue(skyTime(300).daylight)
        assertTrue(skyTime(1139).daylight)
        assertFalse(skyTime(1140).daylight)
    }

    @Test fun moonContinuesAcrossCampusMidnight() {
        assertEquals(1439, campusMinute(1109 * 60000L))
        assertEquals(0, campusMinute(1110 * 60000L))
        assertEquals(skyTime(1439).progress, skyTime(0).progress, .002f)
    }

    @Test fun warmHorizonFadesByMorningAndReturnsBeforeSunset() {
        assertTrue(skyPalette(360).warmth > skyPalette(420).warmth)
        assertEquals(0f, skyPalette(480).warmth, 0f)
        assertEquals(0f, skyPalette(960).warmth, 0f)
        assertTrue(skyPalette(1080).warmth > skyPalette(1020).warmth)
        assertEquals(0f, skyPalette(1260).warmth, 0f)
    }

    @Test fun skyAndMealSchedulesAreIndependent() {
        assertEquals(0, defaultMealIndex(569))
        assertEquals(1, defaultMealIndex(570))
        assertEquals(1, defaultMealIndex(869))
        assertEquals(2, defaultMealIndex(870))
        assertTrue(skyTime(870).daylight)
        assertEquals(2, defaultMealIndex(1150))
        assertFalse(skyTime(1150).daylight)
    }

    @Test fun keyframesHitDistinctTimeOnlyPalettes() {
        assertEquals(Color(0xFF08162E), skyPalette(0).top)
        assertEquals(Color(0xFF243A5E), skyPalette(0).horizon)
        assertEquals(1f, skyPalette(0).night, 0f)
        assertEquals(skyPalette(0), skyPalette(1260))

        val sunrise = skyPalette(390)
        assertEquals(Color(0xFF6D5BD0), sunrise.top)
        assertEquals(Color(0xFFFF8FAB), sunrise.mid)
        assertEquals(Color(0xFFFFC98A), sunrise.horizon)
        assertEquals(1f, sunrise.warmth, 0f)
        assertTrue(sunrise.tintB < sunrise.tintG && sunrise.tintG < sunrise.tintR)

        val noon = skyPalette(720)
        assertEquals(Color(0xFF2485E8), noon.top)
        assertEquals(0f, noon.night, 0f)
        assertEquals(1f, noon.tintR, 0f)
        assertEquals(1f, noon.tintG, 0f)
        assertEquals(1f, noon.tintB, 0f)
        assertTrue(noon.top.blue > noon.top.red)

        val sunset = skyPalette(1125)
        assertEquals(Color(0xFFFF6B4A), sunset.mid)
        assertEquals(Color(0xFFFFBE6B), sunset.horizon)
        assertEquals(1f, sunset.warmth, 0f)
        assertTrue(sunset.tintB < sunset.tintG && sunset.tintG < sunset.tintR)
        assertTrue(sunset.hill != noon.hill && sunset.hill != skyPalette(0).hill)
    }

    @Test fun paletteInterpolatesBetweenKeyframesAndAcrossMidnight() {
        val dawn = skyPalette(300)
        val sunrise = skyPalette(390)
        val midway = skyPalette(345)
        assertEquals(lerp(dawn.top, sunrise.top, .5f), midway.top)
        assertEquals((dawn.night + sunrise.night) / 2f, midway.night, .002f)
        assertEquals((dawn.tintB + sunrise.tintB) / 2f, midway.tintB, .002f)

        assertEquals(skyPalette(0), skyPalette(1440))
        assertEquals(skyPalette(1439), skyPalette(0))
        assertEquals(skyPalette(1439), skyPalette(-1))
        assertEquals(skyPalette(720), skyPalette(720 + 1440))
    }

    @Test fun paletteIsContinuousAtBoundariesAndNightFadesIn() {
        assertTrue(Math.abs(skyPalette(299).top.red - skyPalette(300).top.red) < .01f)
        assertTrue(Math.abs(skyPalette(1139).mid.red - skyPalette(1140).mid.red) < .02f)
        assertTrue(skyPalette(360).night < skyPalette(300).night)
        assertTrue(skyPalette(390).night < skyPalette(360).night)
        assertTrue(skyPalette(1140).night < skyPalette(1200).night)
        assertTrue(skyPalette(1200).night < skyPalette(1260).night)
        assertTrue(skyPalette(1200).warmth < skyPalette(1125).warmth)
    }
}
