package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.HomeSectionPrefs
import com.example.data.remote.FootballCatalog
import com.example.model.EditorialNewsArticle
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.FootballVideo
import com.example.model.MatchStatus
import com.example.model.SponsorAd
import com.example.model.TransferItem
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.LastUpdatedBar
import com.example.ui.components.MatchCard
import com.example.ui.components.PulsingLivePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.SponsorBannerCard
import com.example.ui.components.TeamCrest
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.strings
import com.example.viewmodel.SportsFeedState

@Composable
fun HomeScreen(
    sportsState: SportsFeedState,
    userProfile: UserProfile?,
    editorialNews: List<EditorialNewsArticle>,
    transfers: List<TransferItem>,
    sponsorAds: List<SponsorAd>,
    unreadNotifCount: Int,
    homePrefs: HomeSectionPrefs,
    isArabic: Boolean,
    onToggleLanguage: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDateOffset: (Int) -> Unit,
    onSelectPreviewLeague: (String) -> Unit,
    onMatchClick: (leagueCode: String, matchId: String) -> Unit,
    onToggleSaveMatch: (String) -> Unit,
    onLeagueClick: (String) -> Unit,
    onClubClick: (leagueCode: String, teamId: String) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMediaHub: (initialTab: Int) -> Unit,
    onOpenLiveTab: () -> Unit
) {
    var selectedDateOffset by remember { mutableIntStateOf(0) }
    val liveMatches = remember(sportsState.matches) {
        sportsState.matches.filter { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    }
    val upcomingMatches = remember(sportsState.matches) {
        sportsState.matches.filter { it.status == MatchStatus.UPCOMING }
    }
    val finishedMatches = remember(sportsState.matches) {
        sportsState.matches.filter { it.status == MatchStatus.FINISHED }
    }
    val favTeamMatches = remember(sportsState.matches, userProfile?.favoriteTeamId) {
        val favId = userProfile?.favoriteTeamId
        if (favId.isNullOrBlank()) emptyList()
        else sportsState.matches.filter { it.homeTeam.id == favId || it.awayTeam.id == favId }
    }

    val mergedNews = remember(editorialNews, sportsState.news) {
        val fromAdmin = editorialNews.map {
            FootballNewsArticle(
                id = "ed_${it.id}",
                title = it.title,
                summary = it.summary,
                imageUrl = it.imageUrl,
                sourceName = it.sourceName,
                sourceUrl = it.sourceUrl,
                publishedAt = it.createdAt?.toDate()?.toString() ?: "",
                category = it.category,
                leagueCode = it.leagueTag,
                breakingNews = it.breakingNews
            )
        }
        (fromAdmin + sportsState.news).distinctBy { it.title }
    }
    val breakingItems = remember(mergedNews) { mergedNews.filter { it.breakingNews }.ifEmpty { mergedNews.take(2) } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "GOALZONE",
                            style = MaterialTheme.typography.headlineLarge,
                            color = EmeraldPitch
                        )
                        if (userProfile?.proPlan == "PRO") {
                            Surface(
                                color = AmberGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_search_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = strings.searchHint)
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifCount > 0) {
                                    Badge(containerColor = LiveCrimson) {
                                        Text(unreadNotifCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = strings.notificationsCenter)
                        }
                    }
                    IconButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_language_toggle")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = strings.languageLabel)
                    }
                }
            }
        }

        // 2. Last Updated & Offline Cache Indicator
        item {
            LastUpdatedBar(
                lastUpdatedEpochMs = sportsState.lastUpdatedEpochMs,
                fromOfflineCache = sportsState.fromOfflineCache,
                isRefreshing = sportsState.isRefreshing,
                onRefresh = onRefresh
            )
        }

        // 3. Breaking News Banner
        if (breakingItems.isNotEmpty()) {
            item {
                val topBreaking = breakingItems.first()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNewsClick(topBreaking) }
                        .testTag("breaking_news_card"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(LiveCrimson.copy(alpha = 0.14f), MaterialTheme.colorScheme.surfaceVariant)
                                )
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = LiveCrimson,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(14.dp))
                                Text(
                                    text = strings.breakingNews,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onError,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = topBreaking.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Favorite Team Spotlight
        if (homePrefs.showFavoriteTeam) {
            item {
                SectionHeader(title = strings.favoriteTeamMatches)
                Spacer(modifier = Modifier.height(10.dp))
                val favName = userProfile?.favoriteTeamName
                if (favName.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, EmeraldPitch.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLeagueClick("eng.1") }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold)
                            Text(
                                text = if (isArabic) "اختر ناديك المفضل من صفحة البطولات أو الأندية لمتابعة مبارياته وأخباره هنا."
                                else "Pick your favorite club from any league to spotlight its live & upcoming fixtures here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (favTeamMatches.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        favTeamMatches.forEach { match ->
                            MatchCard(
                                match = match,
                                isSaved = userProfile.savedMatchIds.contains(match.id),
                                onToggleSave = { onToggleSaveMatch(match.id) },
                                onClick = { onMatchClick(match.leagueCode, match.id) },
                                onClubClick = onClubClick
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val tid = userProfile.favoriteTeamId ?: return@clickable
                                val lg = userProfile.favoriteTeamLeague ?: "eng.1"
                                onClubClick(lg, tid)
                            }
                    ) {
                        Text(
                            text = if (isArabic) "$favName — لا توجد مباراة مجدولة في هذا اليوم. اضغط لفتح صفحة النادي."
                            else "$favName — No fixture on this date. Tap to view club schedule.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        // 5. Live Now Horizontal Carousel
        if (liveMatches.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "${strings.liveNow} (${liveMatches.size})",
                    actionLabel = strings.all,
                    onActionClick = onOpenLiveTab
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(liveMatches, key = { it.id }) { match ->
                        LiveHeroMiniCard(
                            match = match,
                            onClick = { onMatchClick(match.leagueCode, match.id) }
                        )
                    }
                }
            }
        }

        // 6. Date Switcher & Top Matches Today / Upcoming / Finished
        item {
            SectionHeader(title = strings.topMatchesToday, actionLabel = strings.live, onActionClick = onOpenLiveTab)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    -1 to (if (isArabic) "أمس" else "Yesterday"),
                    0 to (if (isArabic) "اليوم" else "Today"),
                    1 to (if (isArabic) "غداً" else "Tomorrow")
                ).forEach { (offset, label) ->
                    FilterChip(
                        selected = selectedDateOffset == offset,
                        onClick = {
                            selectedDateOffset = offset
                            onSelectDateOffset(offset)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPitch.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPitch
                        )
                    )
                }
            }
        }

        if (sportsState.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EmeraldPitch)
                }
            }
        } else if (sportsState.matches.isEmpty()) {
            item {
                EmptyStateBox(message = strings.noDataYet)
            }
        } else {
            if (upcomingMatches.isNotEmpty()) {
                item {
                    Text(
                        text = strings.upcomingMatches,
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricBlue
                    )
                }
                items(upcomingMatches.take(5), key = { "up_${it.id}" }) { match ->
                    MatchCard(
                        match = match,
                        isSaved = userProfile?.savedMatchIds?.contains(match.id) == true,
                        onToggleSave = { onToggleSaveMatch(match.id) },
                        onClick = { onMatchClick(match.leagueCode, match.id) },
                        onClubClick = onClubClick
                    )
                }
            }

            if (finishedMatches.isNotEmpty()) {
                item {
                    Text(
                        text = strings.finishedMatches,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(finishedMatches.take(5), key = { "fin_${it.id}" }) { match ->
                    MatchCard(
                        match = match,
                        isSaved = userProfile?.savedMatchIds?.contains(match.id) == true,
                        onToggleSave = { onToggleSaveMatch(match.id) },
                        onClick = { onMatchClick(match.leagueCode, match.id) },
                        onClubClick = onClubClick
                    )
                }
            }
        }

        // 7. Sponsor Placement (Hidden for GOALZONE PRO)
        if (userProfile?.proPlan != "PRO" && sponsorAds.isNotEmpty()) {
            item {
                SponsorBannerCard(
                    ad = sponsorAds.first(),
                    onOpenUrl = onOpenVideo
                )
            }
        }

        // 8. Top Competitions Pills
        item {
            SectionHeader(title = strings.topLeagues)
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(FootballCatalog.supportedLeagues, key = { it.code }) { league ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable { onLeagueClick(league.code) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = EmeraldPitch, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) league.nameAr else league.nameEn,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 9. League Standings Preview + Top Scorers
        if (homePrefs.showStandings) {
            item {
                SectionHeader(
                    title = strings.standingsPreview,
                    actionLabel = strings.all,
                    onActionClick = { onLeagueClick(sportsState.previewLeagueCode) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FootballCatalog.homeFeaturedLeagueCodes.take(5)) { code ->
                        val league = FootballCatalog.findLeague(code)
                        FilterChip(
                            selected = sportsState.previewLeagueCode == code,
                            onClick = { onSelectPreviewLeague(code) },
                            label = {
                                Text(if (isArabic) league?.nameAr ?: code else league?.nameEn ?: code)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (sportsState.previewStandings.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sportsState.previewStandings.forEach { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onClubClick(sportsState.previewLeagueCode, row.teamId) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${row.rank}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (row.rank <= 4) EmeraldPitch else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    TeamCrest(row.teamLogo, row.teamName, size = 24.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = row.teamName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.played}P",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    Text(
                                        text = "${row.points} pts",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldPitch
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (sportsState.topScorers.isNotEmpty()) {
            item {
                SectionHeader(title = strings.topScorers)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(sportsState.topScorers, key = { it.playerId }) { scorer ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.width(160.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TeamCrest(scorer.photoUrl ?: scorer.teamLogo, scorer.playerName, size = 36.dp)
                                    Text(
                                        text = "${scorer.goals}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = EmeraldPitch
                                    )
                                }
                                Text(
                                    text = scorer.playerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = scorer.teamName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10. Latest World News
        if (mergedNews.isNotEmpty()) {
            item {
                SectionHeader(
                    title = strings.news,
                    actionLabel = strings.all,
                    onActionClick = { onOpenMediaHub(0) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    mergedNews.take(4).forEach { article ->
                        NewsHeadlineCard(article = article, onClick = { onNewsClick(article) })
                    }
                }
            }
        }

        // 11. Latest Transfers
        if (homePrefs.showTransfers && transfers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = strings.latestTransfers,
                    actionLabel = strings.all,
                    onActionClick = { onOpenMediaHub(1) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(transfers.take(6), key = { it.id }) { tr ->
                        TransferMiniCard(transfer = tr)
                    }
                }
            }
        }

        // 12. Selected Videos & Highlights
        if (homePrefs.showVideos && sportsState.videos.isNotEmpty()) {
            item {
                SectionHeader(
                    title = strings.featuredVideos,
                    actionLabel = strings.all,
                    onActionClick = { onOpenMediaHub(2) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(sportsState.videos.take(8), key = { it.id }) { video ->
                        VideoHighlightCard(video = video, onClick = { onOpenVideo(video.videoUrl) })
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun LiveHeroMiniCard(
    match: FootballMatch,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(235.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.leagueName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                PulsingLivePill(clockText = match.displayClock)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeamCrest(match.homeTeam.logoUrl, match.homeTeam.name, size = 26.dp)
                    Text(match.homeTeam.shortName, style = MaterialTheme.typography.titleSmall)
                }
                Text("${match.homeTeam.score ?: 0}", style = MaterialTheme.typography.titleLarge, color = EmeraldPitch)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeamCrest(match.awayTeam.logoUrl, match.awayTeam.name, size = 26.dp)
                    Text(match.awayTeam.shortName, style = MaterialTheme.typography.titleSmall)
                }
                Text("${match.awayTeam.score ?: 0}", style = MaterialTheme.typography.titleLarge, color = EmeraldPitch)
            }
        }
    }
}

@Composable
fun NewsHeadlineCard(
    article: FootballNewsArticle,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (article.breakingNews) {
                        Text(
                            text = strings.breakingNews,
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveCrimson,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPitch
                    )
                }
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = article.publishedAt.take(10),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun TransferMiniCard(transfer: TransferItem) {
    val badgeColor = when (transfer.status) {
        "OFFICIAL" -> EmeraldPitch
        "POTENTIAL" -> ElectricBlue
        else -> AmberGold
    }
    val badgeLabel = when (transfer.status) {
        "OFFICIAL" -> strings.officialBadge
        "POTENTIAL" -> strings.potentialBadge
        else -> strings.rumorBadge
    }
    Card(
        modifier = Modifier.width(220.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(transfer.playerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(transfer.fromClub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = EmeraldPitch, modifier = Modifier.size(16.dp))
                Text(transfer.toClub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(transfer.fee, style = MaterialTheme.typography.labelLarge, color = EmeraldPitch)
        }
    }
}

@Composable
fun VideoHighlightCard(video: FootballVideo, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(220.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!video.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = strings.watchOfficialVideo,
                        tint = EmeraldPitch,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = video.competition,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
