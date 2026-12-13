package com.fixora.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fixora.app.core.*
import com.fixora.app.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "scans", indices = [Index(value = ["startedAt"])])
data class ScanEntity(@PrimaryKey val id: String, val kind: String, val startedAt: Long, val endedAt: Long?, val state: String, val appVersion: String, val deviceSummary: String?, val coverage: Int)
@Entity(tableName = "diagnostic_results", foreignKeys = [ForeignKey(entity = ScanEntity::class, parentColumns = ["id"], childColumns = ["scanId"], onDelete = ForeignKey.CASCADE)], indices = [Index(value = ["scanId", "testId"], unique = true)])
data class DiagnosticEntity(@PrimaryKey val id: String, val scanId: String, val testId: String, val status: String, val method: String, val observedAt: Long, val rawValue: Long?, val unit: String?, val source: String, val reasonCode: String?, val guideIds: String, val detailsVersion: Int, val textValue: String? = null)
@Dao
interface ScanDao {
    @Query("SELECT * FROM scans WHERE state != 'RUNNING' ORDER BY startedAt DESC, id DESC") fun observeReports(): Flow<List<ScanEntity>>
    @Query("SELECT * FROM diagnostic_results WHERE scanId = :scanId ORDER BY testId") suspend fun results(scanId: String): List<DiagnosticEntity>
    @Insert suspend fun insertScan(scan: ScanEntity)
    @Insert suspend fun insertResults(results: List<DiagnosticEntity>)
    @Transaction suspend fun insertSnapshot(scan: ScanEntity, results: List<DiagnosticEntity>) {
        require(scan.state == ScanState.COMPLETE.name || scan.state == ScanState.PARTIAL.name)
        require(scan.endedAt != null && scan.endedAt >= scan.startedAt)
        require(results.all { it.scanId == scan.id } && results.size == scan.coverage)
        insertScan(scan); insertResults(results)
    }
}
@Database(entities = [ScanEntity::class, DiagnosticEntity::class, InspectionEntity::class, InspectionStepEntity::class], version = 3, exportSchema = true)
abstract class FixoraDb : RoomDatabase() { abstract fun scanDao(): ScanDao; abstract fun inspectionDao(): InspectionDao }
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE diagnostic_results ADD COLUMN textValue TEXT")
    }
}
interface ReportRepository {
    fun observeReports(): Flow<List<ScanEntity>>
    suspend fun results(scanId: String): List<DiagnosticEntity>
    suspend fun saveSnapshot(scan: ScanEntity, results: List<DiagnosticEntity>)
}
class RoomReportRepository(private val dao: ScanDao) : ReportRepository {
    override fun observeReports() = dao.observeReports()
    override suspend fun results(scanId: String) = dao.results(scanId)
    override suspend fun saveSnapshot(scan: ScanEntity, results: List<DiagnosticEntity>) = dao.insertSnapshot(scan, results)
}
private val Context.preferencesStore by preferencesDataStore(name = "fixora_preferences")
class PreferencesRepository(context: Context) {
    private val store = context.applicationContext.preferencesStore
    private val language = stringPreferencesKey("language")
    private val theme = stringPreferencesKey("theme")
    private val onboarded = booleanPreferencesKey("onboarded")
    val preferences: Flow<Preferences> = store.data.map { Preferences(Language.from(it[language]), ThemeMode.from(it[theme]), it[onboarded] ?: false) }
    suspend fun setLanguage(value: Language) { store.edit { it[language] = value.tag } }
    suspend fun setTheme(value: ThemeMode) { store.edit { it[theme] = value.name } }
    suspend fun finishOnboarding() { store.edit { it[onboarded] = true } }
}
