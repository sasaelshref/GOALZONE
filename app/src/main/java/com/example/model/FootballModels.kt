package com.example.model

enum class MatchStatus {
    LIVE,
    HALFTIME,
    UPCOMING,
    FINISHED,
    POSTPONED
}

data class LeagueInfo(
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val countryEn: String,
    val countryAr: String,
    val region: String,
    val apiFootballId: Int? = null
)

data class TeamSummary(
    val id: String,
    val name: String,
    val shortName: String,
    val logoUrl: String?,
    val leagueCode: String,
    val score: Int? = null
)

data class FootballMatch(
    val id: String,
    val leagueCode: String,
    val leagueName: String,
    val homeTeam: TeamSummary,
    val awayTeam: TeamSummary,
    val status: MatchStatus,
    val displayClock: String,
    val statusDetail: String,
    val startTimeIso: String,
    val startTimeEpochMs: Long,
    val venueName: String?,
    val venueCity: String?,
    val headlineNote: String? = null,
    val homeOddsPct: Int? = null,
    val drawOddsPct: Int? = null,
    val awayOddsPct: Int? = null
)

data class MatchEvent(
    val id: String,
    val minute: String,
    val type: MatchEventType,
    val teamId: String,
    val teamName: String,
    val playerName: String,
    val assistPlayerName: String? = null,
    val detail: String = ""
)

enum class MatchEventType {
    GOAL,
    PENALTY_GOAL,
    OWN_GOAL,
    YELLOW_CARD,
    RED_CARD,
    SUBSTITUTION,
    VAR,
    OTHER
}

data class StatPair(
    val labelKey: String,
    val homeValue: String,
    val awayValue: String,
    val homeNumeric: Float,
    val awayNumeric: Float
)

data class LineupPlayer(
    val id: String,
    val name: String,
    val jersey: String,
    val position: String,
    val starter: Boolean,
    val subbedIn: Boolean = false,
    val subbedOut: Boolean = false,
    val rating: String? = null,
    val goals: Int = 0,
    val assists: Int = 0,
    val yellowCard: Boolean = false,
    val redCard: Boolean = false
)

data class TeamLineup(
    val teamId: String,
    val teamName: String,
    val formation: String?,
    val coachName: String?,
    val starters: List<LineupPlayer>,
    val substitutes: List<LineupPlayer>
)

data class H2HMatch(
    val id: String,
    val date: String,
    val homeName: String,
    val awayName: String,
    val homeScore: Int,
    val awayScore: Int,
    val leagueName: String
)

data class MatchDetailData(
    val match: FootballMatch,
    val events: List<MatchEvent>,
    val stats: List<StatPair>,
    val homeLineup: TeamLineup?,
    val awayLineup: TeamLineup?,
    val h2hMatches: List<H2HMatch>,
    val relatedNews: List<FootballNewsArticle>,
    val standings: List<StandingRow>,
    val manOfTheMatch: String?,
    val attendance: String?,
    val referee: String?,
    val homeWinProb: Int?,
    val drawProb: Int?,
    val awayWinProb: Int?,
    val firstHalfNote: String? = null
)

data class StandingRow(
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
    val form: String? = null,
    val qualificationNote: String? = null
)

data class PlayerLeader(
    val playerId: String,
    val playerName: String,
    val teamId: String,
    val teamName: String,
    val teamLogo: String?,
    val photoUrl: String?,
    val leagueCode: String,
    val goals: Int,
    val assists: Int,
    val appearances: Int
)

data class ClubDetailData(
    val id: String,
    val leagueCode: String,
    val name: String,
    val shortName: String,
    val logoUrl: String?,
    val country: String?,
    val stadium: String?,
    val coach: String?,
    val standingSummary: String?,
    val squad: List<PlayerProfileData>,
    val upcomingMatches: List<FootballMatch>,
    val recentResults: List<FootballMatch>,
    val clubNews: List<FootballNewsArticle>
)

data class PlayerProfileData(
    val id: String,
    val name: String,
    val photoUrl: String?,
    val age: String?,
    val nationality: String?,
    val position: String?,
    val clubId: String,
    val clubName: String,
    val clubLogo: String?,
    val leagueCode: String,
    val jerseyNumber: String?,
    val goals: Int?,
    val assists: Int?,
    val appearances: Int?,
    val minutesPlayed: Int?,
    val yellowCards: Int?,
    val redCards: Int?,
    val rating: String?,
    val careerNotes: List<String> = emptyList()
)

data class FootballNewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val imageUrl: String?,
    val sourceName: String,
    val sourceUrl: String?,
    val publishedAt: String,
    val category: String,
    val leagueCode: String,
    val breakingNews: Boolean = false
)

data class FootballVideo(
    val id: String,
    val title: String,
    val competition: String,
    val category: String,
    val thumbnailUrl: String?,
    val videoUrl: String,
    val publishedAt: String
)

data class SearchResultsBundle(
    val matches: List<FootballMatch> = emptyList(),
    val clubs: List<TeamSummary> = emptyList(),
    val players: List<PlayerProfileData> = emptyList(),
    val leagues: List<LeagueInfo> = emptyList(),
    val news: List<FootballNewsArticle> = emptyList(),
    val coaches: List<Pair<String, String>> = emptyList()
)
