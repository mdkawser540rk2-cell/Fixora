package com.fixora.app

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.room.Room
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fixora.app.core.*
import com.fixora.app.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ZInspectionTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun migrateV2AndReopenInspectionDraft()=runBlocking{
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val name="inspection-migration.db"
        context.deleteDatabase(name)
        val json=instrumentation.context.assets.open("com.fixora.app.data.FixoraDb/2.json").bufferedReader().use{JSONObject(it.readText())}.getJSONObject("database")
        val file=context.getDatabasePath(name);file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file,null).use{legacy->
            val entities=json.getJSONArray("entities")
            for(i in 0 until entities.length()){
                val e=entities.getJSONObject(i)
                val table=e.getString("tableName")
                fun sql(s:String)=s.replace("\${TABLE_NAME}",table)
                legacy.execSQL(sql(e.getString("createSql")))
                val indexes=e.getJSONArray("indices")
                for(j in 0 until indexes.length())legacy.execSQL(sql(indexes.getJSONObject(j).getString("createSql")))
            }
            val setup=json.getJSONArray("setupQueries")
            for(i in 0 until setup.length())legacy.execSQL(setup.getString(i))
            legacy.execSQL("INSERT INTO scans VALUES('legacy','core',1,2,'COMPLETE','0.2.0',NULL,1)")
            legacy.execSQL("INSERT INTO diagnostic_results VALUES('old-fact','legacy','model','NORMAL','AUTOMATIC',2,NULL,NULL,'Build',NULL,'[]',1,'old model')")
            legacy.version=2
        }
        fun open()=Room.databaseBuilder(context,FixoraDb::class.java,name).addMigrations(MIGRATION_1_2,MIGRATION_2_3).build()
        var db=open()
        try{
            assertEquals("old model",db.scanDao().results("legacy").single().textValue)
            val draft=db.inspectionDao().start("test alias")
            assertEquals(draft.id,db.inspectionDao().start("second").id)
            db.inspectionDao().record(draft.id,"display","NORMAL","test observation")
            db.inspectionDao().record(draft.id,"touch","SKIPPED",null)
            db.close();db=open()
            assertEquals(draft.id,db.inspectionDao().draft()?.id)
            assertEquals(2,db.inspectionDao().steps(draft.id).size)
            val id=db.inspectionDao().finish(draft.id)
            assertEquals(id,db.inspectionDao().finish(draft.id))
            assertNull(db.inspectionDao().draft())
            val facts=db.scanDao().results(id)
            assertEquals(inspectionIds.size,facts.size)
            assertEquals("NORMAL",facts.first{it.testId=="inspection_display"}.status)
            assertEquals("test observation",facts.first{it.testId=="inspection_display"}.textValue)
            assertEquals("SKIPPED",facts.first{it.testId=="inspection_touch"}.status)
            assertEquals(1,facts.count{it.status=="NORMAL"})
            assertTrue(facts.all{it.method=="MANUAL"})
            assertEquals("old model",db.scanDao().results("legacy").single().textValue)
            assertEquals(2,db.scanDao().observeReports().first().size)
        }finally{db.close();context.deleteDatabase(name)}
    }

    @Test fun inspectionUiManualSkipAndPermissionGate(){
        val app=compose.activity.application as FixoraApplication
        runBlocking{app.preferences.setLanguage(Language.EN);app.preferences.setTheme(ThemeMode.LIGHT);app.preferences.finishOnboarding()}
        compose.activityRule.scenario.recreate()
        compose.waitUntil(15000){compose.onAllNodesWithTag("tab_tests").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("tab_tests").performClick()
        compose.onNodeWithText("Hardware & used phone inspection").performScrollTo().performClick()
        compose.waitUntil(15000){compose.onAllNodesWithText("Start inspection").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Start inspection").performScrollTo().performClick()
        compose.waitUntil(15000){compose.onAllNodesWithTag("inspection_step_display").fetchSemanticsNodes().isNotEmpty()}
        val dir=File(app.filesDir,"ui-evidence").apply{mkdirs()}
        fun screenshot(name:String){
            compose.waitForIdle()
            val bitmap=checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            File(dir,name).outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            bitmap.recycle()
        }
        screenshot("inspection-draft.png")
        compose.onNodeWithTag("inspection_step_display").performScrollTo().performClick()
        compose.onNodeWithTag("inspection_result_SKIPPED").performScrollTo().performClick()
        compose.waitUntil(15000){runBlocking{app.inspections.draft()?.let{app.inspections.steps(it.id).any{s->s.stepId=="display"&&s.status=="SKIPPED"}}==true}}
        compose.onNodeWithTag("inspection_step_microphone").performScrollTo().performClick()
        compose.onNodeWithTag("inspection_result_NORMAL").performScrollTo().assertIsNotEnabled()
        screenshot("inspection-permission.png")
        compose.onNodeWithTag("inspection_result_SKIPPED").performScrollTo().performClick()
        compose.waitUntil(15000){compose.onAllNodesWithTag("inspection_step_display").fetchSemanticsNodes().isNotEmpty()}
        compose.activityRule.scenario.recreate()
        compose.waitUntil(15000){compose.onAllNodesWithTag("tab_tests").fetchSemanticsNodes().isNotEmpty()}
        // Actual Room draft remains after activity recreation. Reopen through navigation if necessary.
        runBlocking{val draft=checkNotNull(app.inspections.draft());assertTrue(app.inspections.steps(draft.id).any{it.stepId=="display"&&it.status=="SKIPPED"})}
    }
}
