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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_matches")
data class CachedMatchEntity(
    @PrimaryKey val id: String,
    val leagueCode: String,
    val leagueName: String,
    val homeTeamId: String,
    val homeTeamName: String,
    val homeTeamShort: String,
    val homeLogo: String?,
    val homeScore: Int?,
    val awayTeamId: String,
    val awayTeamName: String,
    val awayTeamShort: String,
    val awayLogo: String?,
    val awayScore: Int?,
    val statusName: String,
    val displayClock: String,
    val statusDetail: String,
    val startTimeIso: String,
    val startTimeEpochMs: Long,
    val venueName: String?,
    val venueCity: String?,
    val dateKey: String,
    val cachedAtMs: Long
)

@Entity(tableName = "cached_news")
data class CachedNewsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val imageUrl: String?,
    val sourceName: String,
    val sourceUrl: String?,
    val publishedAt: String,
    val category: String,
    val leagueCode: String,
    val breakingNews: Boolean,
    val cachedAtMs: Long
)

@Entity(tableName = "cached_standings")
data class CachedStandingEntity(
    @PrimaryKey val compositeId: String,
    val leagueCode: String,
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogo: String?,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDifference: Int,
    val points: Int,
    val form: String?,
    val qualificationNote: String?,
    val cachedAtMs: Long
)

@Dao
interface MatchCacheDao {
    @Query("SELECT * FROM cached_matches WHERE dateKey = :dateKey ORDER BY startTimeEpochMs ASC")
    fun observeMatchesByDate(dateKey: String): Flow<List<CachedMatchEntity>>

    @Query("SELECT * FROM cached_matches WHERE statusName IN ('LIVE', 'HALFTIME') ORDER BY startTimeEpochMs ASC")
    fun observeLiveMatches(): Flow<List<CachedMatchEntity>>

    @Query("SELECT * FROM cached_matches WHERE dateKey = :dateKey ORDER BY startTimeEpochMs ASC")
    suspend fun getMatchesByDateOnce(dateKey: String): List<CachedMatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(matches: List<CachedMatchEntity>)

    @Query("DELETE FROM cached_matches WHERE dateKey = :dateKey")
    suspend fun clearDate(dateKey: String)
}

@Dao
interface NewsCacheDao {
    @Query("SELECT * FROM cached_news ORDER BY cachedAtMs DESC")
    fun observeAllNews(): Flow<List<CachedNewsEntity>>

    @Query("SELECT * FROM cached_news ORDER BY cachedAtMs DESC")
    suspend fun getAllNewsOnce(): List<CachedNewsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedNewsEntity>)
}

@Dao
interface StandingCacheDao {
    @Query("SELECT * FROM cached_standings WHERE leagueCode = :leagueCode ORDER BY rank ASC")
    suspend fun getStandingsForLeague(leagueCode: String): List<CachedStandingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedStandingEntity>)

    @Query("DELETE FROM cached_standings WHERE leagueCode = :leagueCode")
    suspend fun clearLeague(leagueCode: String)
}

@Database(
    entities = [CachedMatchEntity::class, CachedNewsEntity::class, CachedStandingEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GoalZoneDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchCacheDao
    abstract fun newsDao(): NewsCacheDao
    abstract fun standingDao(): StandingCacheDao

    companion object {
        @Volatile
        private var INSTANCE: GoalZoneDatabase? = null

        fun getInstance(context: Context): GoalZoneDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GoalZoneDatabase::class.java,
                    "goalzone_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
