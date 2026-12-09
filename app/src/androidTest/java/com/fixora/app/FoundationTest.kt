package com.fixora.app
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.res.Configuration
import android.graphics.Bitmap
import java.io.File
import java.util.Locale
import androidx.room.Room
import com.fixora.app.data.*
import com.fixora.app.core.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class FoundationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun settingsAndNavigationPersist() {
        val app=compose.activity.application as FixoraApplication
        runBlocking { app.preferences.setLanguage(Language.EN); app.preferences.setTheme(ThemeMode.LIGHT); app.preferences.finishOnboarding() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("tab_settings").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tab_settings").performClick()
        compose.onNodeWithTag("theme_dark").performScrollTo().performClick()
        compose.waitUntil(15000) { runBlocking { app.preferences.preferences.first().theme == ThemeMode.DARK } }
        compose.waitUntil(15000) { compose.onAllNodes(hasTestTag("theme_dark") and isSelected()).fetchSemanticsNodes().isNotEmpty() && compose.onAllNodes(hasTestTag("lang_bn") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("lang_bn").performScrollTo().performClick()
        compose.waitUntil(15000) { runBlocking { app.preferences.preferences.first().language == Language.BN } }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("tab_settings").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tab_settings").performClick()
        compose.onNodeWithTag("lang_bn").assertIsSelected()
        compose.onNodeWithTag("theme_dark").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("theme_system").performScrollTo().performClick()
        compose.waitUntil(15000) { runBlocking { app.preferences.preferences.first().theme == ThemeMode.SYSTEM } }
        compose.waitUntil(15000) { compose.onAllNodes(hasTestTag("theme_system") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        listOf("home","tests","fix","reports").forEach { compose.onNodeWithTag("tab_$it").performClick(); compose.onNodeWithTag("tab_$it").assertIsSelected() }
    }
    @Test fun localizedHomeScreenshots() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = compose.activity.application as FixoraApplication
        val directory = File(app.filesDir, "ui-evidence").apply { mkdirs() }
        runBlocking { app.preferences.finishOnboarding() }
        for (language in Language.entries) {
            for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
                runBlocking { app.preferences.setLanguage(language); app.preferences.setTheme(theme) }
                compose.activityRule.scenario.recreate()
                compose.waitUntil(15000) { compose.onAllNodesWithTag("tab_home").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("tab_home").performClick()
                val localized = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) })
                val title = localized.getString(R.string.home_title)
                val empty = localized.getString(R.string.no_check)
                compose.waitUntil(15000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithText(empty).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(title).assertIsDisplayed()
                compose.waitForIdle()
                val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                File(directory, "home-${language.tag}-${theme.name.lowercase()}.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                bitmap.recycle()
            }
        }
    }
    @Test fun roomSnapshotIsAtomic() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val db=Room.inMemoryDatabaseBuilder(context,FixoraDb::class.java).build()
        try {
            val dao=db.scanDao(); assertTrue(dao.observeReports().first().isEmpty())
            val scan=ScanEntity("scan","manual",1,2,"COMPLETE","0.1.0",null,1)
            val result=DiagnosticEntity("result","scan","battery","UNAVAILABLE","AUTOMATIC",2,null,null,"test","unsupported","[]",1)
            dao.insertSnapshot(scan,listOf(result)); assertEquals(listOf(scan),dao.observeReports().first()); assertEquals(listOf(result),dao.results("scan"))
            val bad=scan.copy(id="bad",coverage=2)
            try { dao.insertSnapshot(bad,listOf(result.copy(id="bad1",scanId="bad"),result.copy(id="bad2",scanId="bad"))); fail("Duplicate must fail") } catch (_: android.database.sqlite.SQLiteConstraintException) { }
            assertEquals(listOf(scan),dao.observeReports().first())
        } finally { db.close() }
    }
}
