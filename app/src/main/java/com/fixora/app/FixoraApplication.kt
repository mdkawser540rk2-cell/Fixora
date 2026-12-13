package com.fixora.app
import android.app.Application
import androidx.room.Room
import com.fixora.app.data.*
class FixoraApplication : Application() {
    val preferences by lazy { PreferencesRepository(this) }
    private val database by lazy { Room.databaseBuilder(this, FixoraDb::class.java, "fixora.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build() }
    val inspections by lazy { database.inspectionDao() }
    val reports: ReportRepository by lazy { RoomReportRepository(database.scanDao()) }
}
