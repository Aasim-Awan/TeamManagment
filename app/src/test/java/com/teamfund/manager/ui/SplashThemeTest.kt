package com.teamfund.manager.ui

import android.content.Context
import android.graphics.drawable.AnimatedVectorDrawable
import androidx.test.core.app.ApplicationProvider
import com.teamfund.manager.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The night theme must not hide the Android 12+ splash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SplashThemeTest {
    @Test fun light() = check()

    @Test @Config(qualifiers = "night") fun dark() = check()

    private fun check() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val theme = context.resources.newTheme().apply { applyStyle(R.style.Theme_MyApplication, true) }
        val style = theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowSplashScreenAnimatedIcon))
        assertEquals(R.drawable.splash_tally, style.getResourceId(0, 0))
        style.recycle()
        assertTrue(context.getDrawable(R.drawable.splash_tally) is AnimatedVectorDrawable)
    }
}
