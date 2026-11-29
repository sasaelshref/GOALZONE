package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.UserPreferencesStore
import com.example.model.FootballNewsArticle
import com.example.model.PlayerProfileData
import com.example.model.UiState
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClubDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeagueDetailScreen
import com.example.ui.screens.LeaguesScreen
import com.example.ui.screens.LiveMatchesScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.MediaHubScreen
import com.example.ui.screens.NewsDetailScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlayerDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.GoalZoneTheme
import com.example.ui.theme.strings
import com.example.viewmodel.GoalZoneMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private object GoalZoneRoutes {
    const val HOME = "home"
    const val LIVE = "live"
    const val LEAGUES = "leagues"
    const val MEDIA = "media"
    const val PROFILE = "profile"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
    const val NEWS_DETAIL = "news_detail"
    const val PLAYER_DETAIL = "player_detail"
    const val MATCH_DETAIL = "match/{leagueCode}/{matchId}"
    const val LEAGUE_DETAIL = "league/{leagueCode}"
    const val CLUB_DETAIL = "club/{leagueCode}/{teamId}"

    fun matchDetail(leagueCode: String, matchId: String) =
        "match/${Uri.encode(leagueCode)}/${Uri.encode(matchId)}"

    fun leagueDetail(leagueCode: String) =
        "league/${Uri.encode(leagueCode)}"

    fun clubDetail(leagueCode: String, teamId: String) =
        "club/${Uri.encode(leagueCode)}/${Uri.encode(teamId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoalZoneRootApp()
        }
    }
}

@Composable
fun GoalZoneRootApp() {
    val context = LocalContext.current
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val preAuthLang by prefsStore.languageFlow.collectAsStateWithLifecycle(initialValue = "ar")
    val preAuthDark by prefsStore.darkModeFlow.collectAsStateWithLifecycle(initialValue = true)
    val scope = rememberCoroutineScope()

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        GoalZoneTheme(darkTheme = preAuthDark, isArabic = preAuthLang == "ar") {
            AuthScreen(
                isArabic = preAuthLang == "ar",
                onToggleLanguage = {
                    scope.launch {
                        prefsStore.setLanguage(if (preAuthLang == "ar") "en" else "ar")
                    }
                },
                onAuthSuccess = {}
            )
        }
    } else {
        key(user.uid) {
            GoalZoneAuthenticatedShell(
                currentUserId = user.uid,
                fallbackLang = preAuthLang,
                fallbackDark = preAuthDark
            )
        }
    }
}

