package com.example.data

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
import com.example.model.ChatMessageItem
import com.example.model.DeepResearchResult
import com.example.model.FilterConfig
import com.example.model.FilterPreset
import com.example.model.ResearchCitation
import com.example.model.VideoAnalysisResult
import com.example.model.VideoMoment
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "saved_creations")
data class SavedCreationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val prompt: String,
    val modelName: String,
    val filterName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_filters")
data class CustomFilterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val hueShift: Float,
    val fade: Float,
    val vignette: Float,
    val sepia: Float,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toPreset(): FilterPreset = FilterPreset(
        id = "custom_$id",
        name = name,
        isBuiltIn = false,
        config = FilterConfig(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            warmth = warmth,
            hueShift = hueShift,
            fade = fade,
            vignette = vignette,
            sepia = sepia
        )
    )
}

@Entity(tableName = "video_insights")
data class VideoInsightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoName: String,
    val durationMs: Long,
    val modeLabel: String,
    val title: String,
    val summary: String,
    val momentsJson: String,
    val topicsJson: String,
    val visualDetails: String,
    val actionsJson: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toResult(): VideoAnalysisResult {
        val moments = runCatching {
            val arr = JSONArray(momentsJson)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                VideoMoment(
                    timestamp = obj.optString("timestamp", "00:00"),
                    description = obj.optString("description", "")
                )
            }
        }.getOrDefault(emptyList())

        val topics = runCatching {
            val arr = JSONArray(topicsJson)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        val actions = runCatching {
            val arr = JSONArray(actionsJson)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        return VideoAnalysisResult(
            title = title,
            summary = summary,
            keyMoments = moments,
            keyTopics = topics,
            visualDetails = visualDetails,
            actionItems = actions
        )
    }

    companion object {
        fun fromResult(
            videoName: String,
            durationMs: Long,
            modeLabel: String,
            result: VideoAnalysisResult
        ): VideoInsightEntity {
            val momentsArr = JSONArray().apply {
                result.keyMoments.forEach { m ->
                    put(JSONObject().put("timestamp", m.timestamp).put("description", m.description))
                }
            }
            val topicsArr = JSONArray().apply { result.keyTopics.forEach { put(it) } }
            val actionsArr = JSONArray().apply { result.actionItems.forEach { put(it) } }
            return VideoInsightEntity(
                videoName = videoName,
                durationMs = durationMs,
                modeLabel = modeLabel,
                title = result.title,
                summary = result.summary,
                momentsJson = momentsArr.toString(),
                topicsJson = topicsArr.toString(),
                visualDetails = result.visualDetails,
                actionsJson = actionsArr.toString()
            )
        }
    }
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val text: String,
    val modelId: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toItem(): ChatMessageItem = ChatMessageItem(
        id = id,
        role = role,
        text = text,
        modelId = modelId,
        timestamp = timestamp
    )
}

@Entity(tableName = "generated_videos")
data class GeneratedVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val prompt: String,
    val aspectRatio: String,
    val isAnimatedFromPhoto: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "deep_research_reports")
data class DeepResearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val report: String,
    val citationsJson: String,
    val interactionId: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toResult(): DeepResearchResult {
        val citations = runCatching {
            val arr = JSONArray(citationsJson)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ResearchCitation(
                    title = obj.optString("title", ""),
                    url = obj.optString("url", "")
                )
            }
        }.getOrDefault(emptyList())
        return DeepResearchResult(
            query = query,
            report = report,
            citations = citations,
            interactionId = interactionId
        )
    }

    companion object {
        fun fromResult(result: DeepResearchResult): DeepResearchEntity {
            val arr = JSONArray().apply {
                result.citations.forEach { c ->
                    put(JSONObject().put("title", c.title).put("url", c.url))
                }
            }
            return DeepResearchEntity(
                query = result.query,
                report = result.report,
                citationsJson = arr.toString(),
                interactionId = result.interactionId
            )
        }
    }
}

@Dao
interface StudioDao {
    @Query("SELECT * FROM saved_creations ORDER BY createdAt DESC")
    fun observeCreations(): Flow<List<SavedCreationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreation(item: SavedCreationEntity): Long

    @Query("DELETE FROM saved_creations WHERE id = :id")
    suspend fun deleteCreation(id: Long)

    @Query("SELECT * FROM custom_filters ORDER BY createdAt DESC")
    fun observeCustomFilters(): Flow<List<CustomFilterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomFilter(filter: CustomFilterEntity): Long

    @Query("DELETE FROM custom_filters WHERE id = :id")
    suspend fun deleteCustomFilter(id: Long)

    @Query("SELECT * FROM video_insights ORDER BY createdAt DESC")
    fun observeVideoInsights(): Flow<List<VideoInsightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideoInsight(insight: VideoInsightEntity): Long

    @Query("DELETE FROM video_insights WHERE id = :id")
    suspend fun deleteVideoInsight(id: Long)

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(msg: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatHistory()

    @Query("SELECT * FROM generated_videos ORDER BY createdAt DESC")
    fun observeGeneratedVideos(): Flow<List<GeneratedVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGeneratedVideo(video: GeneratedVideoEntity): Long

    @Query("DELETE FROM generated_videos WHERE id = :id")
    suspend fun deleteGeneratedVideo(id: Long)

    @Query("SELECT * FROM deep_research_reports ORDER BY createdAt DESC")
    fun observeResearchReports(): Flow<List<DeepResearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResearchReport(report: DeepResearchEntity): Long

    @Query("DELETE FROM deep_research_reports WHERE id = :id")
    suspend fun deleteResearchReport(id: Long)
}

@Database(
    entities = [
        SavedCreationEntity::class,
        CustomFilterEntity::class,
        VideoInsightEntity::class,
        ChatMessageEntity::class,
        GeneratedVideoEntity::class,
        DeepResearchEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun studioDao(): StudioDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "lumen_studio_db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
