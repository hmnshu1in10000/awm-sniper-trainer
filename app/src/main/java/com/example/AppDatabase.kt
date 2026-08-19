package com.example

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "drill_records")
data class DrillRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val drillType: String,
    val score: Int,
    val totalShots: Int,
    val shotsHit: Int,
    val headshots: Int,
    val accuracy: Float,
    val headshotRate: Float,
    val avgReactionTimeMs: Long
)

@Dao
interface DrillDao {
    @Query("SELECT * FROM drill_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<DrillRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: DrillRecord)
}

@Database(entities = [DrillRecord::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun drillDao(): DrillDao

    companion object {
        @Volatile private var Instance: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(context, AppDatabase::class.java, "drill_database")
                    .fallbackToDestructiveMigration()
                    .build().also { Instance = it }
            }
        }
    }
}
