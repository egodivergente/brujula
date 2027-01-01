package es.brujula.jitai.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        EmaCheckInEntity::class,
        PersonalZoneEntity::class,
        DayPlanItemEntity::class,
        CopingSessionLogEntity::class,
        MilestoneReflectionEntity::class,
        JitaiDecisionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class BrujulaDatabase : RoomDatabase() {

    abstract fun brujulaDao(): BrujulaDao

    companion object {
        /** 1.6.0: qué le pareció el aviso a la persona. Lo ya guardado queda sin valorar. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jitai_decisions ADD COLUMN noticeRating TEXT")
            }
        }

        @Volatile
        private var INSTANCE: BrujulaDatabase? = null

        fun getInstance(
            context: Context,
            scope: CoroutineScope,
            onDemoDataSeeded: suspend () -> Unit = {}
        ): BrujulaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BrujulaDatabase::class.java,
                    "brujula_local_v2.db"
                )
                    .addCallback(SeedCallback(scope, onDemoDataSeeded))
                    // Solo la versión 1 (anterior a publicarse) puede descartarse. Cualquier
                    // cambio de esquema a partir de la 2 exige una migración explícita: los
                    // registros de una persona no se borran por una actualización.
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigrationFrom(1)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedCallback(
        private val scope: CoroutineScope,
        private val onDemoDataSeeded: suspend () -> Unit
    ) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            scope.launch(Dispatchers.IO) {
                INSTANCE?.brujulaDao()?.let { dao ->
                    if (seedInitialDataIfEmpty(dao)) onDemoDataSeeded()
                }
            }
        }
    }
}

/**
 * Una instalación nueva no arranca vacía: trae tres semanas de datos inventados para que se
 * vea cómo trabaja la app (ver [DemoSeedBuilder]). Devuelve `true` si los ha puesto.
 */
suspend fun seedInitialDataIfEmpty(dao: BrujulaDao): Boolean {
    if (dao.countCheckIns() > 0) return false
    val seed = DemoSeedBuilder.build(System.currentTimeMillis())
    seed.zones.forEach { dao.upsertZone(it) }
    seed.plan.forEach { dao.upsertDayPlanItem(it) }
    seed.milestones.forEach { dao.upsertMilestoneReflection(it) }
    seed.copingSessions.forEach { dao.insertCopingSession(it) }
    seed.checkIns.forEach { dao.insertCheckIn(it) }
    seed.decisions.forEach { dao.insertJitaiDecision(it) }
    return true
}
