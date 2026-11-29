package com.example.data.remote

import com.example.model.LeagueInfo

object FootballCatalog {
    val supportedLeagues: List<LeagueInfo> = listOf(
        LeagueInfo("eng.1", "Premier League", "الدوري الإنجليزي الممتاز", "England", "إنجلترا", "Europe", 39),
        LeagueInfo("esp.1", "La Liga", "الدوري الإسباني", "Spain", "إسبانيا", "Europe", 140),
        LeagueInfo("ita.1", "Serie A", "الدوري الإيطالي", "Italy", "إيطاليا", "Europe", 135),
        LeagueInfo("ger.1", "Bundesliga", "الدوري الألماني", "Germany", "ألمانيا", "Europe", 78),
        LeagueInfo("fra.1", "Ligue 1", "الدوري الفرنسي", "France", "فرنسا", "Europe", 61),
        LeagueInfo("uefa.champions", "UEFA Champions League", "دوري أبطال أوروبا", "Europe", "أوروبا", "Europe", 2),
        LeagueInfo("uefa.europa", "UEFA Europa League", "الدوري الأوروبي", "Europe", "أوروبا", "Europe", 3),
        LeagueInfo("egy.1", "Egyptian Premier League", "الدوري المصري الممتاز", "Egypt", "مصر", "Africa", 233),
        LeagueInfo("caf.champions", "CAF Champions League", "دوري أبطال إفريقيا", "Africa", "إفريقيا", "Africa", 12),
        LeagueInfo("caf.nations", "Africa Cup of Nations", "كأس الأمم الإفريقية", "Africa", "إفريقيا", "Africa", 6),
        LeagueInfo("fifa.world", "FIFA World Cup", "كأس العالم", "International", "عالمي", "World", 1),
        LeagueInfo("ksa.1", "Saudi Pro League", "دوري روشن السعودي", "Saudi Arabia", "السعودية", "Asia", 307),
        LeagueInfo("afc.champions", "AFC Champions League", "دوري أبطال آسيا", "Asia", "آسيا", "Asia", 17)
    )

    val homeFeaturedLeagueCodes = listOf(
        "eng.1",
        "esp.1",
        "uefa.champions",
        "egy.1",
        "ita.1",
        "ger.1",
        "fra.1",
        "ksa.1"
    )

    fun findLeague(code: String): LeagueInfo? =
        supportedLeagues.firstOrNull { it.code == code }
}
