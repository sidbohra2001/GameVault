package com.gamevault.core.database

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
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "games_cache")
data class GameCacheEntity(
    @PrimaryKey val gameId: Long,
    val title: String,
    val coverUrl: String,
    val rating: Double?,
    val aggregatedRating: Double?,
    val releaseDate: String,
    val releaseYear: Int?,
    val genresJson: String,
    val platformsJson: String,
    val summary: String,
    val cachedAt: Long
)

@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = GameCacheEntity::class,
            parentColumns = ["gameId"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavoriteEntity(
    @PrimaryKey val gameId: Long,
    val addedAt: Long
)

@Entity(tableName = "user_categories")
data class UserCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Int,
    val createdAt: Long
)

@Entity(
    tableName = "game_category_cross_ref",
    primaryKeys = ["gameId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = GameCacheEntity::class,
            parentColumns = ["gameId"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId")]
)
data class GameCategoryCrossRef(
    val gameId: Long,
    val categoryId: Long,
    val addedAt: Long
)

@Entity(tableName = "discover_cache")
data class DiscoverCacheEntity(
    @PrimaryKey val id: Int = 1,
    val payloadJson: String,
    val cachedAt: Long
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long
)

@Entity(
    tableName = "price_history",
    indices = [Index("gameId")]
)
data class PriceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameId: Long,
    val priceUsd: Double,
    val recordedAtMs: Long,
    val source: String
)

data class CategoryWithCount(
    val id: Long,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Int,
    val gameCount: Int
)

@Dao
interface LibraryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: GameCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGames(games: List<GameCacheEntity>)

    @Query("SELECT * FROM games_cache WHERE gameId = :gameId")
    suspend fun getGame(gameId: Long): GameCacheEntity?

    @Query("SELECT * FROM games_cache")
    fun observeAllCachedGames(): Flow<List<GameCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(fav: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE gameId = :gameId")
    suspend fun deleteFavorite(gameId: Long)

    @Query("SELECT gameId FROM favorites")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query("SELECT * FROM favorites")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query(
        """
        SELECT c.id, c.name, c.colorHex, c.iconKey, c.sortOrder,
               COUNT(r.gameId) AS gameCount
        FROM user_categories c
        LEFT JOIN game_category_cross_ref r ON c.id = r.categoryId
        GROUP BY c.id
        ORDER BY c.sortOrder ASC, c.createdAt ASC
        """
    )
    fun observeCategoriesWithCount(): Flow<List<CategoryWithCount>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: UserCategoryEntity): Long

    @Update
    suspend fun updateCategory(category: UserCategoryEntity)

    @Query("SELECT * FROM user_categories WHERE id = :id")
    suspend fun getCategory(id: Long): UserCategoryEntity?

    @Query("DELETE FROM user_categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addGameToCategory(ref: GameCategoryCrossRef)

    @Query("DELETE FROM game_category_cross_ref WHERE gameId = :gameId AND categoryId = :categoryId")
    suspend fun removeGameFromCategory(gameId: Long, categoryId: Long)

    @Query("SELECT * FROM game_category_cross_ref")
    fun observeAllCrossRefs(): Flow<List<GameCategoryCrossRef>>

    @Query("SELECT categoryId FROM game_category_cross_ref WHERE gameId = :gameId")
    fun observeCategoryIdsForGame(gameId: Long): Flow<List<Long>>
}

@Dao
interface CacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDiscoverCache(entity: DiscoverCacheEntity)

    @Query("SELECT * FROM discover_cache WHERE id = 1")
    suspend fun getDiscoverCache(): DiscoverCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentSearch(entity: RecentSearchEntity)

    @Query("SELECT query FROM recent_searches ORDER BY searchedAt DESC LIMIT 10")
    fun observeRecentSearches(): Flow<List<String>>

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteRecentSearch(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()
}

@Dao
interface PriceHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PriceHistoryEntity)

    @Update
    suspend fun update(entry: PriceHistoryEntity)

    @Query("DELETE FROM price_history WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM price_history WHERE gameId = :gameId ORDER BY recordedAtMs ASC")
    suspend fun getForGame(gameId: Long): List<PriceHistoryEntity>

    @Query("SELECT * FROM price_history WHERE gameId = :gameId ORDER BY recordedAtMs DESC LIMIT 1")
    suspend fun getLatestForGame(gameId: Long): PriceHistoryEntity?
}

@Database(
    entities = [
        GameCacheEntity::class,
        FavoriteEntity::class,
        UserCategoryEntity::class,
        GameCategoryCrossRef::class,
        DiscoverCacheEntity::class,
        RecentSearchEntity::class,
        PriceHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GameVaultDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun cacheDao(): CacheDao
    abstract fun priceHistoryDao(): PriceHistoryDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `gameId` INTEGER NOT NULL,
                        `priceUsd` REAL NOT NULL,
                        `recordedAtMs` INTEGER NOT NULL,
                        `source` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_history_gameId` ON `price_history` (`gameId`)")
            }
        }

        fun build(context: Context): GameVaultDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GameVaultDatabase::class.java,
                "gamevault.db"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(SeedStarterCategoriesCallback())
                .fallbackToDestructiveMigration(true)
                .build()
    }

    private class SeedStarterCategoriesCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val now = System.currentTimeMillis()
            val starters = listOf(
                Triple("Playing", "#4F46E5", "controller"),
                Triple("Backlog", "#0891B2", "bookmark"),
                Triple("Completed", "#16A34A", "trophy"),
                Triple("Wishlist", "#DB2777", "star")
            )
            starters.forEachIndexed { idx, (name, color, icon) ->
                db.execSQL(
                    "INSERT INTO user_categories (name, colorHex, iconKey, sortOrder, createdAt) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(name, color, icon, idx, now + idx)
                )
            }
        }
    }
}
