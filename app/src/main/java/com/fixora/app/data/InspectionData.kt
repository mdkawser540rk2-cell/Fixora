package com.fixora.app.data

import androidx.room.*
import com.fixora.app.BuildConfig
import com.fixora.app.core.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

val inspectionIds = listOf("display","touch","front_camera","back_camera","flashlight","microphone","speaker","vibration","accelerometer","gyroscope","light_sensor","proximity","magnetometer","charging","wifi_presence","bluetooth_presence","nfc_presence","biometric","screen_lock_check","account_lock_check","water_damage","ownership","imei_check","gps_presence")
val inspectionStatuses = setOf("NORMAL","ISSUE","REVIEW","UNAVAILABLE","DENIED","SKIPPED","ERROR")

@Entity(tableName="inspections", indices=[Index("state"),Index("scanId")],
    foreignKeys=[ForeignKey(entity=ScanEntity::class,parentColumns=["id"],childColumns=["scanId"],onDelete=ForeignKey.SET_NULL)])
data class InspectionEntity(@PrimaryKey val id:String,val scanId:String?,val alias:String?,val createdAt:Long,val state:String,val updatedAt:Long)
@Entity(tableName="inspection_steps",primaryKeys=["inspectionId","stepId"],
    foreignKeys=[ForeignKey(entity=InspectionEntity::class,parentColumns=["id"],childColumns=["inspectionId"],onDelete=ForeignKey.CASCADE)])
data class InspectionStepEntity(val inspectionId:String,val stepId:String,val status:String,val method:String,val timestamp:Long,val note:String?)

@Dao
interface InspectionDao {
    @Query("SELECT * FROM inspections WHERE state = 'DRAFT' ORDER BY updatedAt DESC LIMIT 1")
    fun observeDraft():Flow<InspectionEntity?>
    @Query("SELECT * FROM inspections WHERE state = 'DRAFT' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun draft():InspectionEntity?
    @Query("SELECT * FROM inspection_steps WHERE inspectionId = :id ORDER BY stepId")
    fun observeSteps(id:String):Flow<List<InspectionStepEntity>>
    @Query("SELECT * FROM inspection_steps WHERE inspectionId = :id ORDER BY stepId")
    suspend fun steps(id:String):List<InspectionStepEntity>
    @Query("SELECT * FROM inspections WHERE id = :id") suspend fun get(id:String):InspectionEntity?
    @Insert suspend fun insertDraft(row:InspectionEntity)
    @Upsert suspend fun putStep(row:InspectionStepEntity)
    @Update suspend fun updateDraft(row:InspectionEntity)
    @Insert suspend fun insertReport(row:ScanEntity)
    @Insert suspend fun insertFacts(rows:List<DiagnosticEntity>)
    @Transaction suspend fun start(alias:String?):InspectionEntity {
        draft()?.let{return it}
        val now=System.currentTimeMillis()
        return InspectionEntity(UUID.randomUUID().toString(),null,alias?.trim()?.take(60)?.ifBlank{null},now,"DRAFT",now).also{insertDraft(it)}
    }
    @Transaction suspend fun record(id:String, step:String,status:String,note:String?) {
        require(step in inspectionIds && status in inspectionStatuses)
        val row=checkNotNull(get(id)); check(row.state=="DRAFT")
        val now=System.currentTimeMillis()
        putStep(InspectionStepEntity(id,step,status,Method.MANUAL.name,now,note?.trim()?.take(300)?.ifBlank{null}))
        updateDraft(row.copy(updatedAt=now))
    }
    @Transaction suspend fun finish(id:String):String {
        val row=checkNotNull(get(id))
        row.scanId?.let{return it}
        check(row.state=="DRAFT")
        val now=maxOf(row.createdAt,System.currentTimeMillis())
        val saved=steps(id).associateBy{it.stepId}
        val reportId=UUID.randomUUID().toString()
        val all=inspectionIds.map{step ->
            val item=saved[step]
            val status=item?.status ?: ResultStatus.SKIPPED.name
            DiagnosticEntity(UUID.randomUUID().toString(),reportId,"inspection_"+step,status,Method.MANUAL.name,
                item?.timestamp ?: now,null,null,"User-confirmed inspection",
                if(status in setOf("UNAVAILABLE","DENIED","SKIPPED","ERROR")) "inspection_"+status.lowercase() else null,
                "[]",1,item?.note)
        }
        insertReport(ScanEntity(reportId,"inspection",row.createdAt,now,
            if(all.any{it.status=="SKIPPED"}) "PARTIAL" else "COMPLETE",BuildConfig.VERSION_NAME,row.alias,all.size))
        insertFacts(all)
        updateDraft(row.copy(scanId=reportId,state="COMPLETE",updatedAt=now))
        return reportId
    }
}
val MIGRATION_2_3=object: androidx.room.migration.Migration(2,3){
    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){
        db.execSQL("CREATE TABLE IF NOT EXISTS inspections (id TEXT NOT NULL PRIMARY KEY, scanId TEXT, alias TEXT, createdAt INTEGER NOT NULL, state TEXT NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(scanId) REFERENCES scans(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_inspections_state ON inspections(state)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_inspections_scanId ON inspections(scanId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS inspection_steps (inspectionId TEXT NOT NULL, stepId TEXT NOT NULL, status TEXT NOT NULL, method TEXT NOT NULL, timestamp INTEGER NOT NULL, note TEXT, PRIMARY KEY(inspectionId,stepId), FOREIGN KEY(inspectionId) REFERENCES inspections(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
    }
}
