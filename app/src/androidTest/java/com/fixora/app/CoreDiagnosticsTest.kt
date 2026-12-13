package com.fixora.app

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fixora.app.core.*
import com.fixora.app.core.platform.androidCoreScan
import com.fixora.app.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoreDiagnosticsTest {
    @Test fun realPublicApiSnapshot() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(1, android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, 0))
        val engine=androidCoreScan(context)
        val scan=engine.run()
        assertFalse(scan.partial)
        assertEquals(engine.ids,scan.facts.map{it.testId})
        assertTrue(scan.facts.size>=30)
        val byId=scan.facts.associateBy{it.testId}
        assertEquals(android.os.Build.VERSION.SDK_INT.toLong(),byId.getValue("api_level").rawValue)
        assertEquals(android.os.Build.MODEL,byId.getValue("model").textValue)
        assertTrue((byId.getValue("ram_total").rawValue ?: 0)>0)
        assertTrue((byId.getValue("uptime").rawValue ?: -1)>=0)
        assertEquals(ResultStatus.UNAVAILABLE,byId.getValue("gpu").status)
        assertTrue(byId.getValue("connection").rawValue==null)
        assertTrue((byId.getValue("storage_total").rawValue ?: 0)>0)
        assertTrue((byId.getValue("battery_percent").rawValue ?: -1) in 0..100)
        assertTrue(scan.facts.filter{it.status in setOf(ResultStatus.UNAVAILABLE,ResultStatus.DENIED,ResultStatus.SKIPPED,ResultStatus.ERROR)}.all{it.rawValue==null && it.textValue==null && !it.reasonCode.isNullOrBlank()})
        val db=Room.inMemoryDatabaseBuilder(context,FixoraDb::class.java).build()
        try {
            val facts=scan.facts.map { f -> DiagnosticEntity(f.testId,"real-scan",f.testId,f.status.name,f.method.name,f.observedAt,f.rawValue,f.unit,f.source,f.reasonCode,"[]",f.detailsVersion,f.textValue) }
            val row=ScanEntity("real-scan","core",1,System.currentTimeMillis(),"COMPLETE","0.2.0",byId.getValue("model").textValue,facts.size)
            db.scanDao().insertSnapshot(row,facts)
            assertEquals(row,db.scanDao().observeReports().first().single())
            assertEquals(facts.sortedBy{it.testId},db.scanDao().results(row.id))
        } finally { db.close() }
    }

    @Test fun migrateActualV1SchemaWithoutDataLoss() = runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val name="migration-test.db"
        context.deleteDatabase(name)
        val json=instrumentation.context.assets.open("com.fixora.app.data.FixoraDb/1.json").bufferedReader().use{JSONObject(it.readText())}.getJSONObject("database")
        val dbFile=context.getDatabasePath(name)
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile,null).use { legacy ->
            val entities=json.getJSONArray("entities")
            for(i in 0 until entities.length()) {
                val entity=entities.getJSONObject(i)
                val table=entity.getString("tableName")
                fun sql(value: String)=value.replace("\${TABLE_NAME}",table)
                legacy.execSQL(sql(entity.getString("createSql")))
                val indices=entity.getJSONArray("indices")
                for(j in 0 until indices.length()) legacy.execSQL(sql(indices.getJSONObject(j).getString("createSql")))
            }
            val setup=json.getJSONArray("setupQueries")
            for(i in 0 until setup.length()) legacy.execSQL(setup.getString(i))
            legacy.execSQL("INSERT INTO scans VALUES('old','manual',1,2,'COMPLETE','0.1.0',NULL,1)")
            legacy.execSQL("INSERT INTO diagnostic_results VALUES('old-result','old','battery','NORMAL','AUTOMATIC',2,50,'%', 'legacy',NULL,'[]',1)")
            legacy.version=1
        }
        val db=Room.databaseBuilder(context,FixoraDb::class.java,name).addMigrations(MIGRATION_1_2,MIGRATION_2_3).build()
        try {
            val dao=db.scanDao()
            assertEquals("old",dao.observeReports().first().single().id)
            val old=dao.results("old").single()
            assertEquals(50L,old.rawValue)
            assertNull(old.textValue)
            assertEquals("legacy",old.source)
            val record=DiagnosticEntity("new-result","new","model","NORMAL","AUTOMATIC",3,null,null,"Build",null,"[]",1,"test model")
            dao.insertSnapshot(ScanEntity("new","core",3,4,"COMPLETE","0.2.0","test model",1),listOf(record))
            assertEquals(record,dao.results("new").single())
            assertEquals(2,dao.observeReports().first().size)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
