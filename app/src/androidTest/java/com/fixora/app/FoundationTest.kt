package com.fixora.app
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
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
@org.junit.FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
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
    @OptIn(ExperimentalTestApi::class)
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
                val heading = compose.onNodeWithText(title).assertIsDisplayed()
                compose.waitForIdle()
                val titleBitmap = heading.captureToImage().asAndroidBitmap()
                val pixels = IntArray(titleBitmap.width * titleBitmap.height)
                titleBitmap.getPixels(pixels, 0, titleBitmap.width, 0, 0, titleBitmap.width, titleBitmap.height)
                val ink = if (theme == ThemeMode.DARK) 0xFFEAF2EE.toInt() else 0xFF172C27.toInt()
                fun closeToInk(pixel: Int): Boolean =
                    (pixel ushr 24) >= 250 && listOf(0, 8, 16).all { shift ->
                        kotlin.math.abs(((pixel ushr shift) and 255) - ((ink ushr shift) and 255)) <= 16
                    }
                assertTrue("Heading must use readable brand ink in ${language.tag}/${theme.name}", pixels.count(::closeToInk) >= 5)
                val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                File(directory, "home-${language.tag}-${theme.name.lowercase()}.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                bitmap.recycle()
            }
        }
    }
    @Test fun zzCoreScanHistory() {
        val app=compose.activity.application as FixoraApplication
        runBlocking { app.preferences.setLanguage(Language.EN); app.preferences.setTheme(ThemeMode.LIGHT); app.preferences.finishOnboarding() }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("tab_home").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tab_home").performClick()
        val before=runBlocking { app.reports.observeReports().first().size }
        compose.onNodeWithTag("scan_start").performScrollTo().performClick()
        compose.waitUntil(30000) { runBlocking { app.reports.observeReports().first().size == before+1 } }
        val latest=runBlocking { app.reports.observeReports().first().first() }
        assertEquals("COMPLETE",latest.state)
        val facts=runBlocking{app.reports.results(latest.id)}
        assertTrue(facts.size>=30)
        assertEquals(facts.size,latest.coverage)
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val directory=File(app.filesDir,"ui-evidence").apply{mkdirs()}
        compose.waitForIdle()
        checkNotNull(instrumentation.uiAutomation.takeScreenshot()).let { bitmap ->
            File(directory,"core-home.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
        }
        compose.onNodeWithTag("tab_reports").performClick()
        compose.onAllNodesWithTag("report_details").onFirst().performScrollTo().performClick()
        compose.waitUntil(15000){compose.onAllNodesWithText("Charge level").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Charge level").performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
        checkNotNull(instrumentation.uiAutomation.takeScreenshot()).let { bitmap ->
            File(directory,"core-results.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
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
