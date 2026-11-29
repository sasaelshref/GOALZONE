package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.FootballCatalog
import com.example.model.MatchStatus
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.LastUpdatedBar
import com.example.ui.components.MatchCard
import com.example.ui.components.PulsingLivePill
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.strings
import com.example.viewmodel.SportsFeedState

@Composable
fun LiveMatchesScreen(
    sportsState: SportsFeedState,
    userProfile: UserProfile?,
    isArabic: Boolean,
    onRefresh: () -> Unit,
    onSelectDateOffset: (Int) -> Unit,
    onToggleSaveMatch: (String) -> Unit,
    onMatchClick: (leagueCode: String, matchId: String) -> Unit,
    onClubClick: (leagueCode: String, teamId: String) -> Unit
) {
    var statusFilter by remember { mutableIntStateOf(0) } // 0 All, 1 Live, 2 Upcoming, 3 Finished, 4 Saved
    var leagueFilter by remember { mutableStateOf("ALL") }
    var dateOffset by remember { mutableIntStateOf(0) }

    val filtered = remember(sportsState.matches, statusFilter, leagueFilter, userProfile?.savedMatchIds) {
        sportsState.matches.filter { m ->
            val passLeague = leagueFilter == "ALL" || m.leagueCode == leagueFilter
            val passStatus = when (statusFilter) {
                1 -> m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
                2 -> m.status == MatchStatus.UPCOMING
                3 -> m.status == MatchStatus.FINISHED
                4 -> userProfile?.savedMatchIds?.contains(m.id) == true
                else -> true
            }
            passLeague && passStatus
        }
    }

    val liveCount = remember(sportsState.matches) {
        sportsState.matches.count { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.live,
                    style = MaterialTheme.typography.headlineLarge
                )
                PulsingLivePill(clockText = "$liveCount ${strings.live}")
            }

            Spacer(modifier = Modifier.height(8.dp))

            LastUpdatedBar(
                lastUpdatedEpochMs = sportsState.lastUpdatedEpochMs,
                fromOfflineCache = sportsState.fromOfflineCache,
                isRefreshing = sportsState.isRefreshing,
                onRefresh = onRefresh
            )

            // Date selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    -1 to (if (isArabic) "أمس" else "Yesterday"),
                    0 to (if (isArabic) "اليوم" else "Today"),
                    1 to (if (isArabic) "غداً" else "Tomorrow")
                ).forEach { (offset, label) ->
                    FilterChip(
                        selected = dateOffset == offset,
                        onClick = {
                            dateOffset = offset
                            onSelectDateOffset(offset)
                        },
                        label = { Text(label) }
                    )
                }
            }

            // Status filter
            val tabs = listOf(
                0 to strings.all,
                1 to strings.liveNow,
                2 to strings.upcoming,
                3 to strings.finished,
                4 to strings.saved
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { (idx, label) ->
                    FilterChip(
                        selected = statusFilter == idx,
                        onClick = { statusFilter = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPitch.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPitch
                        )
                    )
                }
            }

            // League filter
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = leagueFilter == "ALL",
                        onClick = { leagueFilter = "ALL" },
                        label = { Text(strings.all) }
                    )
                }
                items(FootballCatalog.homeFeaturedLeagueCodes) { code ->
                    val lg = FootballCatalog.findLeague(code)
                    FilterChip(
                        selected = leagueFilter == code,
                        onClick = { leagueFilter = code },
                        label = { Text(if (isArabic) lg?.nameAr ?: code else lg?.nameEn ?: code) }
                    )
                }
            }
        }

        if (sportsState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPitch)
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateBox(message = strings.noDataYet)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { match ->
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
    }
}
