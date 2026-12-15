package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.filter.ImageFilterEngine
import com.example.model.FilterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Lumen Studio", appName)
    }

    @Test
    fun `filter engine renders desaturated and tinted bitmap`() {
        val source = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(220, 80, 40))
        }
        val noir = ImageFilterEngine.applyFilterToBitmap(
            source,
            FilterConfig(saturation = 0f, contrast = 1.2f)
        )
        val pixel = noir.getPixel(8, 8)
        assertEquals(Color.red(pixel), Color.green(pixel))
        assertEquals(Color.green(pixel), Color.blue(pixel))
        assertNotEquals(Color.rgb(220, 80, 40), pixel)
    }
}
