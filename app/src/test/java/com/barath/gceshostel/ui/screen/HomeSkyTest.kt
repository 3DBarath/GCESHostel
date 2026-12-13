package com.barath.gceshostel.ui.screen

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
        assertTrue(skyTime(360).warmth > skyTime(420).warmth)
        assertEquals(0f, skyTime(480).warmth, 0f)
        assertEquals(0f, skyTime(960).warmth, 0f)
        assertTrue(skyTime(1080).warmth > skyTime(1020).warmth)
        assertEquals(0f, skyTime(1200).warmth, 0f)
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
}
