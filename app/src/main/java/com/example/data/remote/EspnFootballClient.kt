package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.model.ClubDetailData
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.FootballVideo
import com.example.model.H2HMatch
import com.example.model.LineupPlayer
import com.example.model.MatchDetailData
import com.example.model.MatchEvent
import com.example.model.MatchEventType
import com.example.model.MatchStatus
import com.example.model.PlayerLeader
import com.example.model.PlayerProfileData
import com.example.model.StandingRow
import com.example.model.StatPair
import com.example.model.TeamLineup
import com.example.model.TeamSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class EspnFootballClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val baseSite = "https://site.api.espn.com/apis/site/v2/sports/soccer"
    private val baseV2 = "https://site.api.espn.com/apis/v2/sports/soccer"

    private suspend fun getJsonObject(url: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GOALZONE-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                JSONObject(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Request failed for $url: ${e.message}")
            null
        }
    }

    private suspend fun getJsonText(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GOALZONE-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Text request failed for $url: ${e.message}")
            null
        }
    }

    suspend fun fetchScoreboard(leagueCode: String, dateYyyyMmDd: String? = null): List<FootballMatch> {
        val url = buildString {
            append("$baseSite/$leagueCode/scoreboard")
            if (!dateYyyyMmDd.isNullOrBlank()) append("?dates=$dateYyyyMmDd")
        }
        val root = getJsonObject(url) ?: return emptyList()
        val leagueTitle = root.optJSONArray("leagues")?.optJSONObject(0)?.optString("name")
            ?.takeIf { it.isNotBlank() }
            ?: FootballCatalog.findLeague(leagueCode)?.nameEn
            ?: leagueCode
        val events = root.optJSONArray("events") ?: return emptyList()
        return buildList {
            for (i in 0 until events.length()) {
                val ev = events.optJSONObject(i) ?: continue
                parseMatch(ev, leagueCode, leagueTitle)?.let { add(it) }
            }
        }
    }

    suspend fun fetchMultiLeagueScoreboard(
        leagueCodes: List<String>,
        dateYyyyMmDd: String? = null
    ): List<FootballMatch> = coroutineScope {
        leagueCodes.map { code ->
            async { fetchScoreboard(code, dateYyyyMmDd) }
        }.awaitAll().flatten().sortedWith(
            compareBy<FootballMatch> {
                when (it.status) {
                    MatchStatus.LIVE -> 0
                    MatchStatus.HALFTIME -> 1
                    MatchStatus.UPCOMING -> 2
                    MatchStatus.FINISHED -> 3
                    MatchStatus.POSTPONED -> 4
                }
            }.thenBy { it.startTimeEpochMs }
        )
    }

    suspend fun fetchMatchDetail(leagueCode: String, matchId: String): MatchDetailData? {
        val root = getJsonObject("$baseSite/$leagueCode/summary?event=$matchId") ?: return null
        val header = root.optJSONObject("header") ?: return null
        val leagueTitle = header.optJSONObject("league")?.optString("name")
            ?.takeIf { it.isNotBlank() }
            ?: FootballCatalog.findLeague(leagueCode)?.nameEn
            ?: leagueCode
        val comp = header.optJSONArray("competitions")?.optJSONObject(0) ?: return null

        val match = parseMatchFromCompetition(
            eventId = header.optString("id", matchId),
            dateIso = comp.optString("date", ""),
            comp = comp,
            leagueCode = leagueCode,
            leagueTitle = leagueTitle,
            gameInfo = root.optJSONObject("gameInfo"),
            predictor = root.optJSONObject("predictor")
        ) ?: return null

        val events = parseKeyEvents(root.optJSONArray("keyEvents"), match.homeTeam, match.awayTeam)
        val stats = parseTeamStats(root.optJSONObject("boxscore")?.optJSONArray("teams"), match.homeTeam.id)
        val (homeLineup, awayLineup) = parseRosters(root.optJSONArray("rosters"), match.homeTeam.id)
        val h2h = parseH2H(root.optJSONArray("headToHeadGames"))
        val news = parseNewsArray(root.optJSONObject("news")?.optJSONArray("articles"), "MATCH", leagueCode)
        val standings = parseStandingsGroups(root.optJSONObject("standings"))

        val gameInfo = root.optJSONObject("gameInfo")
        val attendance = gameInfo?.optInt("attendance", 0)?.takeIf { it > 0 }?.toString()
        val officials = gameInfo?.optJSONArray("officials")
        val referee = officials?.optJSONObject(0)?.optString("displayName")?.takeIf { it.isNotBlank() }

        val predictor = root.optJSONObject("predictor")
        val homeProb = predictor?.optJSONObject("homeTeam")?.optDouble("gameProjection", -1.0)
            ?.takeIf { it >= 0.0 }?.roundToInt()
        val awayProb = predictor?.optJSONObject("awayTeam")?.optDouble("gameProjection", -1.0)
            ?.takeIf { it >= 0.0 }?.roundToInt()
        val drawProb = if (homeProb != null && awayProb != null) {
            (100 - homeProb - awayProb).coerceIn(0, 100)
        } else null

        // MOTM if ESPN provides featured athlete or highest rated
        val allPlayers = (homeLineup?.starters.orEmpty() + awayLineup?.starters.orEmpty())
        val motm = allPlayers
            .filter { !it.rating.isNullOrBlank() }
            .maxByOrNull { it.rating?.toDoubleOrNull() ?: 0.0 }
            ?.name

        return MatchDetailData(
            match = match,
            events = events,
            stats = stats,
            homeLineup = homeLineup,
            awayLineup = awayLineup,
            h2hMatches = h2h,
            relatedNews = news,
            standings = standings,
            manOfTheMatch = motm,
            attendance = attendance,
            referee = referee,
            homeWinProb = homeProb,
            drawProb = drawProb,
            awayWinProb = awayProb
        )
    }

    suspend fun fetchStandings(leagueCode: String, seasonYear: Int? = null): List<StandingRow> {
        val url = buildString {
            append("$baseV2/$leagueCode/standings")
            if (seasonYear != null) append("?season=$seasonYear")
        }
        val root = getJsonObject(url) ?: return emptyList()
        return parseStandingsGroups(root)
    }

    suspend fun fetchLeagueTeams(leagueCode: String): List<TeamSummary> {
        val root = getJsonObject("$baseSite/$leagueCode/teams") ?: return emptyList()
        val sports = root.optJSONArray("sports") ?: return emptyList()
        val leagues = sports.optJSONObject(0)?.optJSONArray("leagues") ?: return emptyList()
        val teamsArr = leagues.optJSONObject(0)?.optJSONArray("teams") ?: return emptyList()
        return buildList {
            for (i in 0 until teamsArr.length()) {
                val teamObj = teamsArr.optJSONObject(i)?.optJSONObject("team") ?: continue
                val id = teamObj.optString("id")
                val name = teamObj.optString("displayName")
                if (id.isBlank() || name.isBlank()) continue
                val shortName = teamObj.optString("shortDisplayName", name)
                val logo = teamObj.optJSONArray("logos")?.optJSONObject(0)?.optString("href")
                    ?.takeIf { it.isNotBlank() }
                add(TeamSummary(id = id, name = name, shortName = shortName, logoUrl = logo, leagueCode = leagueCode))
            }
        }
    }

    suspend fun fetchLeagueTopScorers(leagueCode: String): List<PlayerLeader> {
        val root = getJsonObject("$baseSite/$leagueCode/statistics") ?: return emptyList()
        val statsArr = root.optJSONArray("stats") ?: return emptyList()
        val leaders = mutableListOf<PlayerLeader>()
        for (i in 0 until statsArr.length()) {
            val category = statsArr.optJSONObject(i) ?: continue
            val catName = category.optString("name")
            if (catName != "goalsLeaders" && catName != "topScorers" && i > 0) continue
            val catLeaders = category.optJSONArray("leaders") ?: continue
            for (j in 0 until catLeaders.length()) {
                val item = catLeaders.optJSONObject(j) ?: continue
                val athlete = item.optJSONObject("athlete") ?: continue
                val team = item.optJSONObject("team")
                val id = athlete.optString("id")
                val name = athlete.optString("displayName")
                if (id.isBlank() || name.isBlank()) continue
                val goals = item.optDouble("value", 0.0).roundToInt()
                val photo = athlete.optJSONObject("headshot")?.optString("href")?.takeIf { it.isNotBlank() }
                val teamId = team?.optString("id").orEmpty()
                val teamName = team?.optString("displayName").orEmpty()
                val teamLogo = team?.optJSONArray("logos")?.optJSONObject(0)?.optString("href")
                leaders.add(
                    PlayerLeader(
                        playerId = id,
                        playerName = name,
                        teamId = teamId,
                        teamName = teamName,
                        teamLogo = teamLogo,
                        photoUrl = photo,
                        leagueCode = leagueCode,
                        goals = goals,
                        assists = 0,
                        appearances = 0
                    )
                )
            }
            if (leaders.isNotEmpty()) break
        }
        return leaders
    }

    suspend fun fetchClubDetail(leagueCode: String, teamId: String): ClubDetailData? = coroutineScope {
        val teamDeferred = async { getJsonObject("$baseSite/$leagueCode/teams/$teamId") }
        val rosterDeferred = async { getJsonObject("$baseSite/$leagueCode/teams/$teamId/roster") }
        val scheduleDeferred = async { getJsonObject("$baseSite/$leagueCode/teams/$teamId/schedule") }
        val newsDeferred = async { fetchNews(leagueCode) }

        val teamRoot = teamDeferred.await() ?: return@coroutineScope null
        val teamObj = teamRoot.optJSONObject("team") ?: return@coroutineScope null
        val name = teamObj.optString("displayName", "Club")
        val shortName = teamObj.optString("shortDisplayName", name)
        val logo = teamObj.optJSONArray("logos")?.optJSONObject(0)?.optString("href")?.takeIf { it.isNotBlank() }
        val venue = teamObj.optJSONObject("franchise")?.optJSONObject("venue")
        val stadium = venue?.optString("fullName")?.takeIf { it.isNotBlank() }
        val country = venue?.optJSONObject("address")?.optString("country")?.takeIf { it.isNotBlank() }
            ?: FootballCatalog.findLeague(leagueCode)?.countryEn
        val standingSummary = teamObj.optString("standingSummary").takeIf { it.isNotBlank() }

        val rosterRoot = rosterDeferred.await()
        val coach = rosterRoot?.optJSONArray("coach")?.optJSONObject(0)?.let {
            listOfNotNull(
                it.optString("firstName").takeIf { s -> s.isNotBlank() },
                it.optString("lastName").takeIf { s -> s.isNotBlank() }
            ).joinToString(" ").takeIf { s -> s.isNotBlank() }
        }
        val athletesArr = rosterRoot?.optJSONArray("athletes")
        val squad = buildList {
            if (athletesArr != null) {
                for (i in 0 until athletesArr.length()) {
                    val ath = athletesArr.optJSONObject(i) ?: continue
                    parseAthleteToPlayer(ath, teamId, name, logo, leagueCode)?.let { add(it) }
                }
            }
        }

        val scheduleRoot = scheduleDeferred.await()
        val eventsArr = scheduleRoot?.optJSONArray("events")
        val leagueTitle = FootballCatalog.findLeague(leagueCode)?.nameEn ?: leagueCode
        val allMatches = buildList {
            if (eventsArr != null) {
                for (i in 0 until eventsArr.length()) {
                    val ev = eventsArr.optJSONObject(i) ?: continue
                    parseMatch(ev, leagueCode, leagueTitle)?.let { add(it) }
                }
            }
        }
        val upcoming = allMatches.filter { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
            .sortedBy { it.startTimeEpochMs }
        val recent = allMatches.filter { it.status == MatchStatus.FINISHED }
            .sortedByDescending { it.startTimeEpochMs }

        val clubNews = newsDeferred.await().filter {
            it.title.contains(shortName, ignoreCase = true) ||
                it.summary.contains(shortName, ignoreCase = true)
        }.ifEmpty { newsDeferred.await().take(6) }

        ClubDetailData(
            id = teamId,
            leagueCode = leagueCode,
            name = name,
            shortName = shortName,
            logoUrl = logo,
            country = country,
            stadium = stadium,
            coach = coach,
            standingSummary = standingSummary,
            squad = squad,
            upcomingMatches = upcoming,
            recentResults = recent,
            clubNews = clubNews
        )
    }

    suspend fun fetchNews(leagueCode: String = "all"): List<FootballNewsArticle> {
        val url = if (leagueCode == "all") "$baseSite/all/news" else "$baseSite/$leagueCode/news"
        val root = getJsonObject(url) ?: return emptyList()
        return parseNewsArray(root.optJSONArray("articles"), categoryFromLeague(leagueCode), leagueCode)
    }

    suspend fun fetchVideos(): List<FootballVideo> {
        val list = mutableListOf<FootballVideo>()
        // 1. Real ESPN News videos across top leagues
        val newsRoot = getJsonObject("$baseSite/all/news")
        val articles = newsRoot?.optJSONArray("articles")
        if (articles != null) {
            for (i in 0 until articles.length()) {
                val art = articles.optJSONObject(i) ?: continue
                val headline = art.optString("headline")
                val published = art.optString("published")
                val videos = art.optJSONArray("videos") ?: continue
                for (v in 0 until videos.length()) {
                    val vid = videos.optJSONObject(v) ?: continue
                    val videoTitle = vid.optString("headline", headline).ifBlank { headline }
                    val thumb = vid.optString("thumbnail").takeIf { it.isNotBlank() }
                    val webHref = vid.optJSONObject("links")?.optJSONObject("web")?.optString("href")
                        ?.takeIf { it.isNotBlank() }
                        ?: vid.optJSONObject("links")?.optJSONObject("source")?.optJSONObject("mezzanine")?.optString("href")
                        ?: continue
                    list.add(
                        FootballVideo(
                            id = "espn_vid_${vid.optString("id", "$i-$v")}",
                            title = videoTitle,
                            competition = "ESPN Football",
                            category = "Highlights & Clips",
                            thumbnailUrl = thumb,
                            videoUrl = webHref,
                            publishedAt = published
                        )
                    )
                }
            }
        }
        // 2. ScoreBat public football highlights feed (official competition links)
        val scoreBatRaw = getJsonText("https://www.scorebat.com/video-api/v3/feed/")
        if (!scoreBatRaw.isNullOrBlank()) {
            try {
                val sbObj = JSONObject(scoreBatRaw)
                val resp = sbObj.optJSONArray("response")
                if (resp != null) {
                    for (i in 0 until minOf(resp.length(), 15)) {
                        val item = resp.optJSONObject(i) ?: continue
                        val title = item.optString("title")
                        val competition = item.optString("competition", "Highlights")
                        val thumb = item.optString("thumbnail").takeIf { it.isNotBlank() }
                        val matchUrl = item.optString("matchviewUrl").takeIf { it.isNotBlank() } ?: continue
                        val date = item.optString("date")
                        list.add(
                            FootballVideo(
                                id = "sb_${i}_${title.hashCode()}",
                                title = title,
                                competition = competition,
                                category = "Match Highlights",
                                thumbnailUrl = thumb,
                                videoUrl = matchUrl,
                                publishedAt = date
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ScoreBat parse skipped: ${e.message}")
            }
        }
        return list.distinctBy { it.title }
    }

    suspend fun searchRemotePlayersAndClubs(query: String, leagues: List<String>): Pair<List<TeamSummary>, List<PlayerProfileData>> {
        if (query.isBlank()) return emptyList<TeamSummary>() to emptyList()
        val clubs = mutableListOf<TeamSummary>()
        coroutineScope {
            val fetched = leagues.take(6).map { code -> async { fetchLeagueTeams(code) } }.awaitAll().flatten()
            clubs.addAll(
                fetched.filter {
                    it.name.contains(query, ignoreCase = true) ||
                        it.shortName.contains(query, ignoreCase = true)
                }
            )
        }
        return clubs.distinctBy { it.id } to emptyList()
    }

    fun hasApiFootballKey(): Boolean =
        BuildConfig.API_FOOTBALL_KEY.isNotBlank() && BuildConfig.API_FOOTBALL_KEY != "MY_API_FOOTBALL_KEY"

    // --- Parsers ---

    private fun parseMatch(ev: JSONObject, leagueCode: String, leagueTitle: String): FootballMatch? {
        val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val id = ev.optString("id").takeIf { it.isNotBlank() } ?: return null
        val dateIso = ev.optString("date", comp.optString("date", ""))
        return parseMatchFromCompetition(
            eventId = id,
            dateIso = dateIso,
            comp = comp,
            leagueCode = leagueCode,
            leagueTitle = leagueTitle,
            gameInfo = null,
            predictor = null,
            outerStatus = ev.optJSONObject("status")
        )
    }

    private fun parseMatchFromCompetition(
        eventId: String,
        dateIso: String,
        comp: JSONObject,
        leagueCode: String,
        leagueTitle: String,
        gameInfo: JSONObject?,
        predictor: JSONObject?,
        outerStatus: JSONObject? = null
    ): FootballMatch? {
        val competitors = comp.optJSONArray("competitors") ?: return null
        if (competitors.length() < 2) return null

        var homeObj: JSONObject? = null
        var awayObj: JSONObject? = null
        for (i in 0 until competitors.length()) {
            val c = competitors.optJSONObject(i) ?: continue
            when (c.optString("homeAway")) {
                "home" -> homeObj = c
                "away" -> awayObj = c
            }
        }
        if (homeObj == null) homeObj = competitors.optJSONObject(0)
        if (awayObj == null) awayObj = competitors.optJSONObject(1)
        if (homeObj == null || awayObj == null) return null

        val statusObj = comp.optJSONObject("status") ?: outerStatus
        val typeObj = statusObj?.optJSONObject("type")
        val state = typeObj?.optString("state", "pre") ?: "pre"
        val statusName = typeObj?.optString("name", "") ?: ""
        val detail = typeObj?.optString("shortDetail", typeObj.optString("detail", "")) ?: ""
        val displayClock = statusObj?.optString("displayClock", "") ?: ""

        val matchStatus = when {
            statusName.contains("HALFTIME", ignoreCase = true) || detail.equals("HT", ignoreCase = true) -> MatchStatus.HALFTIME
            statusName.contains("POSTPONED", ignoreCase = true) -> MatchStatus.POSTPONED
            state == "in" -> MatchStatus.LIVE
            state == "post" -> MatchStatus.FINISHED
            else -> MatchStatus.UPCOMING
        }

        val homeTeam = parseTeamSummary(homeObj, leagueCode, matchStatus != MatchStatus.UPCOMING && matchStatus != MatchStatus.POSTPONED)
        val awayTeam = parseTeamSummary(awayObj, leagueCode, matchStatus != MatchStatus.UPCOMING && matchStatus != MatchStatus.POSTPONED)

        val venueObj = comp.optJSONObject("venue") ?: gameInfo?.optJSONObject("venue")
        val venueName = venueObj?.optString("fullName")?.takeIf { it.isNotBlank() }
        val venueCity = venueObj?.optJSONObject("address")?.optString("city")?.takeIf { it.isNotBlank() }

        val homeOdds = predictor?.optJSONObject("homeTeam")?.optDouble("gameProjection", -1.0)
            ?.takeIf { it >= 0 }?.roundToInt()
        val awayOdds = predictor?.optJSONObject("awayTeam")?.optDouble("gameProjection", -1.0)
            ?.takeIf { it >= 0 }?.roundToInt()
        val drawOdds = if (homeOdds != null && awayOdds != null) (100 - homeOdds - awayOdds).coerceIn(0, 100) else null

        val epochMs = parseIsoToEpochMs(dateIso)

        return FootballMatch(
            id = eventId,
            leagueCode = leagueCode,
            leagueName = leagueTitle,
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            status = matchStatus,
            displayClock = displayClock.ifBlank { detail },
            statusDetail = detail,
            startTimeIso = dateIso,
            startTimeEpochMs = epochMs,
            venueName = venueName,
            venueCity = venueCity,
            homeOddsPct = homeOdds,
            drawOddsPct = drawOdds,
            awayOddsPct = awayOdds
        )
    }

    private fun parseTeamSummary(compObj: JSONObject, leagueCode: String, includeScore: Boolean): TeamSummary {
        val team = compObj.optJSONObject("team")
        val id = team?.optString("id", compObj.optString("id")) ?: ""
        val name = team?.optString("displayName") ?: team?.optString("name") ?: "Team"
        val shortName = team?.optString("shortDisplayName") ?: team?.optString("abbreviation") ?: name
        val logo = team?.optString("logo")?.takeIf { it.isNotBlank() }
            ?: team?.optJSONArray("logos")?.optJSONObject(0)?.optString("href")?.takeIf { it.isNotBlank() }
        val scoreStr = compObj.optString("score", "")
        val score = if (includeScore) scoreStr.toIntOrNull() else null
        return TeamSummary(id = id, name = name, shortName = shortName, logoUrl = logo, leagueCode = leagueCode, score = score)
    }

    private fun parseKeyEvents(arr: JSONArray?, home: TeamSummary, away: TeamSummary): List<MatchEvent> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val ev = arr.optJSONObject(i) ?: continue
                val minute = ev.optJSONObject("clock")?.optString("displayValue", "") ?: ""
                val typeText = ev.optJSONObject("type")?.optString("text", "") ?: ""
                val text = ev.optString("text", "")
                val teamId = ev.optJSONObject("team")?.optString("id", "") ?: ""
                val teamName = when (teamId) {
                    home.id -> home.shortName
                    away.id -> away.shortName
                    else -> ev.optJSONObject("team")?.optString("displayName", "") ?: ""
                }
                val participants = ev.optJSONArray("participants")
                val player = participants?.optJSONObject(0)?.optJSONObject("athlete")?.optString("displayName")
                    ?: text
                val assist = participants?.optJSONObject(1)?.optJSONObject("athlete")?.optString("displayName")
                val type = when {
                    typeText.contains("Penalty", ignoreCase = true) && typeText.contains("Goal", ignoreCase = true) -> MatchEventType.PENALTY_GOAL
                    typeText.contains("Own Goal", ignoreCase = true) -> MatchEventType.OWN_GOAL
                    typeText.contains("Goal", ignoreCase = true) -> MatchEventType.GOAL
                    typeText.contains("Yellow", ignoreCase = true) -> MatchEventType.YELLOW_CARD
                    typeText.contains("Red", ignoreCase = true) -> MatchEventType.RED_CARD
                    typeText.contains("Substitution", ignoreCase = true) -> MatchEventType.SUBSTITUTION
                    typeText.contains("VAR", ignoreCase = true) -> MatchEventType.VAR
                    else -> MatchEventType.OTHER
                }
                add(
                    MatchEvent(
                        id = ev.optString("id", "ev_$i"),
                        minute = minute,
                        type = type,
                        teamId = teamId,
                        teamName = teamName,
                        playerName = player,
                        assistPlayerName = assist,
                        detail = text
                    )
                )
            }
        }
    }

    private fun parseTeamStats(teamsArr: JSONArray?, homeId: String): List<StatPair> {
        if (teamsArr == null || teamsArr.length() < 2) return emptyList()
        var homeStatsArr: JSONArray? = null
        var awayStatsArr: JSONArray? = null
        for (i in 0 until teamsArr.length()) {
            val t = teamsArr.optJSONObject(i) ?: continue
            val tid = t.optJSONObject("team")?.optString("id")
            if (tid == homeId) homeStatsArr = t.optJSONArray("statistics")
            else awayStatsArr = t.optJSONArray("statistics")
        }
        if (homeStatsArr == null || awayStatsArr == null) return emptyList()
        val awayMap = mutableMapOf<String, String>()
        for (i in 0 until awayStatsArr.length()) {
            val s = awayStatsArr.optJSONObject(i) ?: continue
            awayMap[s.optString("name")] = s.optString("displayValue", "0")
        }
        val wantedOrder = listOf(
            "possessionPct" to "possession",
            "totalShots" to "shots",
            "shotsOnTarget" to "shotsOnTarget",
            "wonCorners" to "corners",
            "foulsCommitted" to "fouls",
            "offsides" to "offsides",
            "yellowCards" to "yellowCards",
            "redCards" to "redCards"
        )
        val homeMap = mutableMapOf<String, String>()
        for (i in 0 until homeStatsArr.length()) {
            val s = homeStatsArr.optJSONObject(i) ?: continue
            homeMap[s.optString("name")] = s.optString("displayValue", "0")
        }
        return wantedOrder.mapNotNull { (apiKey, labelKey) ->
            val hVal = homeMap[apiKey] ?: return@mapNotNull null
            val aVal = awayMap[apiKey] ?: "0"
            val hNum = hVal.replace("%", "").toFloatOrNull() ?: 0f
            val aNum = aVal.replace("%", "").toFloatOrNull() ?: 0f
            StatPair(labelKey, hVal, aVal, hNum, aNum)
        }
    }

    private fun parseRosters(rostersArr: JSONArray?, homeId: String): Pair<TeamLineup?, TeamLineup?> {
        if (rostersArr == null) return null to null
        var homeLineup: TeamLineup? = null
        var awayLineup: TeamLineup? = null
        for (i in 0 until rostersArr.length()) {
            val r = rostersArr.optJSONObject(i) ?: continue
            val teamObj = r.optJSONObject("team")
            val teamId = teamObj?.optString("id") ?: ""
            val teamName = teamObj?.optString("displayName") ?: ""
            val formation = r.optString("formation").takeIf { it.isNotBlank() }
            val rosterList = r.optJSONArray("roster")
            val starters = mutableListOf<LineupPlayer>()
            val subs = mutableListOf<LineupPlayer>()
            if (rosterList != null) {
                for (j in 0 until rosterList.length()) {
                    val item = rosterList.optJSONObject(j) ?: continue
                    val ath = item.optJSONObject("athlete") ?: continue
                    val starter = item.optBoolean("starter", false)
                    val player = LineupPlayer(
                        id = ath.optString("id", "$j"),
                        name = ath.optString("displayName", "Player"),
                        jersey = item.optString("jersey", ""),
                        position = item.optJSONObject("position")?.optString("abbreviation", "") ?: "",
                        starter = starter,
                        subbedIn = item.optBoolean("subbedIn", false),
                        subbedOut = item.optBoolean("subbedOut", false),
                        yellowCard = item.optBoolean("yellowCards", false),
                        redCard = item.optBoolean("redCards", false)
                    )
                    if (starter) starters.add(player) else subs.add(player)
                }
            }
            val lineup = TeamLineup(teamId, teamName, formation, null, starters, subs)
            if (teamId == homeId) homeLineup = lineup else awayLineup = lineup
        }
        return homeLineup to awayLineup
    }

    private fun parseH2H(arr: JSONArray?): List<H2HMatch> {
        if (arr == null) return emptyList()
        val list = mutableListOf<H2HMatch>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val events = item.optJSONArray("events") ?: continue
            for (j in 0 until events.length()) {
                val ev = events.optJSONObject(j) ?: continue
                val homeScore = ev.optString("homeTeamScore").toIntOrNull() ?: 0
                val awayScore = ev.optString("awayTeamScore").toIntOrNull() ?: 0
                list.add(
                    H2HMatch(
                        id = ev.optString("id", "h2h_${i}_$j"),
                        date = ev.optString("gameDate", "").take(10),
                        homeName = ev.optString("homeTeamDisplayName", ev.optString("homeTeam", "Home")),
                        awayName = ev.optString("awayTeamDisplayName", ev.optString("awayTeam", "Away")),
                        homeScore = homeScore,
                        awayScore = awayScore,
                        leagueName = ev.optString("leagueName", "")
                    )
                )
            }
        }
        return list.take(8)
    }

    private fun parseStandingsGroups(root: JSONObject?): List<StandingRow> {
        if (root == null) return emptyList()
        val rows = mutableListOf<StandingRow>()
        val children = root.optJSONArray("children")
        if (children != null && children.length() > 0) {
            for (c in 0 until children.length()) {
                val group = children.optJSONObject(c) ?: continue
                val groupName = group.optString("name", "")
                val entries = group.optJSONObject("standings")?.optJSONArray("entries") ?: continue
                parseStandingEntries(entries, groupName, rows)
            }
        } else {
            val entries = root.optJSONObject("standings")?.optJSONArray("entries")
                ?: root.optJSONArray("entries")
            if (entries != null) parseStandingEntries(entries, null, rows)
        }
        return rows
    }

    private fun parseStandingEntries(entries: JSONArray, groupName: String?, out: MutableList<StandingRow>) {
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val team = entry.optJSONObject("team") ?: continue
            val teamId = team.optString("id")
            val teamName = team.optString("displayName", team.optString("name", "Team"))
            val logo = team.optJSONArray("logos")?.optJSONObject(0)?.optString("href")?.takeIf { it.isNotBlank() }
            val statsArr = entry.optJSONArray("stats") ?: JSONArray()
            val statsMap = mutableMapOf<String, Int>()
            for (s in 0 until statsArr.length()) {
                val st = statsArr.optJSONObject(s) ?: continue
                statsMap[st.optString("name")] = st.optDouble("value", 0.0).roundToInt()
            }
            val note = entry.optJSONObject("note")?.optString("description")?.takeIf { it.isNotBlank() }
                ?: groupName?.takeIf { it.isNotBlank() }
            out.add(
                StandingRow(
                    rank = statsMap["rank"] ?: (i + 1),
                    teamId = teamId,
                    teamName = teamName,
                    teamLogo = logo,
                    played = statsMap["gamesPlayed"] ?: 0,
                    won = statsMap["wins"] ?: 0,
                    drawn = statsMap["ties"] ?: 0,
                    lost = statsMap["losses"] ?: 0,
                    goalsFor = statsMap["pointsFor"] ?: 0,
                    goalsAgainst = statsMap["pointsAgainst"] ?: 0,
                    goalDifference = statsMap["pointDifferential"] ?: 0,
                    points = statsMap["points"] ?: 0,
                    qualificationNote = note
                )
            )
        }
    }

    private fun parseNewsArray(articles: JSONArray?, category: String, leagueCode: String): List<FootballNewsArticle> {
        if (articles == null) return emptyList()
        return buildList {
            for (i in 0 until articles.length()) {
                val art = articles.optJSONObject(i) ?: continue
                val headline = art.optString("headline")
                if (headline.isBlank()) continue
                val desc = art.optString("description", headline)
                val img = art.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                val sourceUrl = art.optJSONObject("links")?.optJSONObject("web")?.optString("href")?.takeIf { it.isNotBlank() }
                val published = art.optString("published", "")
                val type = art.optString("type", "")
                val isTransfer = headline.contains("transfer", ignoreCase = true) ||
                    headline.contains("sign", ignoreCase = true) ||
                    headline.contains("deal", ignoreCase = true) ||
                    headline.contains("loan", ignoreCase = true)
                add(
                    FootballNewsArticle(
                        id = "espn_${art.optString("dataSourceIdentifier", "${leagueCode}_$i")}",
                        title = headline,
                        summary = desc,
                        imageUrl = img,
                        sourceName = art.optString("byline").ifBlank { "ESPN Football" },
                        sourceUrl = sourceUrl,
                        publishedAt = published,
                        category = if (isTransfer) "TRANSFERS" else category,
                        leagueCode = leagueCode,
                        breakingNews = type.equals("HeadlineNews", ignoreCase = true) && i == 0
                    )
                )
            }
        }
    }

    private fun parseAthleteToPlayer(
        ath: JSONObject,
        clubId: String,
        clubName: String,
        clubLogo: String?,
        leagueCode: String
    ): PlayerProfileData? {
        val id = ath.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = ath.optString("displayName").takeIf { it.isNotBlank() } ?: return null
        val age = ath.optInt("age", 0).takeIf { it > 0 }?.toString()
        val nationality = ath.optJSONObject("citizenship")?.optString("name")
            ?: ath.optString("birthPlace").takeIf { it.isNotBlank() }
        val pos = ath.optJSONObject("position")?.optString("displayName")
            ?: ath.optJSONObject("position")?.optString("abbreviation")
        val jersey = ath.optString("jersey").takeIf { it.isNotBlank() }
        val photo = ath.optJSONObject("headshot")?.optString("href")?.takeIf { it.isNotBlank() }
        return PlayerProfileData(
            id = id,
            name = name,
            photoUrl = photo,
            age = age,
            nationality = nationality,
            position = pos,
            clubId = clubId,
            clubName = clubName,
            clubLogo = clubLogo,
            leagueCode = leagueCode,
            jerseyNumber = jersey,
            goals = null,
            assists = null,
            appearances = null,
            minutesPlayed = null,
            yellowCards = null,
            redCards = null,
            rating = null
        )
    }

    private fun categoryFromLeague(code: String): String = when (code) {
        "eng.1" -> "PREMIER_LEAGUE"
        "esp.1" -> "LA_LIGA"
        "ita.1" -> "SERIE_A"
        "ger.1" -> "BUNDESLIGA"
        "fra.1" -> "LIGUE_1"
        "egy.1" -> "EGYPTIAN_PL"
        "uefa.champions" -> "UCL"
        "fifa.world" -> "WORLD_CUP"
        else -> "GLOBAL"
    }

    private fun parseIsoToEpochMs(iso: String): Long {
        if (iso.isBlank()) return 0L
        val patterns = listOf("yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                return sdf.parse(iso)?.time ?: continue
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    companion object {
        private const val TAG = "EspnFootballClient"
    }
}
