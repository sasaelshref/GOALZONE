package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPitch
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.strings
import com.example.viewmodel.AdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val dbId = remember(context) { context.getString(R.string.firestore_database_id) }
    val vm: AdminViewModel = viewModel(factory = AdminViewModel.factory(context, dbId))

    val users by vm.users.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val subRequests by vm.subRequests.collectAsStateWithLifecycle()
    val moderators by vm.moderators.collectAsStateWithLifecycle()
    val newsArticles by vm.newsArticles.collectAsStateWithLifecycle()
    val transferItems by vm.transferItems.collectAsStateWithLifecycle()
    val sponsorAds by vm.sponsorAds.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatus()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        if (isArabic) "الإحصائيات" else "Stats",
        if (isArabic) "الأخبار" else "News",
        if (isArabic) "الانتقالات" else "Transfers",
        if (isArabic) "الإعلانات" else "Ads",
        if (isArabic) "المستخدمون وPRO" else "Users & PRO",
        if (isArabic) "البلاغات والمشرفون" else "Reports & Mods"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.adminDashboard) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        SnackbarHost(hostState = snackbarHostState)

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(tabs[idx]) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { AdminStatTile(if (isArabic) "إجمالي المستخدمين" else "Total Users", users.size.toString()) }
                    item { AdminStatTile(if (isArabic) "مشتركو GOALZONE PRO" else "PRO Subscribers", users.count { it.proPlan == "PRO" }.toString()) }
                    item { AdminStatTile(if (isArabic) "طلبات PRO المعلقة" else "Pending PRO Requests", subRequests.count { it.status == "PENDING" }.toString()) }
                    item { AdminStatTile(if (isArabic) "الأخبار المنشورة" else "Published News", newsArticles.size.toString()) }
                    item { AdminStatTile(if (isArabic) "تحديثات الانتقالات" else "Published Transfers", transferItems.size.toString()) }
                    item { AdminStatTile(if (isArabic) "الإعلانات النشطة" else "Active Sponsor Ads", sponsorAds.size.toString()) }
                    item { AdminStatTile(if (isArabic) "البلاغات المفتوحة" else "Open Reports", reports.count { it.status == "OPEN" }.toString()) }
                }
            }

            1 -> {
                var title by remember { mutableStateOf("") }
                var summary by remember { mutableStateOf("") }
                var leagueTag by remember { mutableStateOf("eng.1") }
                var sourceUrl by remember { mutableStateOf("") }
                var breaking by remember { mutableStateOf(true) }

                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (isArabic) "نشر خبر جديد / عاجل" else "Publish News / Breaking Alert", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Details") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = leagueTag, onValueChange = { leagueTag = it }, label = { Text("League Tag (e.g. eng.1, esp.1, egy.1)") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = sourceUrl, onValueChange = { sourceUrl = it }, label = { Text("Source URL (optional)") }, modifier = Modifier.fillMaxWidth())
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(strings.breakingNews)
                                    Switch(checked = breaking, onCheckedChange = { breaking = it })
                                }
                                Button(
                                    onClick = {
                                        if (title.trim().length >= 3 && summary.trim().length >= 3) {
                                            vm.publishNews(title, summary, if (breaking) "BREAKING" else "GLOBAL", leagueTag, "GOALZONE Editorial", sourceUrl, breaking)
                                            title = ""; summary = ""; sourceUrl = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(strings.publish) }
                            }
                        }
                    }
                    items(newsArticles, key = { it.id }) { art ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(art.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${art.leagueTag} • ${if (art.breakingNews) "BREAKING" else "NEWS"}", style = MaterialTheme.typography.labelSmall, color = EmeraldPitch)
                                }
                                IconButton(onClick = { vm.deleteNews(art.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var playerName by remember { mutableStateOf("") }
                var fromClub by remember { mutableStateOf("") }
                var toClub by remember { mutableStateOf("") }
                var fee by remember { mutableStateOf("") }
                var status by remember { mutableStateOf("OFFICIAL") }

                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (isArabic) "إضافة صفقة / شائعة انتقال" else "Publish Transfer / Rumor", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(value = playerName, onValueChange = { playerName = it }, label = { Text("Player Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = fromClub, onValueChange = { fromClub = it }, label = { Text("From Club") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = toClub, onValueChange = { toClub = it }, label = { Text("To Club") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = fee, onValueChange = { fee = it }, label = { Text("Fee / Contract") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("OFFICIAL", "POTENTIAL", "RUMOR").forEach { st ->
                                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (playerName.trim().length >= 2 && fromClub.trim().length >= 2 && toClub.trim().length >= 2) {
                                            vm.publishTransfer(playerName, fromClub, toClub, fee.ifBlank { "Undisclosed" }, status, null, null)
                                            playerName = ""; fromClub = ""; toClub = ""; fee = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(strings.publish) }
                            }
                        }
                    }
                    items(transferItems, key = { it.id }) { tr ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tr.playerName}: ${tr.fromClub} → ${tr.toClub}", style = MaterialTheme.typography.titleSmall)
                                    Text("${tr.status} • ${tr.fee}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                                }
                                IconButton(onClick = { vm.deleteTransfer(tr.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                var sponsor by remember { mutableStateOf("") }
                var headline by remember { mutableStateOf("") }
                var cta by remember { mutableStateOf("Explore") }
                var url by remember { mutableStateOf("https://") }

                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (isArabic) "إدارة الإعلانات والرعاة" else "Sponsor & Ad Placements", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(value = sponsor, onValueChange = { sponsor = it }, label = { Text("Sponsor Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("Ad Headline") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = cta, onValueChange = { cta = it }, label = { Text("CTA Button Label") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Target URL") }, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (sponsor.trim().length >= 2 && headline.trim().length >= 2 && url.trim().length >= 5) {
                                            vm.createSponsorAd(sponsor, headline, cta, url)
                                            sponsor = ""; headline = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPitch, contentColor = PitchObsidian),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(strings.publish) }
                            }
                        }
                    }
                    items(sponsorAds, key = { it.id }) { ad ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ad.sponsorName, style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                                    Text(ad.headline, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { vm.deleteSponsorAd(ad.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (subRequests.isNotEmpty()) {
                        item { Text(if (isArabic) "طلبات الاشتراك PRO" else "Subscription Requests", style = MaterialTheme.typography.titleMedium, color = AmberGold) }
                        items(subRequests, key = { it.id }) { req ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${req.plan} (${req.status})", style = MaterialTheme.typography.titleSmall)
                                        Text("UID: ${req.userId}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (req.status == "PENDING") {
                                        IconButton(onClick = { vm.resolveSubscription(req.id, req.userId, true) }) {
                                            Icon(Icons.Filled.Check, contentDescription = "Approve", tint = EmeraldPitch)
                                        }
                                        IconButton(onClick = { vm.resolveSubscription(req.id, req.userId, false) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Reject", tint = LiveCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Text(if (isArabic) "المستخدمون المسجلون" else "Registered Users", style = MaterialTheme.typography.titleMedium, color = EmeraldPitch) }
                    items(users, key = { it.userId }) { u ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("${u.proPlan} • ${u.favoriteTeamName ?: "-"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { vm.toggleUserPro(u.userId, u.proPlan) }) {
                                    Text(if (u.proPlan == "PRO") "Revoke PRO" else "Grant PRO")
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                var modUid by remember { mutableStateOf("") }
                var modName by remember { mutableStateOf("") }
                var modEmail by remember { mutableStateOf("") }

                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Text(if (isArabic) "مراجعة البلاغات" else "Reports Moderation", style = MaterialTheme.typography.titleMedium, color = LiveCrimson) }
                    items(reports, key = { it.id }) { rep ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rep.targetType} • ${rep.status}", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                                    Text(rep.reason, style = MaterialTheme.typography.bodySmall)
                                }
                                if (rep.status == "OPEN") {
                                    IconButton(onClick = { vm.resolveReport(rep.id, "RESOLVED") }) {
                                        Icon(Icons.Filled.Check, contentDescription = "Resolve", tint = EmeraldPitch)
                                    }
                                    IconButton(onClick = { vm.resolveReport(rep.id, "DISMISSED") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = LiveCrimson)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (isArabic) "إدارة صلاحيات المشرفين" else "Moderator Permissions", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(value = modUid, onValueChange = { modUid = it }, label = { Text("User UID") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = modName, onValueChange = { modName = it }, label = { Text("Display Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = modEmail, onValueChange = { modEmail = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (modUid.isNotBlank() && modEmail.contains("@")) {
                                            vm.addModerator(modUid, modName, modEmail, "MODERATOR")
                                            modUid = ""; modName = ""; modEmail = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = MaterialTheme.colorScheme.onSecondary),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(if (isArabic) "إضافة مشرف" else "Add Moderator") }
                            }
                        }
                    }
                    items(moderators, key = { it.uid }) { mod ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${mod.displayName} (${mod.role})", style = MaterialTheme.typography.titleSmall)
                                    Text(mod.email, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { vm.removeModerator(mod.uid) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = LiveCrimson)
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
private fun AdminStatTile(label: String, value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = EmeraldPitch)
        }
    }
}
