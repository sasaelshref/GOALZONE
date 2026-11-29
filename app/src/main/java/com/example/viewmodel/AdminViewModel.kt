package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.FirestoreRepository
import com.example.model.AdminMember
import com.example.model.ContentReport
import com.example.model.EditorialNewsArticle
import com.example.model.SponsorAd
import com.example.model.SubscriptionRequest
import com.example.model.TransferItem
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val firestoreRepo: FirestoreRepository
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val users: StateFlow<List<UserProfile>> = firestoreRepo.observeAllUsersAdmin()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<ContentReport>> = firestoreRepo.observeAllReportsAdmin()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subRequests: StateFlow<List<SubscriptionRequest>> = firestoreRepo.observeAllSubscriptionRequestsAdmin()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val moderators: StateFlow<List<AdminMember>> = firestoreRepo.observeAllAdmins()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val newsArticles: StateFlow<List<EditorialNewsArticle>> = firestoreRepo.observePublishedNews()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transferItems: StateFlow<List<TransferItem>> = firestoreRepo.observePublishedTransfers()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sponsorAds: StateFlow<List<SponsorAd>> = firestoreRepo.observeActiveSponsorAds()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun publishNews(
        title: String,
        summary: String,
        category: String,
        leagueTag: String,
        sourceName: String,
        sourceUrl: String?,
        breaking: Boolean
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.publishNewsArticle(title, summary, category, leagueTag, sourceName, sourceUrl, breaking)
            _statusMessage.value = if (res.isSuccess) "News article published" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteNews(articleId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteNewsArticle(articleId)
            _statusMessage.value = if (res.isSuccess) "Article removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun publishTransfer(
        playerName: String,
        fromClub: String,
        toClub: String,
        fee: String,
        status: String,
        contractInfo: String?,
        notes: String?
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.publishTransferUpdate(playerName, fromClub, toClub, fee, status, contractInfo, notes)
            _statusMessage.value = if (res.isSuccess) "Transfer update published" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteTransfer(id: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteTransferUpdate(id)
            _statusMessage.value = if (res.isSuccess) "Transfer removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun createSponsorAd(sponsorName: String, headline: String, ctaLabel: String, targetUrl: String) {
        viewModelScope.launch {
            val res = firestoreRepo.createSponsorAd(sponsorName, headline, ctaLabel, targetUrl)
            _statusMessage.value = if (res.isSuccess) "Sponsor placement activated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteSponsorAd(id: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteSponsorAd(id)
            _statusMessage.value = if (res.isSuccess) "Sponsor ad removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleUserPro(userId: String, currentPlan: String) {
        viewModelScope.launch {
            val next = if (currentPlan == "PRO") "FREE" else "PRO"
            val res = firestoreRepo.setUserProPlanAdmin(userId, next)
            _statusMessage.value = if (res.isSuccess) "Updated user plan to $next" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun resolveSubscription(requestId: String, userId: String, approve: Boolean) {
        viewModelScope.launch {
            val res = firestoreRepo.resolveSubscriptionRequestAdmin(requestId, userId, approve)
            _statusMessage.value = if (res.isSuccess) "Subscription request updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun resolveReport(reportId: String, status: String) {
        viewModelScope.launch {
            val res = firestoreRepo.resolveReportAdmin(reportId, status)
            _statusMessage.value = if (res.isSuccess) "Report marked $status" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addModerator(uid: String, displayName: String, email: String, role: String) {
        viewModelScope.launch {
            val res = firestoreRepo.addModeratorAdmin(uid, displayName, email, role)
            _statusMessage.value = if (res.isSuccess) "Moderator role saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun removeModerator(uid: String) {
        viewModelScope.launch {
            val res = firestoreRepo.removeModeratorAdmin(uid)
            _statusMessage.value = if (res.isSuccess) "Moderator removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    companion object {
        fun factory(context: Context, databaseId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val db = FirebaseFirestore.getInstance(databaseId)
                    AdminViewModel(FirestoreRepository(db))
                }
            }
    }
}
