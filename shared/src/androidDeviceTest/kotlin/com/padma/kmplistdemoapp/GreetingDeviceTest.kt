package com.padma.kmplistdemoapp

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GreetingDeviceTest {

    @Test
    fun greet_includesAndroidVersion() {
        assertEquals("Hello, Android ${Build.VERSION.SDK_INT}!", Greeting().greet())
    }
}
