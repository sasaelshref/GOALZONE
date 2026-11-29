package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.remote.FootballCatalog
import com.example.model.FootballNewsArticle
import com.example.model.PlayerProfileData
import com.example.model.UiState
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.MatchCard
import com.example.ui.components.TeamCrest
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.strings
import com.example.viewmodel.ClubDetailViewModel
import com.example.viewmodel.LeagueDetailViewModel

@Composable
fun LeaguesScreen(
    followedLeagueIds: List<String>,
    isArabic: Boolean,
    onToggleFollowLeague: (String) -> Unit,
    onLeagueClick: (String) -> Unit
) {
    var regionFilter by remember { mutableStateOf("ALL") }
    val filtered = remember(regionFilter) {
        if (regionFilter == "ALL") FootballCatalog.supportedLeagues
        else FootballCatalog.supportedLeagues.filter { it.region == regionFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(strings.leagues, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(10.dp))
            val regions = listOf(
                "ALL" to strings.all,
                "Europe" to (if (isArabic) "أوروبا" else "Europe"),
                "Africa" to (if (isArabic) "إفريقيا" else "Africa"),
                "Asia" to (if (isArabic) "آسيا والعرب" else "Asia & Arab"),
                "World" to (if (isArabic) "عالمي" else "World")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(regions) { (key, label) ->
                    FilterChip(
                        selected = regionFilter == key,
                        onClick = { regionFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.code }) { league ->
                val isFollowed = followedLeagueIds.contains(league.code)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLeagueClick(league.code) }
                        .testTag("league_card_${league.code}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, if (isFollowed) EmeraldPitch.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = EmeraldPitch.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = EmeraldPitch,
                                    modifier = Modifier.padding(10.dp).size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (isArabic) league.nameAr else league.nameEn,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (isArabic) league.countryAr else league.countryEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleFollowLeague(league.code) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (isFollowed) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = strings.follow,
                                tint = if (isFollowed) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueDetailScreen(
    leagueCode: String,
    isFollowed: Boolean,
    savedMatchIds: List<String>,
    isArabic: Boolean,
    onToggleFollow: () -> Unit,
    onToggleSaveMatch: (String) -> Unit,
    onBack: () -> Unit,
    onMatchClick: (String, String) -> Unit,
    onClubClick: (String, String) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit
) {
    val context = LocalContext.current
    val vm: LeagueDetailViewModel = viewModel(
        key = "league_$leagueCode",
        factory = LeagueDetailViewModel.factory(context, leagueCode)
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val league = FootballCatalog.findLeague(leagueCode)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSeason by remember { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = if (isArabic) league?.nameAr ?: leagueCode else league?.nameEn ?: leagueCode,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = onToggleFollow, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (isFollowed) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = strings.follow,
                        tint = if (isFollowed) AmberGold else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        // Season Selector
        val seasons = listOf(
            null to (if (isArabic) "الموسم الحالي" else "Current Season"),
            2024 to "2024/25",
            2023 to "2023/24"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(seasons) { (year, label) ->
                FilterChip(
                    selected = selectedSeason == year,
                    onClick = {
                        selectedSeason = year
                        vm.load(year)
                    },
                    label = { Text(label) }
                )
            }
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf(
                strings.standingsPreview,
                strings.fixtures,
                strings.topScorers,
                strings.clubs,
                strings.news
            ).forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (val s = state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldPitch)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(s.message) }
            }
            is UiState.Success -> {
                val bundle = s.data
                when (selectedTab) {
                    0 -> {
                        if (bundle.standings.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                                        Text("#", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(26.dp))
                                        Text(strings.clubs, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                        Text("P", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                                        Text("W", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                                        Text("GD", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp))
                                        Text("Pts", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                items(bundle.standings, key = { "${it.rank}_${it.teamId}" }) { row ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.clickable { onClubClick(leagueCode, row.teamId) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${row.rank}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (row.rank <= 4) EmeraldPitch else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.width(26.dp)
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
                                            Text("${row.played}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(28.dp))
                                            Text("${row.won}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(28.dp))
                                            Text("${row.goalDifference}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(34.dp))
                                            Text("${row.points}", style = MaterialTheme.typography.titleSmall, color = EmeraldPitch)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (bundle.fixturesAndResults.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(bundle.fixturesAndResults, key = { it.id }) { m ->
                                    MatchCard(
                                        match = m,
                                        isSaved = savedMatchIds.contains(m.id),
                                        onToggleSave = { onToggleSaveMatch(m.id) },
                                        onClick = { onMatchClick(m.leagueCode, m.id) },
                                        onClubClick = onClubClick
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        if (bundle.topScorers.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(bundle.topScorers, key = { it.playerId }) { p ->
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                TeamCrest(p.photoUrl ?: p.teamLogo, p.playerName, size = 38.dp)
                                                Column {
                                                    Text(p.playerName, style = MaterialTheme.typography.titleSmall)
                                                    Text(p.teamName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Text("${p.goals} ${strings.goals}", style = MaterialTheme.typography.titleMedium, color = EmeraldPitch)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        if (bundle.teams.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(bundle.teams, key = { it.id }) { club ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.clickable { onClubClick(leagueCode, club.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            TeamCrest(club.logoUrl, club.name, size = 38.dp)
                                            Text(club.name, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    4 -> {
                        if (bundle.news.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(bundle.news, key = { it.id }) { art ->
                                    NewsHeadlineCard(art, onClick = { onNewsClick(art) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubDetailScreen(
    leagueCode: String,
    teamId: String,
    isFavoriteTeam: Boolean,
    savedMatchIds: List<String>,
    onSetFavoriteTeam: (teamId: String, teamName: String, leagueCode: String) -> Unit,
    onToggleSaveMatch: (String) -> Unit,
    onBack: () -> Unit,
    onMatchClick: (String, String) -> Unit,
    onPlayerClick: (PlayerProfileData) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit
) {
    val context = LocalContext.current
    val vm: ClubDetailViewModel = viewModel(
        key = "club_${leagueCode}_$teamId",
        factory = ClubDetailViewModel.factory(context, leagueCode, teamId)
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.clubs) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        when (val s = state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldPitch)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(s.message) }
            }
            is UiState.Success -> {
                val club = s.data
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TeamCrest(club.logoUrl, club.name, size = 58.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(club.name, style = MaterialTheme.typography.headlineMedium)
                                val meta = listOfNotNull(club.country, club.standingSummary).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = EmeraldPitch)
                                }
                            }
                        }
                        if (!club.stadium.isNullOrBlank() || !club.coach.isNullOrBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                club.stadium?.let {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.Stadium, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                club.coach?.let {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${strings.coachLabel}: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { onSetFavoriteTeam(club.id, club.name, club.leagueCode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFavoriteTeam) MaterialTheme.colorScheme.surfaceContainerHigh else EmeraldPitch,
                                contentColor = if (isFavoriteTeam) EmeraldPitch else PitchObsidian
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isFavoriteTeam) strings.favoriteTeamLabel else strings.setFavoriteTeam)
                        }
                    }
                }

                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    listOf(strings.squad, strings.fixtures, strings.results, strings.news).forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        if (club.squad.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(club.squad, key = { it.id }) { player ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.clickable { onPlayerClick(player) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                TeamCrest(player.photoUrl, player.name, size = 38.dp)
                                                Column {
                                                    Text(player.name, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        listOfNotNull(player.position, player.nationality).joinToString(" • "),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (!player.jerseyNumber.isNullOrBlank()) {
                                                Text("#${player.jerseyNumber}", style = MaterialTheme.typography.titleMedium, color = EmeraldPitch)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (club.upcomingMatches.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(club.upcomingMatches, key = { it.id }) { m ->
                                    MatchCard(m, savedMatchIds.contains(m.id), { onToggleSaveMatch(m.id) }, { onMatchClick(m.leagueCode, m.id) }, { _, _ -> })
                                }
                            }
                        }
                    }
                    2 -> {
                        if (club.recentResults.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(club.recentResults, key = { it.id }) { m ->
                                    MatchCard(m, savedMatchIds.contains(m.id), { onToggleSaveMatch(m.id) }, { onMatchClick(m.leagueCode, m.id) }, { _, _ -> })
                                }
                            }
                        }
                    }
                    3 -> {
                        if (club.clubNews.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(club.clubNews, key = { it.id }) { art ->
                                    NewsHeadlineCard(art, onClick = { onNewsClick(art) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDetailScreen(
    player: PlayerProfileData,
    isFavoritePlayer: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(player.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (isFavoritePlayer) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = strings.favorites,
                        tint = if (isFavoritePlayer) EmeraldPitch else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TeamCrest(player.photoUrl ?: player.clubLogo, player.name, size = 72.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(player.name, style = MaterialTheme.typography.headlineMedium)
                            Text(player.clubName, style = MaterialTheme.typography.titleSmall, color = EmeraldPitch)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${strings.shirtNumber}: ${player.jerseyNumber ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                Text("${strings.position}: ${player.position ?: "-"}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${strings.age}: ${player.age ?: strings.dataUnavailable}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${strings.nationality}: ${player.nationality ?: strings.dataUnavailable}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                Text(strings.seasonStats, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatLineCard(strings.goals, player.goals?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.assists, player.assists?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.appearances, player.appearances?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.minutesPlayed, player.minutesPlayed?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.yellowCards, player.yellowCards?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.redCards, player.redCards?.toString() ?: strings.dataUnavailable)
                    StatLineCard(strings.rating, player.rating ?: strings.dataUnavailable)
                }
            }

            item {
                OutlinedButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isFavoritePlayer) strings.following else strings.follow)
                }
            }
        }
    }
}

@Composable
private fun StatLineCard(label: String, value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, color = EmeraldPitch, fontWeight = FontWeight.Bold)
        }
    }
}
