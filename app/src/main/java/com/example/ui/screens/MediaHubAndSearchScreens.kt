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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.model.EditorialNewsArticle
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.FootballVideo
import com.example.model.TransferItem
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.TeamCrest
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.strings
import com.example.viewmodel.SearchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaHubScreen(
    initialTab: Int,
    espnNews: List<FootballNewsArticle>,
    editorialNews: List<EditorialNewsArticle>,
    transfers: List<TransferItem>,
    videos: List<FootballVideo>,
    isArabic: Boolean,
    onNewsClick: (FootballNewsArticle) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var newsCategory by remember { mutableStateOf("ALL") }
    var transferFilter by remember { mutableStateOf("ALL") }
    var videoCategory by remember { mutableStateOf("ALL") }

    val mergedNews = remember(editorialNews, espnNews) {
        val adminArticles = editorialNews.map {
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
        (adminArticles + espnNews).distinctBy { it.title }
    }

    val filteredNews = remember(mergedNews, newsCategory) {
        when (newsCategory) {
            "ALL" -> mergedNews
            "BREAKING" -> mergedNews.filter { it.breakingNews }
            else -> mergedNews.filter {
                it.leagueCode.equals(newsCategory, ignoreCase = true) ||
                    it.category.equals(newsCategory, ignoreCase = true)
            }
        }
    }

    val filteredTransfers = remember(transfers, transferFilter) {
        if (transferFilter == "ALL") transfers
        else transfers.filter { it.status == transferFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf(strings.newsTab, strings.transfersTab, strings.videosTab).forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("media_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                val cats = listOf(
                    "ALL" to strings.all,
                    "BREAKING" to strings.breakingNews,
                    "eng.1" to (if (isArabic) "الإنجليزي" else "Premier League"),
                    "esp.1" to (if (isArabic) "الإسباني" else "La Liga"),
                    "ita.1" to (if (isArabic) "الإيطالي" else "Serie A"),
                    "ger.1" to (if (isArabic) "الألماني" else "Bundesliga"),
                    "fra.1" to (if (isArabic) "الفرنسي" else "Ligue 1"),
                    "egy.1" to (if (isArabic) "المصري" else "Egyptian PL"),
                    "uefa.champions" to (if (isArabic) "أبطال أوروبا" else "UCL"),
                    "TRANSFERS" to strings.transfersTab
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cats) { (code, label) ->
                        FilterChip(
                            selected = newsCategory == code,
                            onClick = { newsCategory = code },
                            label = { Text(label) }
                        )
                    }
                }
                if (filteredNews.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredNews, key = { it.id }) { art ->
                            NewsHeadlineCard(article = art, onClick = { onNewsClick(art) })
                        }
                    }
                }
            }

            1 -> {
                val statuses = listOf(
                    "ALL" to strings.all,
                    "OFFICIAL" to strings.officialBadge,
                    "POTENTIAL" to strings.potentialBadge,
                    "RUMOR" to strings.rumorBadge
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(statuses) { (code, label) ->
                        FilterChip(
                            selected = transferFilter == code,
                            onClick = { transferFilter = code },
                            label = { Text(label) }
                        )
                    }
                }
                if (filteredTransfers.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateBox(
                            if (isArabic) "لا توجد انتقالات منشورة بعد. يمكن للمشرفين نشر الصفقات الرسمية والشائعات من لوحة الإدارة."
                            else "No transfer updates published yet. Admins can publish Official deals & Rumors from Admin Dashboard."
                        )
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredTransfers, key = { it.id }) { tr ->
                            TransferDetailCard(tr)
                        }
                    }
                }
            }

            2 -> {
                val vCats = listOf(
                    "ALL" to strings.all,
                    "Match Highlights" to (if (isArabic) "ملخصات المباريات" else "Match Highlights"),
                    "Highlights & Clips" to (if (isArabic) "أهداف ولقطات" else "Goals & Clips")
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vCats) { (key, label) ->
                        FilterChip(
                            selected = videoCategory == key,
                            onClick = { videoCategory = key },
                            label = { Text(label) }
                        )
                    }
                }
                val visibleVideos = videos.filter { videoCategory == "ALL" || it.category == videoCategory }
                if (visibleVideos.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(visibleVideos, key = { it.id }) { vid ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(vid.videoUrl) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!vid.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = vid.thumbnailUrl,
                                            contentDescription = vid.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(96.dp, 64.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(vid.competition, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                        Text(vid.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = strings.watchOfficialVideo, tint = EmeraldPitch)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferDetailCard(tr: TransferItem) {
    val badgeColor = when (tr.status) {
        "OFFICIAL" -> EmeraldPitch
        "POTENTIAL" -> ElectricBlue
        else -> AmberGold
    }
    val badgeText = when (tr.status) {
        "OFFICIAL" -> strings.officialBadge
        "POTENTIAL" -> strings.potentialBadge
        else -> strings.rumorBadge
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(tr.playerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = badgeColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr.fromClub, style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = EmeraldPitch)
                Text(tr.toClub, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr.fee, style = MaterialTheme.typography.labelLarge, color = EmeraldPitch)
                if (!tr.contractInfo.isNullOrBlank()) {
                    Text(tr.contractInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!tr.notes.isNullOrBlank()) {
                Text(tr.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsDetailScreen(
    article: FootballNewsArticle,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onReport: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(article.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = { onReport(article.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Flag, contentDescription = strings.reportIssue)
                }
            }
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!article.imageUrl.isNullOrBlank()) {
                item {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (article.breakingNews) {
                        Surface(color = LiveCrimson, shape = RoundedCornerShape(6.dp)) {
                            Text(strings.breakingNews, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onError, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    Text("${article.sourceName} • ${article.publishedAt.take(10)}", style = MaterialTheme.typography.labelMedium, color = EmeraldPitch)
                }
            }
            item {
                Text(article.title, style = MaterialTheme.typography.headlineMedium)
            }
            item {
                Text(article.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!article.sourceUrl.isNullOrBlank()) {
                item {
                    Button(
                        onClick = { onOpenUrl(article.sourceUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.readOriginalSource)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    cachedMatches: List<FootballMatch>,
    cachedNews: List<FootballNewsArticle>,
    isArabic: Boolean,
    onBack: () -> Unit,
    onMatchClick: (String, String) -> Unit,
    onLeagueClick: (String) -> Unit,
    onClubClick: (String, String) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit
) {
    val context = LocalContext.current
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.factory(context))
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        OutlinedTextField(
            value = query,
            onValueChange = { vm.onQueryChanged(it, cachedMatches, cachedNews) },
            placeholder = { Text(strings.searchHint) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("global_search_input")
        )

        if (isSearching) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPitch)
            }
        }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (results.leagues.isNotEmpty()) {
                item { Text(strings.leagues, style = MaterialTheme.typography.titleMedium, color = EmeraldPitch) }
                items(results.leagues, key = { it.code }) { lg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().clickable { onLeagueClick(lg.code) }
                    ) {
                        Text(
                            text = if (isArabic) lg.nameAr else lg.nameEn,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (results.clubs.isNotEmpty()) {
                item { Text(strings.clubs, style = MaterialTheme.typography.titleMedium, color = EmeraldPitch) }
                items(results.clubs, key = { "${it.leagueCode}_${it.id}" }) { club ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().clickable { onClubClick(club.leagueCode, club.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TeamCrest(club.logoUrl, club.name, size = 32.dp)
                            Text(club.name, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            if (results.matches.isNotEmpty()) {
                item { Text(strings.matches, style = MaterialTheme.typography.titleMedium, color = EmeraldPitch) }
                items(results.matches, key = { it.id }) { m ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().clickable { onMatchClick(m.leagueCode, m.id) }
                    ) {
                        Text(
                            text = "${m.homeTeam.shortName} vs ${m.awayTeam.shortName} (${m.leagueName})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (results.news.isNotEmpty()) {
                item { Text(strings.news, style = MaterialTheme.typography.titleMedium, color = EmeraldPitch) }
                items(results.news, key = { it.id }) { art ->
                    NewsHeadlineCard(art, onClick = { onNewsClick(art) })
                }
            }
        }
    }
}
