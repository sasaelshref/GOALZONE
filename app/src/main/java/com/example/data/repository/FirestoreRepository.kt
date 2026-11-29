package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.model.AdminMember
import com.example.model.ContentReport
import com.example.model.EditorialNewsArticle
import com.example.model.OperationType
import com.example.model.SponsorAd
import com.example.model.SubscriptionRequest
import com.example.model.TransferItem
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.model.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isBootstrapAdminEmail(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals("elshrefm545@gmail.com", ignoreCase = true) && user.isEmailVerified
    }

    // --- User Profile ---

    suspend fun ensureUserProfile(defaultLanguage: String = "ar"): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val newProfile = UserProfile(
                userId = uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "GOALZONE Fan",
                photoUrl = user.photoUrl?.toString(),
                preferredLanguage = defaultLanguage,
                darkMode = true,
                proPlan = "FREE"
            )
            docRef.set(newProfile.toCreateMap()).await()
            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: newProfile
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserFields(userId: String, updates: Map<String, Any?>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val filtered = updates.filterValues { it != null }.toMutableMap()
            filtered["updatedAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            db.collection("users").document(userId).update(filtered as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Role Check ---

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isBootstrapAdminEmail()) {
            emit(true)
            return@flow
        }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snap -> snap.exists() || isBootstrapAdminEmail() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    emit(isBootstrapAdminEmail())
                }
        )
    }

    // --- Notifications ---

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addNotification(
        userId: String,
        title: String,
        body: String,
        category: String,
        matchId: String? = null
    ): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user notification write denied" }
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            val payload = mutableMapOf<String, Any?>(
                "title" to title.trim().take(120).ifEmpty { "GOALZONE Alert" },
                "body" to body.trim().take(500).ifEmpty { "Match update" },
                "category" to category,
                "matchId" to matchId?.take(64),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Published Editorial News, Transfers & Sponsor Ads (Aligned with rules: whereEqualTo("published"/"active", true)) ---

    fun observePublishedNews(): Flow<List<EditorialNewsArticle>> = flow {
        requireUserId()
        val path = "news_articles"
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EditorialNewsArticle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublishedTransfers(): Flow<List<TransferItem>> = flow {
        requireUserId()
        val path = "transfer_updates"
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransferItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeActiveSponsorAds(): Flow<List<SponsorAd>> = flow {
        requireUserId()
        val path = "sponsor_ads"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SponsorAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- User Reports & PRO Subscription Requests ---

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 3) { "Report reason must be at least 3 characters." }
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "targetType" to targetType,
                "targetId" to targetId.take(100).ifBlank { "general" },
                "reason" to reason.trim().take(500),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitProRequest(plan: String): Result<Unit> {
        val path = "subscription_requests"
        return try {
            val uid = requireUserId()
            val validPlan = if (plan in listOf("PRO_MONTHLY", "PRO_ANNUAL")) plan else "PRO_MONTHLY"
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "plan" to validPlan,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMySubscriptionRequests(userId: String): Flow<List<SubscriptionRequest>> = flow {
        require(userId.isNotBlank())
        val path = "subscription_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap -> snap.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    // --- Admin Dashboard Operations ---

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        requireUserId()
        emitAll(
            db.collection("users").snapshots().map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null) handleFirestoreError(firestoreError, OperationType.LIST, "users")
                throw error
            }
        )
    }

    fun observeAllReportsAdmin(): Flow<List<ContentReport>> = flow {
        requireUserId()
        emitAll(
            db.collection("reports").snapshots().map { snap ->
                snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null) handleFirestoreError(firestoreError, OperationType.LIST, "reports")
                throw error
            }
        )
    }

    fun observeAllSubscriptionRequestsAdmin(): Flow<List<SubscriptionRequest>> = flow {
        requireUserId()
        emitAll(
            db.collection("subscription_requests").snapshots().map { snap ->
                snap.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null) handleFirestoreError(firestoreError, OperationType.LIST, "subscription_requests")
                throw error
            }
        )
    }

    fun observeAllAdmins(): Flow<List<AdminMember>> = flow {
        requireUserId()
        emitAll(
            db.collection("admins").snapshots().map { snap ->
                snap.toObjects(AdminMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null) handleFirestoreError(firestoreError, OperationType.LIST, "admins")
                throw error
            }
        )
    }

    suspend fun publishNewsArticle(
        title: String,
        summary: String,
        category: String,
        leagueTag: String,
        sourceName: String,
        sourceUrl: String?,
        breakingNews: Boolean
    ): Result<Unit> {
        val path = "news_articles"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 3) { "Title too short" }
            require(summary.trim().length >= 3) { "Summary too short" }
            val docRef = db.collection(path).document()
            val payload = mutableMapOf<String, Any?>(
                "title" to title.trim().take(200),
                "summary" to summary.trim().take(2000),
                "category" to category.take(40).ifBlank { "GLOBAL" },
                "leagueTag" to leagueTag.take(40).ifBlank { "ALL" },
                "sourceName" to sourceName.trim().take(80).ifBlank { "GOALZONE Editorial" },
                "sourceUrl" to sourceUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "breakingNews" to breakingNews,
                "published" to true,
                "authorId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNewsArticle(articleId: String): Result<Unit> = deleteAdminDoc("news_articles", articleId)

    suspend fun publishTransferUpdate(
        playerName: String,
        fromClub: String,
        toClub: String,
        fee: String,
        status: String,
        contractInfo: String?,
        notes: String?
    ): Result<Unit> {
        val path = "transfer_updates"
        return try {
            val uid = requireUserId()
            require(playerName.trim().length >= 2)
            require(fromClub.trim().length >= 2)
            require(toClub.trim().length >= 2)
            val validStatus = if (status in listOf("OFFICIAL", "POTENTIAL", "RUMOR")) status else "RUMOR"
            val docRef = db.collection(path).document()
            val payload = mutableMapOf<String, Any?>(
                "playerName" to playerName.trim().take(100),
                "fromClub" to fromClub.trim().take(100),
                "toClub" to toClub.trim().take(100),
                "fee" to fee.trim().take(60).ifBlank { "Undisclosed" },
                "status" to validStatus,
                "contractInfo" to contractInfo?.trim()?.takeIf { it.isNotBlank() }?.take(160),
                "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "published" to true,
                "authorId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransferUpdate(transferId: String): Result<Unit> = deleteAdminDoc("transfer_updates", transferId)

    suspend fun createSponsorAd(
        sponsorName: String,
        headline: String,
        ctaLabel: String,
        targetUrl: String
    ): Result<Unit> {
        val path = "sponsor_ads"
        return try {
            val uid = requireUserId()
            require(sponsorName.trim().length >= 2)
            require(headline.trim().length >= 2)
            require(targetUrl.trim().length >= 5)
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "sponsorName" to sponsorName.trim().take(80),
                "headline" to headline.trim().take(160),
                "ctaLabel" to ctaLabel.trim().take(40).ifBlank { "Visit" },
                "targetUrl" to targetUrl.trim().take(500),
                "active" to true,
                "authorId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSponsorAd(adId: String): Result<Unit> = deleteAdminDoc("sponsor_ads", adId)

    suspend fun setUserProPlanAdmin(targetUserId: String, proPlan: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val validPlan = if (proPlan in listOf("FREE", "PRO")) proPlan else "FREE"
            db.collection("users").document(targetUserId)
                .update(mapOf("proPlan" to validPlan, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSubscriptionRequestAdmin(requestId: String, targetUserId: String, approve: Boolean): Result<Unit> {
        val path = "subscription_requests/$requestId"
        return try {
            requireUserId()
            val newStatus = if (approve) "APPROVED" else "REJECTED"
            db.collection("subscription_requests").document(requestId)
                .update(mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            if (approve) {
                db.collection("users").document(targetUserId)
                    .update(mapOf("proPlan" to "PRO", "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveReportAdmin(reportId: String, status: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            val validStatus = if (status in listOf("RESOLVED", "DISMISSED")) status else "RESOLVED"
            db.collection("reports").document(reportId)
                .update(mapOf("status" to validStatus, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addModeratorAdmin(uid: String, displayName: String, email: String, role: String): Result<Unit> {
        val cleanUid = uid.trim()
        val path = "admins/$cleanUid"
        return try {
            requireUserId()
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid UID format" }
            val validRole = if (role in listOf("ADMIN", "MODERATOR")) role else "MODERATOR"
            val payload = mapOf(
                "uid" to cleanUid,
                "displayName" to displayName.trim().take(80).ifBlank { "Moderator" },
                "email" to email.trim().take(120),
                "role" to validRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(cleanUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeModeratorAdmin(uid: String): Result<Unit> = deleteAdminDoc("admins", uid)

    private suspend fun deleteAdminDoc(collection: String, docId: String): Result<Unit> {
        val path = "$collection/$docId"
        return try {
            requireUserId()
            db.collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
