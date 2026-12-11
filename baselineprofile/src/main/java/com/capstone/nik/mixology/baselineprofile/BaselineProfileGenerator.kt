package com.capstone.nik.mixology.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the classes and methods used to start the app and draw its first screen, for
 * app/src/release/generated/baselineProfiles. Run on a device or emulator (API 28+) with
 * `./gradlew :app:generateReleaseBaselineProfile`; it is not part of the unit tests.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
    }

    private companion object {
        const val PACKAGE = "com.capstone.nik.mixology"
    }
}
