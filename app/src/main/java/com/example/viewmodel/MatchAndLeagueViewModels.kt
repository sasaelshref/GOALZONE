package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.FootballRepository
import com.example.model.ClubDetailData
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.MatchDetailData
import com.example.model.PlayerLeader
import com.example.model.SearchResultsBundle
import com.example.model.StandingRow
import com.example.model.TeamSummary
import com.example.model.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MatchDetailViewModel(
    private val footballRepo: FootballRepository,
    private val leagueCode: String,
    private val matchId: String
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<MatchDetailData>>(UiState.Loading)
    val state: StateFlow<UiState<MatchDetailData>> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = UiState.Loading
            val detail = footballRepo.getMatchDetail(leagueCode, matchId)
            _state.value = if (detail != null) {
                UiState.Success(detail)
            } else {
                UiState.Error("Unable to load live match summary.")
            }
        }
    }

    companion object {
        fun factory(context: Context, leagueCode: String, matchId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MatchDetailViewModel(FootballRepository(context.applicationContext), leagueCode, matchId)
                }
            }
    }
}

data class LeagueDetailBundle(
    val standings: List<StandingRow>,
    val fixturesAndResults: List<FootballMatch>,
    val topScorers: List<PlayerLeader>,
    val teams: List<TeamSummary>,
    val news: List<FootballNewsArticle>,
    val seasonYear: Int?
)

class LeagueDetailViewModel(
    private val footballRepo: FootballRepository,
    private val leagueCode: String
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<LeagueDetailBundle>>(UiState.Loading)
    val state: StateFlow<UiState<LeagueDetailBundle>> = _state.asStateFlow()

    init {
        load(seasonYear = null)
    }

    fun load(seasonYear: Int? = null) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            val standings = footballRepo.getStandings(leagueCode, seasonYear).data
            val matches = footballRepo.getMatchesForDate(listOf(leagueCode)).data
            val scorers = footballRepo.getLeagueTopScorers(leagueCode)
            val teams = footballRepo.getLeagueTeams(leagueCode)
            val news = footballRepo.getNews(leagueCode).data
            _state.value = UiState.Success(
                LeagueDetailBundle(
                    standings = standings,
                    fixturesAndResults = matches,
                    topScorers = scorers,
                    teams = teams,
                    news = news,
                    seasonYear = seasonYear
                )
            )
        }
    }

    companion object {
        fun factory(context: Context, leagueCode: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    LeagueDetailViewModel(FootballRepository(context.applicationContext), leagueCode)
                }
            }
    }
}

class ClubDetailViewModel(
    private val footballRepo: FootballRepository,
    private val leagueCode: String,
    private val teamId: String
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<ClubDetailData>>(UiState.Loading)
    val state: StateFlow<UiState<ClubDetailData>> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = UiState.Loading
            val club = footballRepo.getClubDetail(leagueCode, teamId)
            _state.value = if (club != null) UiState.Success(club) else UiState.Error("Club profile unavailable.")
        }
    }

    companion object {
        fun factory(context: Context, leagueCode: String, teamId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ClubDetailViewModel(FootballRepository(context.applicationContext), leagueCode, teamId)
                }
            }
    }
}

class SearchViewModel(
    private val footballRepo: FootballRepository
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow(SearchResultsBundle())
    val results: StateFlow<SearchResultsBundle> = _results.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChanged(
        newQuery: String,
        cachedMatches: List<FootballMatch>,
        cachedNews: List<FootballNewsArticle>
    ) {
        _query.value = newQuery
        searchJob?.cancel()
        if (newQuery.isBlank()) {
            _results.value = SearchResultsBundle()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            delay(320L)
            _results.value = footballRepo.searchAll(newQuery, cachedMatches, cachedNews)
            _isSearching.value = false
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    SearchViewModel(FootballRepository(context.applicationContext))
                }
            }
    }
}
