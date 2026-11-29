package com.example.model

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val favoriteTeamId: String? = null,
    val favoriteTeamName: String? = null,
    val favoriteTeamLeague: String? = null,
    val favoriteLeagueIds: List<String> = emptyList(),
    val favoritePlayerIds: List<String> = emptyList(),
    val savedMatchIds: List<String> = emptyList(),
    val preferredLanguage: String = "ar",
    val darkMode: Boolean = true,
    val goalAlerts: Boolean = true,
    val kickoffAlerts: Boolean = true,
    val redCardAlerts: Boolean = true,
    val breakingNewsAlerts: Boolean = true,
    val transferAlerts: Boolean = true,
    val proPlan: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "displayName" to displayName.trim().take(80).ifEmpty { "GOALZONE Fan" },
            "photoUrl" to photoUrl?.take(500),
            "favoriteTeamId" to favoriteTeamId?.take(64),
            "favoriteTeamName" to favoriteTeamName?.take(100),
            "favoriteTeamLeague" to favoriteTeamLeague?.take(64),
            "favoriteLeagueIds" to favoriteLeagueIds.take(20),
            "favoritePlayerIds" to favoritePlayerIds.take(30),
            "savedMatchIds" to savedMatchIds.take(50),
            "preferredLanguage" to if (preferredLanguage in listOf("ar", "en")) preferredLanguage else "ar",
            "darkMode" to darkMode,
            "goalAlerts" to goalAlerts,
            "kickoffAlerts" to kickoffAlerts,
            "redCardAlerts" to redCardAlerts,
            "breakingNewsAlerts" to breakingNewsAlerts,
            "transferAlerts" to transferAlerts,
            "proPlan" to "FREE",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "GOAL",
    val matchId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "MODERATOR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EditorialNewsArticle(
    @DocumentId val id: String = "",
    val title: String = "",
    val summary: String = "",
    val category: String = "GLOBAL",
    val leagueTag: String = "ALL",
    val imageUrl: String? = null,
    val sourceName: String = "GOALZONE",
    val sourceUrl: String? = null,
    val breakingNews: Boolean = false,
    val published: Boolean = true,
    val authorId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransferItem(
    @DocumentId val id: String = "",
    val playerName: String = "",
    val fromClub: String = "",
    val toClub: String = "",
    val fee: String = "",
    val status: String = "RUMOR",
    val contractInfo: String? = null,
    val notes: String? = null,
    val published: Boolean = true,
    val authorId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SponsorAd(
    @DocumentId val id: String = "",
    val sponsorName: String = "",
    val headline: String = "",
    val ctaLabel: String = "",
    val targetUrl: String = "",
    val active: Boolean = true,
    val authorId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetType: String = "MATCH",
    val targetId: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plan: String = "PRO_MONTHLY",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
