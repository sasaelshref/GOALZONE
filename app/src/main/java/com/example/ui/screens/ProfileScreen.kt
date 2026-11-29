package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.HomeSectionPrefs
import com.example.model.SubscriptionRequest
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateBox
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.strings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    isAdmin: Boolean,
    notifications: List<UserNotification>,
    mySubRequests: List<SubscriptionRequest>,
    homePrefs: HomeSectionPrefs,
    isArabic: Boolean,
    darkMode: Boolean,
    onUpdateLanguage: (String) -> Unit,
    onUpdateDarkMode: (Boolean) -> Unit,
    onUpdateAlertPref: (String, Boolean) -> Unit,
    onUpdateHomePrefs: (HomeSectionPrefs) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onRequestPro: (String) -> Unit,
    onSubmitReport: (String, String, String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser = Firebase.auth.currentUser

    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var showProDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateAlertPref("goalAlerts", true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.accountTitle, style = MaterialTheme.typography.headlineLarge)
        }

        // User Identity Card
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
                    if (currentUser?.photoUrl != null) {
                        AsyncImage(
                            model = currentUser.photoUrl,
                            contentDescription = userProfile?.displayName ?: "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(58.dp).clip(CircleShape)
                        )
                    } else {
                        Surface(
                            color = EmeraldPitch.copy(alpha = 0.2f),
                            shape = CircleShape,
                            modifier = Modifier.size(58.dp)
                        ) {
                            Text(
                                text = (userProfile?.displayName ?: "GZ").take(2).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldPitch,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile?.displayName ?: currentUser?.displayName ?: "GOALZONE Fan",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = currentUser?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        val favSummary = userProfile?.favoriteTeamName ?: if (isArabic) "لم يتم اختيار نادٍ مفضل" else "No favorite club selected"
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                            Text(favSummary, style = MaterialTheme.typography.labelMedium, color = EmeraldPitch)
                        }
                    }
                }
            }
        }

        // Admin Dashboard Entry (Only visible for verified Admins / Moderators)
        if (isAdmin) {
            item {
                Button(
                    onClick = onOpenAdminDashboard,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = MaterialTheme.colorScheme.onSecondary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_admin_dashboard_button")
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.adminDashboard, fontWeight = FontWeight.Bold)
                }
            }
        }

        // GOALZONE PRO Card
        item {
            val isPro = userProfile?.proPlan == "PRO"
            val hasPending = mySubRequests.any { it.status == "PENDING" }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = BorderStroke(1.dp, if (isPro) AmberGold else EmeraldPitch.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_pro_crest),
                        contentDescription = strings.proTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(strings.proTitle, style = MaterialTheme.typography.titleMedium, color = AmberGold)
                        Text(strings.proSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isPro) {
                        Surface(color = AmberGold.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                            Text(strings.proActive, style = MaterialTheme.typography.labelSmall, color = AmberGold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    } else {
                        Button(
                            onClick = { showProDialog = true },
                            enabled = !hasPending,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian)
                        ) {
                            Text(if (hasPending) (if (isArabic) "قيد المراجعة" else "Pending") else "PRO")
                        }
                    }
                }
            }
        }

        // Language & Theme
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = EmeraldPitch)
                            Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedButton(onClick = { onUpdateLanguage(if (isArabic) "en" else "ar") }) {
                            Text(if (isArabic) "English" else "العربية")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.DarkMode, contentDescription = null, tint = ElectricBlue)
                            Text(strings.darkModeLabel, style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(checked = darkMode, onCheckedChange = onUpdateDarkMode)
                    }
                }
            }
        }

        // Home Section Personalization
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.homePersonalization, style = MaterialTheme.typography.titleMedium, color = EmeraldPitch)
                    ToggleRow(strings.favoriteTeamMatches, homePrefs.showFavoriteTeam) {
                        onUpdateHomePrefs(homePrefs.copy(showFavoriteTeam = it))
                    }
                    ToggleRow(strings.standingsPreview, homePrefs.showStandings) {
                        onUpdateHomePrefs(homePrefs.copy(showStandings = it))
                    }
                    ToggleRow(strings.latestTransfers, homePrefs.showTransfers) {
                        onUpdateHomePrefs(homePrefs.copy(showTransfers = it))
                    }
                    ToggleRow(strings.featuredVideos, homePrefs.showVideos) {
                        onUpdateHomePrefs(homePrefs.copy(showVideos = it))
                    }
                }
            }
        }

        // Smart Notification Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenNotifications),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = EmeraldPitch)
                            Text(strings.notificationSettings, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${notifications.size}", style = MaterialTheme.typography.labelLarge, color = EmeraldPitch)
                    }
                    ToggleRow(if (isArabic) "تنبيهات الأهداف" else "Goal Alerts", userProfile?.goalAlerts ?: true) { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateAlertPref("goalAlerts", enabled)
                        }
                    }
                    ToggleRow(if (isArabic) "بداية ونهاية المباراة" else "Kickoff & Full-Time", userProfile?.kickoffAlerts ?: true) {
                        onUpdateAlertPref("kickoffAlerts", it)
                    }
                    ToggleRow(if (isArabic) "البطاقات الحمراء" else "Red Cards", userProfile?.redCardAlerts ?: true) {
                        onUpdateAlertPref("redCardAlerts", it)
                    }
                    ToggleRow(if (isArabic) "الأخبار العاجلة" else "Breaking News", userProfile?.breakingNewsAlerts ?: true) {
                        onUpdateAlertPref("breakingNewsAlerts", it)
                    }
                    ToggleRow(if (isArabic) "الصفقات الرسمية" else "Official Transfers", userProfile?.transferAlerts ?: true) {
                        onUpdateAlertPref("transferAlerts", it)
                    }
                }
            }
        }

        // Report Issue & Sign Out
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showReportDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.reportIssue)
                }
                OutlinedButton(
                    onClick = {
                        signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveCrimson),
                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.signOut)
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(strings.reportIssue) },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    label = { Text(if (isArabic) "تفاصيل البلاغ أو المشكلة" else "Describe the issue") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reportReason.trim().length >= 3) {
                            onSubmitReport("BUG", "app", reportReason)
                            reportReason = ""
                            showReportDialog = false
                        }
                    }
                ) { Text(strings.submit) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showProDialog) {
        AlertDialog(
            onDismissRequest = { showProDialog = false },
            icon = { Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = AmberGold) },
            title = { Text(strings.proTitle) },
            text = { Text(strings.proSubtitle) },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestPro("PRO_MONTHLY")
                        showProDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian)
                ) { Text(strings.upgradeToPro) }
            },
            dismissButton = {
                TextButton(onClick = { showProDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<UserNotification>,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.notificationsCenter) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
        if (notifications.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) { EmptyStateBox(strings.noDataYet) }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(notifications, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (item.read) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        border = BorderStroke(1.dp, if (item.read) MaterialTheme.colorScheme.outline else EmeraldPitch.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().clickable { onMarkRead(item.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.category, style = MaterialTheme.typography.labelSmall, color = EmeraldPitch)
                                Text(item.createdAt?.toDate()?.toString()?.take(16) ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
