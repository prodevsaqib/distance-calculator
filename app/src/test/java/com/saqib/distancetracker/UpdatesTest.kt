package com.saqib.distancetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdatesTest {
    private fun json(code: Int, url: String) =
        """{"versionCode":$code,"versionName":"9.9","url":"$url","notes":"New"}"""

    private val good = "https://github.com/prodevsaqib/distance-calculator/raw/main/apk/DistanceTracker-9.9.apk"

    @Test fun newerVersionIsOffered() {
        assertEquals("9.9", Updates.parse(json(20, good), 18)?.name)
    }

    @Test fun sameOrOlderVersionIsIgnored() {
        assertNull(Updates.parse(json(18, good), 18))
    }

    @Test fun downloadOutsideTheRepositoryIsRefused() {
        assertNull(Updates.parse(json(20, "https://example.com/app.apk"), 18))
    }
}