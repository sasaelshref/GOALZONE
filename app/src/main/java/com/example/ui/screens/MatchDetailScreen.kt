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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Square
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.FootballNewsArticle
import com.example.model.LineupPlayer
import com.example.model.MatchDetailData
import com.example.model.MatchEventType
import com.example.model.MatchStatus
import com.example.model.StatPair
import com.example.model.TeamLineup
import com.example.model.UiState
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.PulsingLivePill
import com.example.ui.components.TeamCrest
import com.example.ui.components.formatMatchKickoff
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.strings
import com.example.viewmodel.MatchDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    leagueCode: String,
    matchId: String,
    isSaved: Boolean,
    isArabic: Boolean,
    onToggleSave: () -> Unit,
    onBack: () -> Unit,
    onClubClick: (leagueCode: String, teamId: String) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit,
    onReportMatch: (String) -> Unit
) {
    val context = LocalContext.current
    val vm: MatchDetailViewModel = viewModel(
        key = "${leagueCode}_$matchId",
        factory = MatchDetailViewModel.factory(context, leagueCode, matchId)
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var comparePlayerA by remember { mutableStateOf<LineupPlayer?>(null) }
    var comparePlayerB by remember { mutableStateOf<LineupPlayer?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.matches, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = onToggleSave, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = strings.saved,
                        tint = if (isSaved) EmeraldPitch else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { onReportMatch(matchId) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Flag, contentDescription = strings.reportIssue)
                }
                IconButton(onClick = { vm.load() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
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
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyStateBox(message = s.message)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.load() }) { Text(strings.retry) }
                }
            }
            is UiState.Success -> {
                val detail = s.data
                val m = detail.match
                Column(modifier = Modifier.fillMaxSize()) {
                    // Hero Scoreboard Header
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(EmeraldPitch.copy(alpha = 0.08f), MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                )
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = m.leagueName,
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldPitch
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onClubClick(m.leagueCode, m.homeTeam.id) }
                                ) {
                                    TeamCrest(m.homeTeam.logoUrl, m.homeTeam.name, size = 54.dp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = m.homeTeam.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    if (m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME) {
                                        PulsingLivePill(clockText = m.displayClock)
                                    } else {
                                        Text(
                                            text = if (m.status == MatchStatus.UPCOMING) {
                                                formatMatchKickoff(m.startTimeEpochMs, m.statusDetail)
                                            } else m.statusDetail.ifBlank { "FT" },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (m.homeTeam.score != null && m.awayTeam.score != null) {
                                            "${m.homeTeam.score} : ${m.awayTeam.score}"
                                        } else "VS",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onClubClick(m.leagueCode, m.awayTeam.id) }
                                ) {
                                    TeamCrest(m.awayTeam.logoUrl, m.awayTeam.name, size = 54.dp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = m.awayTeam.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Stadium, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = listOfNotNull(m.venueName, detail.referee).joinToString(" • ").ifBlank { m.startTimeIso.take(16) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!detail.manOfTheMatch.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Surface(color = AmberGold.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                                        Text("${strings.motmLabel}: ${detail.manOfTheMatch}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                                    }
                                }
                            }
                        }
                    }

                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        listOf(
                            strings.events,
                            strings.stats,
                            strings.lineupsAndPredictions,
                            strings.h2hAndTable
                        ).forEachIndexed { idx, label ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("match_tab_$idx")
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> MatchEventsTab(detail)
                        1 -> MatchStatsTab(detail)
                        2 -> MatchLineupsTab(
                            detail = detail,
                            comparePlayerA = comparePlayerA,
                            comparePlayerB = comparePlayerB,
                            onSelectCompare = { p ->
                                if (comparePlayerA == null || (comparePlayerA != null && comparePlayerB != null)) {
                                    comparePlayerA = p
                                    comparePlayerB = null
                                } else {
                                    comparePlayerB = p
                                }
                            },
                            isArabic = isArabic
                        )
                        3 -> MatchH2HAndTableTab(detail, onClubClick, onNewsClick)
                    }
                }
            }
        }
    }

    if (comparePlayerA != null && comparePlayerB != null) {
        val a = comparePlayerA!!
        val b = comparePlayerB!!
        AlertDialog(
            onDismissRequest = {
                comparePlayerA = null
                comparePlayerB = null
            },
            title = { Text(strings.comparePlayers) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(a.name, style = MaterialTheme.typography.titleSmall, color = EmeraldPitch, modifier = Modifier.weight(1f))
                        Text(b.name, style = MaterialTheme.typography.titleSmall, color = ElectricBlue, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                    CompareRow(strings.position, a.position.ifBlank { "-" }, b.position.ifBlank { "-" })
                    CompareRow(strings.shirtNumber, a.jersey.ifBlank { "-" }, b.jersey.ifBlank { "-" })
                    CompareRow(strings.goals, a.goals.toString(), b.goals.toString())
                    CompareRow(strings.assists, a.assists.toString(), b.assists.toString())
                    CompareRow(strings.rating, a.rating ?: strings.dataUnavailable, b.rating ?: strings.dataUnavailable)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    comparePlayerA = null
                    comparePlayerB = null
                }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun CompareRow(label: String, valA: String, valB: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(valA, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valB, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MatchEventsTab(detail: MatchDetailData) {
    if (detail.events.isEmpty()) {
        Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(detail.events, key = { it.id }) { ev ->
            val icon = when (ev.type) {
                MatchEventType.GOAL, MatchEventType.PENALTY_GOAL, MatchEventType.OWN_GOAL -> Icons.Filled.SportsSoccer
                MatchEventType.YELLOW_CARD, MatchEventType.RED_CARD -> Icons.Filled.Square
                MatchEventType.SUBSTITUTION -> Icons.Filled.SwapHoriz
                else -> Icons.Filled.SportsSoccer
            }
            val iconTint = when (ev.type) {
                MatchEventType.GOAL, MatchEventType.PENALTY_GOAL -> EmeraldPitch
                MatchEventType.OWN_GOAL, MatchEventType.RED_CARD -> LiveCrimson
                MatchEventType.YELLOW_CARD -> AmberGold
                MatchEventType.SUBSTITUTION -> ElectricBlue
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(color = iconTint.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = ev.minute.ifBlank { "•" },
                            style = MaterialTheme.typography.labelLarge,
                            color = iconTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.playerName, style = MaterialTheme.typography.titleSmall)
                        if (!ev.assistPlayerName.isNullOrBlank()) {
                            Text("Assist: ${ev.assistPlayerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (ev.detail.isNotBlank() && ev.detail != ev.playerName) {
                            Text(ev.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(ev.teamName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MatchStatsTab(detail: MatchDetailData) {
    if (detail.stats.isEmpty()) {
        Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(detail.stats, key = { it.labelKey }) { stat ->
            StatBarRow(stat = stat, label = mapStatLabel(stat.labelKey))
        }
        item {
            Text(
                text = strings.firstSecondHalfNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun mapStatLabel(key: String): String = when (key) {
    "possession" -> strings.possession
    "shots" -> strings.shots
    "shotsOnTarget" -> strings.shotsOnTarget
    "corners" -> strings.corners
    "fouls" -> strings.fouls
    "offsides" -> strings.offsides
    "yellowCards" -> strings.yellowCards
    "redCards" -> strings.redCards
    else -> key
}

@Composable
private fun StatBarRow(stat: StatPair, label: String) {
    val total = (stat.homeNumeric + stat.awayNumeric).takeIf { it > 0f } ?: 1f
    val homeFrac = (stat.homeNumeric / total).coerceIn(0.05f, 0.95f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stat.homeValue, style = MaterialTheme.typography.titleSmall, color = EmeraldPitch)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stat.awayValue, style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(homeFrac)
                    .background(EmeraldPitch)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f - homeFrac)
                    .background(ElectricBlue)
            )
        }
    }
}

@Composable
private fun MatchLineupsTab(
    detail: MatchDetailData,
    comparePlayerA: LineupPlayer?,
    comparePlayerB: LineupPlayer?,
    onSelectCompare: (LineupPlayer) -> Unit,
    isArabic: Boolean
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (detail.homeWinProb != null && detail.awayWinProb != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.winProbability, style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${detail.match.homeTeam.shortName} ${detail.homeWinProb}%", style = MaterialTheme.typography.labelLarge, color = EmeraldPitch)
                            Text("${strings.draw} ${detail.drawProb ?: 0}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${detail.match.awayTeam.shortName} ${detail.awayWinProb}%", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "اضغط على أي لاعبين للمقارنة المباشرة بينهما"
                else "Tap any two players to compare them side by side",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (detail.homeLineup == null && detail.awayLineup == null) {
            item { EmptyStateBox(strings.noDataYet) }
        } else {
            detail.homeLineup?.let { lineup ->
                item { LineupBlock(lineup, EmeraldPitch, comparePlayerA, comparePlayerB, onSelectCompare) }
            }
            detail.awayLineup?.let { lineup ->
                item { LineupBlock(lineup, ElectricBlue, comparePlayerA, comparePlayerB, onSelectCompare) }
            }
        }
    }
}

@Composable
private fun LineupBlock(
    lineup: TeamLineup,
    accent: androidx.compose.ui.graphics.Color,
    compareA: LineupPlayer?,
    compareB: LineupPlayer?,
    onSelectCompare: (LineupPlayer) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(lineup.teamName, style = MaterialTheme.typography.titleMedium, color = accent)
                if (!lineup.formation.isNullOrBlank()) {
                    Text("${strings.formationLabel}: ${lineup.formation}", style = MaterialTheme.typography.labelMedium, color = accent)
                }
            }
            Text(strings.startingXi, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            lineup.starters.forEach { p ->
                LineupPlayerRow(p, isSelected = compareA?.id == p.id || compareB?.id == p.id, onClick = { onSelectCompare(p) })
            }
            if (lineup.substitutes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(strings.substitutes, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                lineup.substitutes.forEach { p ->
                    LineupPlayerRow(p, isSelected = compareA?.id == p.id || compareB?.id == p.id, onClick = { onSelectCompare(p) })
                }
            }
        }
    }
}

@Composable
private fun LineupPlayerRow(player: LineupPlayer, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) EmeraldPitch.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = player.jersey.ifBlank { "-" },
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldPitch,
                modifier = Modifier.width(24.dp)
            )
            Text(player.name, style = MaterialTheme.typography.bodyMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (player.position.isNotBlank()) {
                Text(player.position, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = strings.comparePlayers, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MatchH2HAndTableTab(
    detail: MatchDetailData,
    onClubClick: (leagueCode: String, teamId: String) -> Unit,
    onNewsClick: (FootballNewsArticle) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (detail.h2hMatches.isNotEmpty()) {
            item { Text(strings.headToHead, style = MaterialTheme.typography.titleLarge) }
            items(detail.h2hMatches, key = { it.id }) { h2h ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${h2h.homeName} vs ${h2h.awayName}", style = MaterialTheme.typography.titleSmall)
                            Text("${h2h.leagueName} • ${h2h.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${h2h.homeScore} - ${h2h.awayScore}", style = MaterialTheme.typography.titleMedium, color = EmeraldPitch)
                    }
                }
            }
        }

        if (detail.standings.isNotEmpty()) {
            item { Text(strings.standingsPreview, style = MaterialTheme.typography.titleLarge) }
            items(detail.standings, key = { "${it.rank}_${it.teamId}" }) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClubClick(detail.match.leagueCode, row.teamId) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${row.rank}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
                    TeamCrest(row.teamLogo, row.teamName, size = 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(row.teamName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${row.played}P", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(34.dp))
                    Text("${row.goalDifference}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(34.dp))
                    Text("${row.points}", style = MaterialTheme.typography.labelLarge, color = EmeraldPitch)
                }
            }
        }

        if (detail.relatedNews.isNotEmpty()) {
            item { Text(strings.news, style = MaterialTheme.typography.titleLarge) }
            items(detail.relatedNews, key = { it.id }) { art ->
                NewsHeadlineCard(article = art, onClick = { onNewsClick(art) })
            }
        }

        if (detail.h2hMatches.isEmpty() && detail.standings.isEmpty() && detail.relatedNews.isEmpty()) {
            item { EmptyStateBox(strings.noDataYet) }
        }
    }
}
