package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "photos")
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "Lumora Capture",
    val originalUri: String,
    val enhancedUri: String,
    val thumbnailUri: String,
    val createdAt: Long = System.currentTimeMillis(),
    val width: Int,
    val height: Int,
    val fileSize: Long,
    val mimeType: String = "image/jpeg",
    val isFavourite: Boolean = false,
    val sceneType: String = "GENERAL",
    val appliedIntensity: Int = 80,
    val isoInfo: String = "ISO 64",
    val shutterInfo: String = "1/250s",
    val apertureInfo: String = "f/1.78",
    val isSample: Boolean = false
)

@Entity(tableName = "edit_history")
data class EditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val photoId: Long,
    val profileName: String,
    val enhancementParameters: String,
    val intensity: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "camera_settings")
data class CameraSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val resolution: String = "MAX_4032x3024",
    val aspectRatio: String = "4:3",
    val flashMode: String = "AUTO",
    val zoom: Float = 1.0f,
    val gridEnabled: Boolean = true,
    val rawEnabled: Boolean = false,
    val hdrPreference: Boolean = true,
    val timerSeconds: Int = 0,
    val shutterSoundEnabled: Boolean = true,
    val jpegQuality: Int = 96
)

@Entity(tableName = "ai_settings")
data class AISettingsEntity(
    @PrimaryKey val id: Int = 1,
    val localAnalysisEnabled: Boolean = true,
    val cloudAnalysisEnabled: Boolean = false,
    val autoEnhancementEnabled: Boolean = true,
    val enhancementIntensity: Int = 80,
    val onboardingCompleted: Boolean = false
)

@Dao
interface LumoraDao {
    @Query("SELECT * FROM photos ORDER BY createdAt DESC")
    fun observeAllPhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE isFavourite = 1 ORDER BY createdAt DESC")
    fun observeFavouritePhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE id = :photoId LIMIT 1")
    suspend fun getPhotoById(photoId: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE id = :photoId LIMIT 1")
    fun observePhotoById(photoId: Long): Flow<PhotoEntity?>

    @Query("SELECT COUNT(*) FROM photos")
    suspend fun getPhotoCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoEntity): Long

    @Update
    suspend fun updatePhoto(photo: PhotoEntity)

    @Query("UPDATE photos SET isFavourite = :isFav WHERE id = :photoId")
    suspend fun setPhotoFavourite(photoId: Long, isFav: Boolean)

    @Query("DELETE FROM photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)

    @Query("SELECT * FROM edit_history WHERE photoId = :photoId ORDER BY createdAt DESC")
    fun observeEditHistoryForPhoto(photoId: Long): Flow<List<EditHistoryEntity>>

    @Query("SELECT * FROM edit_history WHERE photoId = :photoId ORDER BY createdAt DESC")
    suspend fun getEditHistoryForPhoto(photoId: Long): List<EditHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEditHistory(history: EditHistoryEntity): Long

    @Query("DELETE FROM edit_history WHERE photoId = :photoId")
    suspend fun deleteEditHistoryForPhoto(photoId: Long)

    @Query("SELECT * FROM camera_settings WHERE id = 1 LIMIT 1")
    fun observeCameraSettings(): Flow<CameraSettingsEntity?>

    @Query("SELECT * FROM camera_settings WHERE id = 1 LIMIT 1")
    suspend fun getCameraSettings(): CameraSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCameraSettings(settings: CameraSettingsEntity)

    @Query("SELECT * FROM ai_settings WHERE id = 1 LIMIT 1")
    fun observeAISettings(): Flow<AISettingsEntity?>

    @Query("SELECT * FROM ai_settings WHERE id = 1 LIMIT 1")
    suspend fun getAISettings(): AISettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAISettings(settings: AISettingsEntity)
}

@Database(
    entities = [
        PhotoEntity::class,
        EditHistoryEntity::class,
        CameraSettingsEntity::class,
        AISettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LumoraDatabase : RoomDatabase() {
    abstract fun lumoraDao(): LumoraDao

    companion object {
        @Volatile
        private var INSTANCE: LumoraDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE camera_settings ADD COLUMN jpegQuality INTEGER NOT NULL DEFAULT 96")
            }
        }

        fun getInstance(context: Context): LumoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LumoraDatabase::class.java,
                    "lumora_camera.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
