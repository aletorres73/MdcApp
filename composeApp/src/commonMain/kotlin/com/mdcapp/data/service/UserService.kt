package com.mdcapp.data.service

import com.mdcapp.data.remote.RemoteResultPaymentEntry
import com.mdcapp.data.remote.RemoteResultUserModel
import com.mdcapp.data.remote.toDomain
import com.mdcapp.data.remote.toRemote
import com.mdcapp.domain.config.AppConfig
import com.mdcapp.domain.entities.PaymentEntry
import com.mdcapp.domain.entities.PaymentInfo
import com.mdcapp.domain.entities.UserModel
import com.mdcapp.domain.repositories.IDatabaseRepository
import com.mdcapp.domain.repositories.IStorageRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class UserService(
    private val db: IDatabaseRepository,
    private val storage: IStorageRepository,
    private val authService: AuthService
) {
    private val userId: String?
        get() = authService.currentUser?.uid

    private val userPath
        get() = userId?.let { "users/$it" }

    suspend fun isEmailRegistered(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isBlank()) return false
        return try {
            val query = com.mdcapp.domain.repositories.DatabaseQuery(
                filters = listOf(
                    com.mdcapp.domain.repositories.Filter(
                        field = "email",
                        operator = "EQUAL",
                        value = trimmed
                    )
                )
            )
            val users = db.getCollection("users", RemoteResultUserModel.serializer(), query)
            val exists = users.isNotEmpty()
            println("🔍 [MDC_SESSION] UserService.isEmailRegistered('$trimmed') -> $exists (found ${users.size} docs)")
            exists
        } catch (e: Exception) {
            println("⚠️ [MDC_SESSION] Error checking if email exists in Firestore: ${e.message}")
            false
        }
    }

    suspend fun getPaymentInfo(): PaymentInfo {
        return try {
            val config = db.getDocument(
                "appConfig/${AppConfig.APP_VARIANT}/subscription_config/current",
                com.mdcapp.domain.entities.RemoteSubscriptionConfig.serializer()
            )
            val info = config?.paymentInfo
            PaymentInfo(
                id = "current",
                alias = info?.alias ?: "",
                cbu = info?.cbu ?: "",
                titular = info?.titular ?: "",
                amount = 0.0,
                supportEmail = info?.supportEmail ?: ""
            )
        } catch (e: Exception) {
            println("Error fetching payment info: ${e.message}")
            PaymentInfo()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeUserProfile(): Flow<UserModel?> {
        return authService.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid ?: userId
            val path = uid?.let { "users/$it" }
            println("🔑 [MDC_SESSION] UserService.observeUserProfile() -> userId: $uid, path: $path")
            if (path == null) {
                println("⚠️ [MDC_SESSION] UserService.observeUserProfile() path is null, emitting null")
                return@flatMapLatest flowOf(null)
            }
            db.observeDocument(path, RemoteResultUserModel.serializer())
                .map { doc ->
                    val remoteUser: RemoteResultUserModel? = doc
                    val profile: UserModel? = remoteUser?.toDomain()
                    println("🔑 [MDC_SESSION] UserService.observeUserProfile emission -> email: ${profile?.email}, raw appType: '${remoteUser?.appType}', domain appType: '${profile?.appType}', expiresAt: ${profile?.subscriptionExpiresAt}")
                    profile
                }
        }
    }

    suspend fun getUserProfile(): UserModel? {
        val uid = userId
        val path = userPath
        println("🔑 [MDC_SESSION] UserService.getUserProfile() called -> userId: $uid, path: $path")
        if (path == null) return null
        return try {
            val data = db.getDocument(path, RemoteResultUserModel.serializer())
            val profile = data?.toDomain() ?: UserModel(
                uid = userId ?: "",
                email = authService.currentUser?.email ?: "",
                appType = ""
            )
            println("🔑 [MDC_SESSION] UserService.getUserProfile() success -> email: ${profile.email}, raw appType: '${data?.appType}', final appType: '${profile.appType}'")
            profile
        } catch (e: Exception) {
            println("❌ [MDC_SESSION] Error fetching user profile: ${e.message}")
            e.printStackTrace()
            null
        }
    }

    suspend fun saveUserProfile(user: UserModel) {
        val id = user.uid.ifEmpty { userId } ?: return
        val path = "users/$id"
        db.setDocument(path, user.copy(uid = id).toRemote(), RemoteResultUserModel.serializer())
    }

    fun observePaymentRequests(): Flow<List<PaymentEntry>> {
        val id = userId ?: return flowOf(emptyList())
        return db.observeCollection(
            "users/$id/paymentRequests",
            RemoteResultPaymentEntry.serializer()
        ).map { requests ->
            requests.map { it.toDomain() }.sortedByDescending { it.date }
        }
    }

    suspend fun uploadReceipt(
        fileBytes: ByteArray,
        paymentInfo: PaymentInfo,
        mimeType: String = "image/jpeg",
        amount: Double = 0.0,
        planTier: String = "",
        billingCycle: String = "MONTHLY"
    ): String {
        val id = userId ?: return ""
        val timestamp = System.currentTimeMillis()
        val extension = if (mimeType.contains("pdf", ignoreCase = true)) "pdf" else "jpg"
        val fileName = "receipts/$id/$timestamp.$extension"
        val finalAmount = if (amount > 0) amount else paymentInfo.amount

        val newPayment = PaymentEntry(
            date = timestamp,
            amount = finalAmount,
            status = "PENDIENTE",
            receiptRef = fileName,
            paymentInfoId = paymentInfo.id,
            paymentId = timestamp,
            reason = "Comprobante enviado. En proceso de verificación automática...",
            planTier = planTier,
            billingCycle = billingCycle
        )

        val remotePayment = newPayment.toRemote()
        val paymentRequestPath = "users/$id/paymentRequests/$timestamp"
        db.setDocument(
            paymentRequestPath,
            remotePayment,
            RemoteResultPaymentEntry.serializer()
        )

        try {
            storage.uploadFile(fileName, fileBytes)
        } catch (error: Exception) {
            runCatching { db.deleteDocument(paymentRequestPath) }
            throw error
        }

        return fileName
    }
}
