package com.example.data.repository

import android.content.Context
import com.example.data.local.CachedMatchEntity
import com.example.data.local.CachedNewsEntity
import com.example.data.local.CachedStandingEntity
import com.example.data.local.GoalZoneDatabase
import com.example.data.remote.EspnFootballClient
import com.example.data.remote.FootballCatalog
import com.example.model.ClubDetailData
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.FootballVideo
import com.example.model.MatchDetailData
import com.example.model.MatchStatus
import com.example.model.PlayerLeader
import com.example.model.PlayerProfileData
import com.example.model.SearchResultsBundle
import com.example.model.StandingRow
import com.example.model.TeamSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FeedFetchResult<T>(
    val data: T,
    val fromCacheOffline: Boolean,
    val lastUpdatedEpochMs: Long
)

class FootballRepository(
    context: Context,
    private val api: EspnFootballClient = EspnFootballClient(),
    private val db: GoalZoneDatabase = GoalZoneDatabase.getInstance(context)
) {
    private val matchDao = db.matchDao()
    private val newsDao = db.newsDao()
    private val standingDao = db.standingDao()

    fun todayDateKey(): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        return sdf.format(Date())
    }

    suspend fun getMatchesForDate(
        leagueCodes: List<String> = FootballCatalog.homeFeaturedLeagueCodes,
        dateKey: String = todayDateKey()
    ): FeedFetchResult<List<FootballMatch>> {
        val remote = api.fetchMultiLeagueScoreboard(leagueCodes, dateKey)
        val now = System.currentTimeMillis()
        if (remote.isNotEmpty()) {
            matchDao.clearDate(dateKey)
            matchDao.upsertAll(remote.map { it.toEntity(dateKey, now) })
            return FeedFetchResult(remote, fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
        val cached = matchDao.getMatchesByDateOnce(dateKey)
        return if (cached.isNotEmpty()) {
            val latestTs = cached.maxOf { it.cachedAtMs }
            FeedFetchResult(cached.map { it.toDomain() }, fromCacheOffline = true, lastUpdatedEpochMs = latestTs)
        } else {
            FeedFetchResult(emptyList(), fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
    }

    suspend fun getMatchDetail(leagueCode: String, matchId: String): MatchDetailData? =
        api.fetchMatchDetail(leagueCode, matchId)

    suspend fun getStandings(leagueCode: String, seasonYear: Int? = null): FeedFetchResult<List<StandingRow>> {
        val remote = api.fetchStandings(leagueCode, seasonYear)
        val now = System.currentTimeMillis()
        if (remote.isNotEmpty()) {
            if (seasonYear == null) {
                standingDao.clearLeague(leagueCode)
                standingDao.upsertAll(remote.mapIndexed { index, row -> row.toEntity(leagueCode, index, now) })
            }
            return FeedFetchResult(remote, fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
        val cached = standingDao.getStandingsForLeague(leagueCode)
        return if (cached.isNotEmpty()) {
            FeedFetchResult(cached.map { it.toDomain() }, fromCacheOffline = true, lastUpdatedEpochMs = cached.maxOf { it.cachedAtMs })
        } else {
            FeedFetchResult(emptyList(), fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
    }

    suspend fun getLeagueTeams(leagueCode: String): List<TeamSummary> =
        api.fetchLeagueTeams(leagueCode)

    suspend fun getLeagueTopScorers(leagueCode: String): List<PlayerLeader> =
        api.fetchLeagueTopScorers(leagueCode)

    suspend fun getClubDetail(leagueCode: String, teamId: String): ClubDetailData? =
        api.fetchClubDetail(leagueCode, teamId)

    suspend fun getNews(leagueCode: String = "all"): FeedFetchResult<List<FootballNewsArticle>> {
        val remote = if (leagueCode == "all") {
            coroutineScope {
                val all = async { api.fetchNews("all") }
                val epl = async { api.fetchNews("eng.1") }
                val esp = async { api.fetchNews("esp.1") }
                val egy = async { api.fetchNews("egy.1") }
                (all.await() + epl.await() + esp.await() + egy.await()).distinctBy { it.title }
            }
        } else {
            api.fetchNews(leagueCode)
        }
        val now = System.currentTimeMillis()
        if (remote.isNotEmpty()) {
            newsDao.upsertAll(remote.map { it.toEntity(now) })
            return FeedFetchResult(remote, fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
        val cached = newsDao.getAllNewsOnce()
        return if (cached.isNotEmpty()) {
            FeedFetchResult(cached.map { it.toDomain() }, fromCacheOffline = true, lastUpdatedEpochMs = cached.maxOf { it.cachedAtMs })
        } else {
            FeedFetchResult(emptyList(), fromCacheOffline = false, lastUpdatedEpochMs = now)
        }
    }

    suspend fun getVideos(): List<FootballVideo> = api.fetchVideos()

    suspend fun searchAll(
        query: String,
        cachedMatches: List<FootballMatch>,
        cachedNews: List<FootballNewsArticle>
    ): SearchResultsBundle {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return SearchResultsBundle()

        val matchedLeagues = FootballCatalog.supportedLeagues.filter {
            it.nameEn.contains(trimmed, ignoreCase = true) ||
                it.nameAr.contains(trimmed, ignoreCase = true) ||
                it.countryEn.contains(trimmed, ignoreCase = true) ||
                it.countryAr.contains(trimmed, ignoreCase = true)
        }
        val matchedMatches = cachedMatches.filter {
            it.homeTeam.name.contains(trimmed, ignoreCase = true) ||
                it.awayTeam.name.contains(trimmed, ignoreCase = true) ||
                it.leagueName.contains(trimmed, ignoreCase = true)
        }
        val matchedNews = cachedNews.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.summary.contains(trimmed, ignoreCase = true)
        }
        val (remoteClubs, remotePlayers) = api.searchRemotePlayersAndClubs(
            trimmed,
            FootballCatalog.homeFeaturedLeagueCodes
        )
        return SearchResultsBundle(
            matches = matchedMatches,
            clubs = remoteClubs,
            players = remotePlayers,
            leagues = matchedLeagues,
            news = matchedNews
        )
    }

    private fun FootballMatch.toEntity(dateKey: String, now: Long) = CachedMatchEntity(
        id = id,
        leagueCode = leagueCode,
        leagueName = leagueName,
        homeTeamId = homeTeam.id,
        homeTeamName = homeTeam.name,
        homeTeamShort = homeTeam.shortName,
        homeLogo = homeTeam.logoUrl,
        homeScore = homeTeam.score,
        awayTeamId = awayTeam.id,
        awayTeamName = awayTeam.name,
        awayTeamShort = awayTeam.shortName,
        awayLogo = awayTeam.logoUrl,
        awayScore = awayTeam.score,
        statusName = status.name,
        displayClock = displayClock,
        statusDetail = statusDetail,
        startTimeIso = startTimeIso,
        startTimeEpochMs = startTimeEpochMs,
        venueName = venueName,
        venueCity = venueCity,
        dateKey = dateKey,
        cachedAtMs = now
    )

    private fun CachedMatchEntity.toDomain() = FootballMatch(
        id = id,
        leagueCode = leagueCode,
        leagueName = leagueName,
        homeTeam = TeamSummary(homeTeamId, homeTeamName, homeTeamShort, homeLogo, leagueCode, homeScore),
        awayTeam = TeamSummary(awayTeamId, awayTeamName, awayTeamShort, awayLogo, leagueCode, awayScore),
        status = MatchStatus.entries.firstOrNull { it.name == statusName } ?: MatchStatus.UPCOMING,
        displayClock = displayClock,
        statusDetail = statusDetail,
        startTimeIso = startTimeIso,
        startTimeEpochMs = startTimeEpochMs,
        venueName = venueName,
        venueCity = venueCity
    )

    private fun FootballNewsArticle.toEntity(now: Long) = CachedNewsEntity(
        id = id,
        title = title,
        summary = summary,
        imageUrl = imageUrl,
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        publishedAt = publishedAt,
        category = category,
        leagueCode = leagueCode,
        breakingNews = breakingNews,
        cachedAtMs = now
    )

    private fun CachedNewsEntity.toDomain() = FootballNewsArticle(
        id = id,
        title = title,
        summary = summary,
        imageUrl = imageUrl,
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        publishedAt = publishedAt,
        category = category,
        leagueCode = leagueCode,
        breakingNews = breakingNews
    )

    private fun StandingRow.toEntity(leagueCode: String, idx: Int, now: Long) = CachedStandingEntity(
        compositeId = "${leagueCode}_${teamId}_$idx",
        leagueCode = leagueCode,
        rank = rank,
        teamId = teamId,
        teamName = teamName,
        teamLogo = teamLogo,
        played = played,
        won = won,
        drawn = drawn,
        lost = lost,
        goalsFor = goalsFor,
        goalsAgainst = goalsAgainst,
        goalDifference = goalDifference,
        points = points,
        form = form,
        qualificationNote = qualificationNote,
        cachedAtMs = now
    )

    private fun CachedStandingEntity.toDomain() = StandingRow(
        rank = rank,
        teamId = teamId,
        teamName = teamName,
        teamLogo = teamLogo,
        played = played,
        won = won,
        drawn = drawn,
        lost = lost,
        goalsFor = goalsFor,
        goalsAgainst = goalsAgainst,
        goalDifference = goalDifference,
        points = points,
        form = form,
        qualificationNote = qualificationNote
    )
}
