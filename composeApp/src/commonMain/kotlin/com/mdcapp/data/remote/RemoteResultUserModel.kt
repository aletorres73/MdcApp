package com.mdcapp.data.remote

import com.mdcapp.domain.entities.PaymentEntry
import com.mdcapp.domain.entities.UserModel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteResultUserModel(
    val uid: String = "",
    val name: String = "",
    val lastName: String = "",
    val email: String = "",
    val isNewUser: Boolean = true,
    val subscriptionExpiresAt: Long = 0L,
    val isManuallyEnabled: Boolean = false,
    val isEmailVerified: Boolean = false,
    val paymentHistory: List<RemoteResultPaymentEntry> = emptyList(),
    @SerialName("searchTerms") val searchTerms: List<String> = emptyList(),
    val appType: String = ""
)

@Serializable
data class RemoteResultPaymentEntry(
    val date: Long = 0L,
    val amount: Double = 0.0,
    val status: String = "PENDIENTE",
    val transactionRef: String = "",
    val receiptRef: String = "",
    val fileHash: String = "",
    val paymentInfoId: String = "",
    val paymentId: Long = 0L,
    val reason: String? = null,
    val planTier: String = "",
    val billingCycle: String = "MONTHLY"
)

fun RemoteResultUserModel.toDomain() = UserModel(
    uid = uid,
    name = name,
    lastName = lastName,
    email = email,
    isNewUser = isNewUser,
    subscriptionExpiresAt = subscriptionExpiresAt,
    isManuallyEnabled = isManuallyEnabled,
    isEmailVerified = isEmailVerified,
    paymentHistory = paymentHistory.map { it.toDomain() },
    searchTerms = searchTerms,
    appType = appType
)

fun UserModel.toRemote() = RemoteResultUserModel(
    uid = uid,
    name = name,
    lastName = lastName,
    email = email,
    isNewUser = isNewUser,
    subscriptionExpiresAt = subscriptionExpiresAt,
    isManuallyEnabled = isManuallyEnabled,
    isEmailVerified = isEmailVerified,
    paymentHistory = paymentHistory.map { it.toRemote() },
    searchTerms = searchTerms,
    appType = appType
)

fun RemoteResultPaymentEntry.toDomain() = PaymentEntry(
    date = date,
    amount = amount,
    status = status,
    transactionRef = transactionRef,
    receiptRef = receiptRef,
    fileHash = fileHash,
    paymentInfoId = paymentInfoId,
    paymentId = paymentId,
    reason = reason,
    planTier = planTier,
    billingCycle = billingCycle
)

fun PaymentEntry.toRemote() = RemoteResultPaymentEntry(
    date = date,
    amount = amount,
    status = status,
    transactionRef = transactionRef,
    receiptRef = receiptRef,
    fileHash = fileHash,
    paymentInfoId = paymentInfoId,
    paymentId = paymentId,
    reason = reason,
    planTier = planTier,
    billingCycle = billingCycle
)
