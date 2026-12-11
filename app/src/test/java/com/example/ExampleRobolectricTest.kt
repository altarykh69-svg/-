package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesManager
import com.example.data.local.ThemePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches AI Language Learning`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AI Language Learning", appName)
    }

    @Test
    fun `firestore database id resource is configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.isNotBlank())
    }

    @Test
    fun `preferences manager persists theme and rtl settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
        prefs.setThemePreference(ThemePreference.DARK)
        prefs.setUiRtlArabic(false)
        prefs.setOfflineModeOnly(true)

        val current = prefs.preferencesFlow.first()
        assertEquals(ThemePreference.DARK, current.themePreference)
        assertEquals(false, current.uiRtlArabic)
        assertEquals(true, current.offlineModeOnly)
    }
}
