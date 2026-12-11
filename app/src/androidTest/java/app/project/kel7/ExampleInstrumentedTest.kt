package app.project.kel7

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        // applicationId TIDAK ikut di-rename (lihat app/build.gradle.kts) — packageName
        // device tetap "lat.pam.jejakibadah" supaya data & migrasi Room di device tidak hilang.
        assertEquals("lat.pam.jejakibadah", appContext.packageName)
    }
}