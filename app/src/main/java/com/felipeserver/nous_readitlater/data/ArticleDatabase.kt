package com.felipeserver.nous_readitlater.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey val id: String,
    val url: String?,
    val title: String,
    val author: String?,
    val excerpt: String?,
    val sourceKind: String,
    val snapshotFile: String?,
    val primaryMarkdown: String,
    val primaryProcessor: String?,
    val createdAt: Long,
    val error: String? = null,
)

@Entity(
    tableName = "processing_results",
    primaryKeys = ["articleId", "processorId"],
    foreignKeys = [
        ForeignKey(
            entity = ArticleEntity::class,
            parentColumns = ["id"],
            childColumns = ["articleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("articleId")],
)
data class ProcessingResultEntity(
    val articleId: String,
    val processorId: String,
    val processorVersion: String,
    val markdown: String?,
    val title: String?,
    val author: String?,
    val excerpt: String?,
    val warnings: String,
    val lastError: String?,
    val updatedAt: Long,
)

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY createdAt DESC")
    fun observeArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :articleId LIMIT 1")
    fun observeArticle(articleId: String): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE id = :articleId LIMIT 1")
    suspend fun getArticle(articleId: String): ArticleEntity?

    @Query("SELECT * FROM processing_results WHERE articleId = :articleId ORDER BY processorId")
    fun observeResults(articleId: String): Flow<List<ProcessingResultEntity>>

    @Query("SELECT * FROM processing_results WHERE articleId = :articleId AND processorId = :processorId LIMIT 1")
    suspend fun getResult(articleId: String, processorId: String): ProcessingResultEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArticle(article: ArticleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResult(result: ProcessingResultEntity)

    @Query("UPDATE articles SET primaryMarkdown = :markdown, primaryProcessor = :processorId, error = NULL WHERE id = :articleId")
    suspend fun selectPrimary(articleId: String, processorId: String, markdown: String)

    @Query("UPDATE articles SET title = CASE WHEN :title IS NULL OR :title = '' THEN title ELSE :title END, author = COALESCE(:author, author), excerpt = COALESCE(:excerpt, excerpt), error = :error WHERE id = :articleId")
    suspend fun updateMetadata(articleId: String, title: String?, author: String?, excerpt: String?, error: String?)

    @Query("DELETE FROM articles WHERE id = :articleId")
    suspend fun deleteArticle(articleId: String)
}

@Database(entities = [ArticleEntity::class, ProcessingResultEntity::class], version = 1, exportSchema = false)
abstract class ArticleDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao

    companion object {
        @Volatile private var instance: ArticleDatabase? = null

        fun get(context: Context): ArticleDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ArticleDatabase::class.java,
                "nous-articles.db",
            ).build().also { instance = it }
        }
    }
}