@Composable
private fun GoalZoneAuthenticatedShell(
    currentUserId: String,
    fallbackLang: String,
    fallbackDark: Boolean
) {
    val context = LocalContext.current
    val dbId = remember(context) { context.getString(R.string.firestore_database_id) }
    val vm: GoalZoneMainViewModel = viewModel(
        key = currentUserId,
        factory = GoalZoneMainViewModel.factory(context, dbId, currentUserId)
    )

    val profileState by vm.userProfileState.collectAsStateWithLifecycle()
    val userProfile = (profileState as? UiState.Success)?.data
    val sportsState by vm.sportsState.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val editorialNews by vm.editorialNews.collectAsStateWithLifecycle()
    val transfers by vm.transfers.collectAsStateWithLifecycle()
    val sponsorAds by vm.sponsorAds.collectAsStateWithLifecycle()
    val mySubRequests by vm.mySubRequests.collectAsStateWithLifecycle()
    val homePrefs by vm.homeSectionPrefs.collectAsStateWithLifecycle()
    val actionBanner by vm.actionBanner.collectAsStateWithLifecycle()

    val isArabic = (userProfile?.preferredLanguage ?: fallbackLang) == "ar"
    val darkMode = userProfile?.darkMode ?: fallbackDark

    GoalZoneTheme(darkTheme = darkMode, isArabic = isArabic) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: GoalZoneRoutes.HOME
        val snackbarHostState = remember { SnackbarHostState() }

        var selectedNewsArticle by remember { mutableStateOf<FootballNewsArticle?>(null) }
        var selectedPlayer by remember { mutableStateOf<PlayerProfileData?>(null) }
        var mediaHubInitialTab by remember { mutableIntStateOf(0) }

        LaunchedEffect(actionBanner) {
            actionBanner?.let {
                snackbarHostState.showSnackbar(it)
                vm.clearBanner()
            }
        }

        val topLevelRoutes = setOf(
            GoalZoneRoutes.HOME,
            GoalZoneRoutes.LIVE,
            GoalZoneRoutes.LEAGUES,
            GoalZoneRoutes.MEDIA,
            GoalZoneRoutes.PROFILE
        )
        val showPrimaryNav = currentRoute in topLevelRoutes

        val navItems = listOf(
            Triple(GoalZoneRoutes.HOME, strings.navHome, Icons.Filled.Home to Icons.Outlined.Home),
            Triple(GoalZoneRoutes.LIVE, strings.navLive, Icons.Filled.LiveTv to Icons.Outlined.LiveTv),
            Triple(GoalZoneRoutes.LEAGUES, strings.navLeagues, Icons.Filled.EmojiEvents to Icons.Outlined.EmojiEvents),
            Triple(GoalZoneRoutes.MEDIA, strings.navMedia, Icons.Filled.Newspaper to Icons.Outlined.Newspaper),
            Triple(GoalZoneRoutes.PROFILE, strings.navProfile, Icons.Filled.Person to Icons.Outlined.Person)
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showPrimaryNav && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { (route, label, icons) ->
                                val selected = currentRoute == route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(GoalZoneRoutes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_$route")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showPrimaryNav && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            navItems.forEach { (route, label, icons) ->
                                val selected = currentRoute == route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(GoalZoneRoutes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_$route")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 900.dp)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = GoalZoneRoutes.HOME
                            ) {
                                composable(GoalZoneRoutes.HOME) {
                                    HomeScreen(
                                        sportsState = sportsState,
                                        userProfile = userProfile,
                                        editorialNews = editorialNews,
                                        transfers = transfers,
                                        sponsorAds = sponsorAds,
                                        unreadNotifCount = notifications.count { !it.read },
                                        homePrefs = homePrefs,
                                        isArabic = isArabic,
                                        onToggleLanguage = {
                                            vm.updateLanguage(if (isArabic) "en" else "ar")
                                        },
                                        onRefresh = { vm.loadAllFeeds(showLoading = false) },
                                        onSelectDateOffset = { vm.selectMatchDateOffset(it) },
                                        onSelectPreviewLeague = { vm.selectStandingsPreviewLeague(it) },
                                        onMatchClick = { lg, id ->
                                            navController.navigate(GoalZoneRoutes.matchDetail(lg, id))
                                        },
                                        onToggleSaveMatch = { vm.toggleSaveMatch(it) },
                                        onLeagueClick = { lg ->
                                            navController.navigate(GoalZoneRoutes.leagueDetail(lg))
                                        },
                                        onClubClick = { lg, tid ->
                                            navController.navigate(GoalZoneRoutes.clubDetail(lg, tid))
                                        },
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        },
                                        onOpenVideo = { url -> openExternalUrl(context, url) },
                                        onOpenSearch = { navController.navigate(GoalZoneRoutes.SEARCH) },
                                        onOpenNotifications = { navController.navigate(GoalZoneRoutes.NOTIFICATIONS) },
                                        onOpenMediaHub = { tab ->
                                            mediaHubInitialTab = tab
                                            navController.navigate(GoalZoneRoutes.MEDIA) {
                                                popUpTo(GoalZoneRoutes.HOME) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenLiveTab = {
                                            navController.navigate(GoalZoneRoutes.LIVE) {
                                                popUpTo(GoalZoneRoutes.HOME) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable(GoalZoneRoutes.LIVE) {
                                    LiveMatchesScreen(
                                        sportsState = sportsState,
                                        userProfile = userProfile,
                                        isArabic = isArabic,
                                        onRefresh = { vm.loadAllFeeds(showLoading = false) },
                                        onSelectDateOffset = { vm.selectMatchDateOffset(it) },
                                        onToggleSaveMatch = { vm.toggleSaveMatch(it) },
                                        onMatchClick = { lg, id ->
                                            navController.navigate(GoalZoneRoutes.matchDetail(lg, id))
                                        },
                                        onClubClick = { lg, tid ->
                                            navController.navigate(GoalZoneRoutes.clubDetail(lg, tid))
                                        }
                                    )
                                }

                                composable(GoalZoneRoutes.LEAGUES) {
                                    LeaguesScreen(
                                        followedLeagueIds = userProfile?.favoriteLeagueIds.orEmpty(),
                                        isArabic = isArabic,
                                        onToggleFollowLeague = { vm.toggleFollowLeague(it) },
                                        onLeagueClick = { lg ->
                                            navController.navigate(GoalZoneRoutes.leagueDetail(lg))
                                        }
                                    )
                                }

                                composable(GoalZoneRoutes.MEDIA) {
                                    MediaHubScreen(
                                        initialTab = mediaHubInitialTab,
                                        espnNews = sportsState.news,
                                        editorialNews = editorialNews,
                                        transfers = transfers,
                                        videos = sportsState.videos,
                                        isArabic = isArabic,
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        },
                                        onOpenUrl = { url -> openExternalUrl(context, url) }
                                    )
                                }

                                composable(GoalZoneRoutes.PROFILE) {
                                    ProfileScreen(
                                        userProfile = userProfile,
                                        isAdmin = isAdmin,
                                        notifications = notifications,
                                        mySubRequests = mySubRequests,
                                        homePrefs = homePrefs,
                                        isArabic = isArabic,
                                        darkMode = darkMode,
                                        onUpdateLanguage = { vm.updateLanguage(it) },
                                        onUpdateDarkMode = { vm.updateDarkMode(it) },
                                        onUpdateAlertPref = { f, v -> vm.updateAlertPreference(f, v) },
                                        onUpdateHomePrefs = { vm.updateHomeSectionPrefs(it) },
                                        onMarkNotificationRead = { vm.markNotificationRead(it) },
                                        onRequestPro = { vm.requestProSubscription(it) },
                                        onSubmitReport = { t, id, reason -> vm.submitReport(t, id, reason) },
                                        onOpenAdminDashboard = { navController.navigate(GoalZoneRoutes.ADMIN) },
                                        onOpenNotifications = { navController.navigate(GoalZoneRoutes.NOTIFICATIONS) },
                                        onSignedOut = {}
                                    )
                                }

                                composable(GoalZoneRoutes.SEARCH) {
                                    SearchScreen(
                                        cachedMatches = sportsState.matches,
                                        cachedNews = sportsState.news,
                                        isArabic = isArabic,
                                        onBack = { navController.popBackStack() },
                                        onMatchClick = { lg, id ->
                                            navController.navigate(GoalZoneRoutes.matchDetail(lg, id))
                                        },
                                        onLeagueClick = { lg ->
                                            navController.navigate(GoalZoneRoutes.leagueDetail(lg))
                                        },
                                        onClubClick = { lg, tid ->
                                            navController.navigate(GoalZoneRoutes.clubDetail(lg, tid))
                                        },
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        }
                                    )
                                }

                                composable(GoalZoneRoutes.NOTIFICATIONS) {
                                    NotificationsScreen(
                                        notifications = notifications,
                                        onMarkRead = { vm.markNotificationRead(it) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(GoalZoneRoutes.ADMIN) {
                                    if (isAdmin) {
                                        AdminDashboardScreen(
                                            isArabic = isArabic,
                                            onBack = { navController.popBackStack() }
                                        )
                                    } else {
                                        LaunchedEffect(Unit) { navController.popBackStack() }
                                    }
                                }

                                composable(GoalZoneRoutes.NEWS_DETAIL) {
                                    val art = selectedNewsArticle
                                    if (art != null) {
                                        NewsDetailScreen(
                                            article = art,
                                            onBack = { navController.popBackStack() },
                                            onOpenUrl = { url -> openExternalUrl(context, url) },
                                            onReport = { id ->
                                                vm.submitReport("NEWS", id, "Flagged article from reader")
                                            }
                                        )
                                    }
                                }

                                composable(GoalZoneRoutes.PLAYER_DETAIL) {
                                    val player = selectedPlayer
                                    if (player != null) {
                                        PlayerDetailScreen(
                                            player = player,
                                            isFavoritePlayer = userProfile?.favoritePlayerIds?.contains(player.id) == true,
                                            onToggleFavorite = { vm.toggleFavoritePlayer(player.id) },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                }

                                composable(
                                    route = GoalZoneRoutes.MATCH_DETAIL,
                                    arguments = listOf(
                                        navArgument("leagueCode") { type = NavType.StringType },
                                        navArgument("matchId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val lg = entry.arguments?.getString("leagueCode") ?: "eng.1"
                                    val mid = entry.arguments?.getString("matchId") ?: ""
                                    MatchDetailScreen(
                                        leagueCode = lg,
                                        matchId = mid,
                                        isSaved = userProfile?.savedMatchIds?.contains(mid) == true,
                                        isArabic = isArabic,
                                        onToggleSave = { vm.toggleSaveMatch(mid) },
                                        onBack = { navController.popBackStack() },
                                        onClubClick = { cLg, cId ->
                                            navController.navigate(GoalZoneRoutes.clubDetail(cLg, cId))
                                        },
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        },
                                        onReportMatch = { id ->
                                            vm.submitReport("MATCH", id, "Match feed issue reported by user")
                                        }
                                    )
                                }

                                composable(
                                    route = GoalZoneRoutes.LEAGUE_DETAIL,
                                    arguments = listOf(navArgument("leagueCode") { type = NavType.StringType })
                                ) { entry ->
                                    val lg = entry.arguments?.getString("leagueCode") ?: "eng.1"
                                    LeagueDetailScreen(
                                        leagueCode = lg,
                                        isFollowed = userProfile?.favoriteLeagueIds?.contains(lg) == true,
                                        savedMatchIds = userProfile?.savedMatchIds.orEmpty(),
                                        isArabic = isArabic,
                                        onToggleFollow = { vm.toggleFollowLeague(lg) },
                                        onToggleSaveMatch = { vm.toggleSaveMatch(it) },
                                        onBack = { navController.popBackStack() },
                                        onMatchClick = { mLg, mId ->
                                            navController.navigate(GoalZoneRoutes.matchDetail(mLg, mId))
                                        },
                                        onClubClick = { cLg, cId ->
                                            navController.navigate(GoalZoneRoutes.clubDetail(cLg, cId))
                                        },
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        }
                                    )
                                }

                                composable(
                                    route = GoalZoneRoutes.CLUB_DETAIL,
                                    arguments = listOf(
                                        navArgument("leagueCode") { type = NavType.StringType },
                                        navArgument("teamId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val lg = entry.arguments?.getString("leagueCode") ?: "eng.1"
                                    val tid = entry.arguments?.getString("teamId") ?: ""
                                    ClubDetailScreen(
                                        leagueCode = lg,
                                        teamId = tid,
                                        isFavoriteTeam = userProfile?.favoriteTeamId == tid,
                                        savedMatchIds = userProfile?.savedMatchIds.orEmpty(),
                                        onSetFavoriteTeam = { id, name, league ->
                                            vm.setFavoriteTeam(id, name, league)
                                        },
                                        onToggleSaveMatch = { vm.toggleSaveMatch(it) },
                                        onBack = { navController.popBackStack() },
                                        onMatchClick = { mLg, mId ->
                                            navController.navigate(GoalZoneRoutes.matchDetail(mLg, mId))
                                        },
                                        onPlayerClick = { player ->
                                            selectedPlayer = player
                                            navController.navigate(GoalZoneRoutes.PLAYER_DETAIL)
                                        },
                                        onNewsClick = { art ->
                                            selectedNewsArticle = art
                                            navController.navigate(GoalZoneRoutes.NEWS_DETAIL)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    val parsed = Uri.parse(trimmed)
    val scheme = parsed.scheme?.lowercase()
    if (scheme == "https" || scheme == "http") {
        try {
            val intent = Intent(Intent.ACTION_VIEW, parsed)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
