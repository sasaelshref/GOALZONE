package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.HomeSectionPrefs
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.FootballCatalog
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.FootballRepository
import com.example.model.EditorialNewsArticle
import com.example.model.FootballMatch
import com.example.model.FootballNewsArticle
import com.example.model.FootballVideo
import com.example.model.MatchStatus
import com.example.model.PlayerLeader
import com.example.model.SponsorAd
import com.example.model.StandingRow
import com.example.model.SubscriptionRequest
import com.example.model.TransferItem
import com.example.model.UiState
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.notifications.MatchNotificationHelper
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SportsFeedState(
    val matches: List<FootballMatch> = emptyList(),
    val news: List<FootballNewsArticle> = emptyList(),
    val previewStandings: List<StandingRow> = emptyList(),
    val previewLeagueCode: String = "eng.1",
    val topScorers: List<PlayerLeader> = emptyList(),
    val videos: List<FootballVideo> = emptyList(),
    val selectedDateKey: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val fromOfflineCache: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val errorMessage: String? = null
)

class GoalZoneMainViewModel(
    private val appContext: Context,
    private val footballRepo: FootballRepository,
    private val firestoreRepo: FirestoreRepository,
    private val prefsStore: UserPreferencesStore,
    val currentUserId: String
) : ViewModel() {

    private val _sportsState = MutableStateFlow(
        SportsFeedState(selectedDateKey = footballRepo.todayDateKey())
    )
    val sportsState: StateFlow<SportsFeedState> = _sportsState.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    private var previousScores: Map<String, Pair<Int?, Int?>> = emptyMap()

    val userProfileState: StateFlow<UiState<UserProfile?>> = firestoreRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Profile stream error", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isAdmin: StateFlow<Boolean> = firestoreRepo.observeIsAdmin(currentUserId)
        .catch { e ->
            if (e is CancellationException) throw e
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val notifications: StateFlow<List<UserNotification>> = firestoreRepo.observeNotifications(currentUserId)
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val editorialNews: StateFlow<List<EditorialNewsArticle>> = firestoreRepo.observePublishedNews()
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transfers: StateFlow<List<TransferItem>> = firestoreRepo.observePublishedTransfers()
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sponsorAds: StateFlow<List<SponsorAd>> = firestoreRepo.observeActiveSponsorAds()
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mySubRequests: StateFlow<List<SubscriptionRequest>> = firestoreRepo.observeMySubscriptionRequests(currentUserId)
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val homeSectionPrefs: StateFlow<HomeSectionPrefs> = prefsStore.homeSectionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), HomeSectionPrefs())

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile()
        }
        loadAllFeeds(showLoading = true)
        startLivePolling()
    }

    private fun startLivePolling() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val today = footballRepo.todayDateKey()
                if (_sportsState.value.selectedDateKey == today) {
                    refreshMatchesOnly(today)
                }
            }
        }
    }

    fun selectMatchDateOffset(offsetDays: Int) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)
        _sportsState.value = _sportsState.value.copy(selectedDateKey = dateKey)
        viewModelScope.launch {
            refreshMatchesOnly(dateKey, showLoading = true)
        }
    }

    fun selectStandingsPreviewLeague(leagueCode: String) {
        _sportsState.value = _sportsState.value.copy(previewLeagueCode = leagueCode)
        viewModelScope.launch {
            val standings = footballRepo.getStandings(leagueCode)
            val scorers = footballRepo.getLeagueTopScorers(leagueCode)
            _sportsState.value = _sportsState.value.copy(
                previewStandings = standings.data.take(6),
                topScorers = scorers.take(8)
            )
        }
    }

    fun loadAllFeeds(showLoading: Boolean = false) {
        viewModelScope.launch {
            val current = _sportsState.value
            _sportsState.value = current.copy(
                isLoading = showLoading && current.matches.isEmpty(),
                isRefreshing = !showLoading,
                errorMessage = null
            )
            val dateKey = current.selectedDateKey.ifBlank { footballRepo.todayDateKey() }
            val matchesRes = footballRepo.getMatchesForDate(
                leagueCodes = FootballCatalog.homeFeaturedLeagueCodes,
                dateKey = dateKey
            )
            val newsRes = footballRepo.getNews("all")
            val standingsRes = footballRepo.getStandings(current.previewLeagueCode)
            val scorers = footballRepo.getLeagueTopScorers(current.previewLeagueCode)
            val videos = footballRepo.getVideos()

            checkAndDispatchGoalAlerts(matchesRes.data)

            _sportsState.value = _sportsState.value.copy(
                matches = matchesRes.data,
                news = newsRes.data,
                previewStandings = standingsRes.data.take(6),
                topScorers = scorers.take(8),
                videos = videos,
                isLoading = false,
                isRefreshing = false,
                fromOfflineCache = matchesRes.fromCacheOffline || newsRes.fromCacheOffline,
                lastUpdatedEpochMs = matchesRes.lastUpdatedEpochMs
            )
        }
    }

    private suspend fun refreshMatchesOnly(dateKey: String, showLoading: Boolean = false) {
        if (showLoading) {
            _sportsState.value = _sportsState.value.copy(isLoading = true)
        }
        val matchesRes = footballRepo.getMatchesForDate(
            leagueCodes = FootballCatalog.homeFeaturedLeagueCodes,
            dateKey = dateKey
        )
        if (dateKey == footballRepo.todayDateKey()) {
            checkAndDispatchGoalAlerts(matchesRes.data)
        }
        _sportsState.value = _sportsState.value.copy(
            matches = matchesRes.data,
            isLoading = false,
            isRefreshing = false,
            fromOfflineCache = matchesRes.fromCacheOffline,
            lastUpdatedEpochMs = matchesRes.lastUpdatedEpochMs
        )
    }

    private suspend fun checkAndDispatchGoalAlerts(newMatches: List<FootballMatch>) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val favTeamId = profile?.favoriteTeamId
        val savedIds = profile?.savedMatchIds.orEmpty().toSet()

        if (previousScores.isNotEmpty() && profile?.goalAlerts == true) {
            for (m in newMatches) {
                if (m.status != MatchStatus.LIVE && m.status != MatchStatus.HALFTIME) continue
                val isTracked = m.id in savedIds || m.homeTeam.id == favTeamId || m.awayTeam.id == favTeamId
                if (!isTracked) continue
                val prev = previousScores[m.id] ?: continue
                val newPair = m.homeTeam.score to m.awayTeam.score
                if (prev != newPair && newPair.first != null && newPair.second != null) {
                    val title = "GOAL! ${m.homeTeam.shortName} ${newPair.first} - ${newPair.second} ${m.awayTeam.shortName}"
                    val body = "${m.leagueName} (${m.displayClock})"
                    MatchNotificationHelper.showMatchAlert(appContext, title, body, m.id.hashCode())
                    firestoreRepo.addNotification(currentUserId, title, body, "GOAL", m.id)
                }
            }
        }
        previousScores = newMatches.associate { it.id to (it.homeTeam.score to it.awayTeam.score) }
    }

    fun setFavoriteTeam(teamId: String, teamName: String, leagueCode: String) {
        viewModelScope.launch {
            val res = firestoreRepo.updateUserFields(
                currentUserId,
                mapOf(
                    "favoriteTeamId" to teamId,
                    "favoriteTeamName" to teamName,
                    "favoriteTeamLeague" to leagueCode
                )
            )
            if (res.isFailure) _actionBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleFollowLeague(leagueCode: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        val updated = current.favoriteLeagueIds.toMutableList()
        if (updated.contains(leagueCode)) updated.remove(leagueCode) else updated.add(0, leagueCode)
        viewModelScope.launch {
            firestoreRepo.updateUserFields(currentUserId, mapOf("favoriteLeagueIds" to updated.take(20)))
        }
    }

    fun toggleFavoritePlayer(playerId: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        val updated = current.favoritePlayerIds.toMutableList()
        if (updated.contains(playerId)) updated.remove(playerId) else updated.add(0, playerId)
        viewModelScope.launch {
            firestoreRepo.updateUserFields(currentUserId, mapOf("favoritePlayerIds" to updated.take(30)))
        }
    }

    fun toggleSaveMatch(matchId: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        val updated = current.savedMatchIds.toMutableList()
        if (updated.contains(matchId)) updated.remove(matchId) else updated.add(0, matchId)
        viewModelScope.launch {
            firestoreRepo.updateUserFields(currentUserId, mapOf("savedMatchIds" to updated.take(50)))
        }
    }

    fun updateLanguage(lang: String) {
        viewModelScope.launch {
            prefsStore.setLanguage(lang)
            firestoreRepo.updateUserFields(currentUserId, mapOf("preferredLanguage" to lang))
        }
    }

    fun updateDarkMode(dark: Boolean) {
        viewModelScope.launch {
            prefsStore.setDarkMode(dark)
            firestoreRepo.updateUserFields(currentUserId, mapOf("darkMode" to dark))
        }
    }

    fun updateAlertPreference(field: String, enabled: Boolean) {
        viewModelScope.launch {
            firestoreRepo.updateUserFields(currentUserId, mapOf(field to enabled))
        }
    }

    fun updateHomeSectionPrefs(prefs: HomeSectionPrefs) {
        viewModelScope.launch {
            prefsStore.updateHomeSections(prefs)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            firestoreRepo.markNotificationRead(currentUserId, id)
        }
    }

    fun requestProSubscription(plan: String) {
        viewModelScope.launch {
            val res = firestoreRepo.submitProRequest(plan)
            _actionBanner.value = if (res.isSuccess) {
                "GOALZONE PRO request submitted"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Request failed"
            }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            val res = firestoreRepo.submitReport(targetType, targetId, reason)
            _actionBanner.value = if (res.isSuccess) {
                "Report submitted for review"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit report"
            }
        }
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    companion object {
        private const val TAG = "GoalZoneMainVM"

        fun factory(
            context: Context,
            databaseId: String,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val db = FirebaseFirestore.getInstance(databaseId)
                GoalZoneMainViewModel(
                    appContext = app,
                    footballRepo = FootballRepository(app),
                    firestoreRepo = FirestoreRepository(db),
                    prefsStore = UserPreferencesStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    }
}
