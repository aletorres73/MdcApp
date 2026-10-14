package com.mdcapp.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.data.service.UserService
import com.mdcapp.domain.entities.PaymentEntry
import com.mdcapp.domain.entities.PaymentInfo
import com.mdcapp.domain.entities.UserModel
import com.mdcapp.domain.repositories.IStorageRepository
import com.mdcapp.domain.service.UsageQuotaService
import com.mdcapp.domain.service.UsageStats
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SubscriptionViewModel(
    private val userService: UserService,
    private val quotaService: UsageQuotaService,
    private val storageRepository: IStorageRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState = _uiState.asStateFlow()

    init {
        observeUserProfile()
        observePaymentRequests()
        fetchPaymentInfo()
    }

    private fun observePaymentRequests() {
        viewModelScope.launch {
            userService.observePaymentRequests().collectLatest { requests ->
                _uiState.update { it.copy(paymentRequests = requests) }
            }
        }
    }

    private fun observeUserProfile() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            userService.observeUserProfile().collectLatest { profile ->
                val stats = quotaService.getUsageStats()
                _uiState.value = _uiState.value.copy(
                    userProfile = profile,
                    usageStats = stats,
                    isLoading = false
                )
            }
        }
    }

    fun fetchPaymentInfo() {
        viewModelScope.launch {
            try {
                val info = userService.getPaymentInfo()
                _uiState.value = _uiState.value.copy(paymentInfo = info)
            } catch (e: Exception) {
                println("⚠️ Error al obtener datos de pago: ${e.message}")
            }
        }
    }

    fun uploadReceipt(
        fileBytes: ByteArray,
        mimeType: String,
        fileName: String,
        amount: Double = 0.0,
        planTier: String = "",
        billingCycle: String = "MONTHLY"
    ) {
        val paymentInfo = _uiState.value.paymentInfo ?: PaymentInfo()
        viewModelScope.launch {
            println("SubscriptionViewModel: uploadReceipt iniciado -> fileName=$fileName, amount=$amount, plan=$planTier")
            _uiState.value =
                _uiState.value.copy(isUploading = true, uploadSuccess = false, error = null)
            try {
                val path = userService.uploadReceipt(
                    fileBytes = fileBytes,
                    paymentInfo = paymentInfo,
                    mimeType = mimeType,
                    amount = amount,
                    planTier = planTier,
                    billingCycle = billingCycle
                )
                println("SubscriptionViewModel: uploadReceipt resultado path=$path")
                if (path.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        uploadSuccess = true,
                        message = "Comprobante subido correctamente. Tu pago se encuentra en proceso de validación."
                    )
                    refreshStats()
                } else {
                    println("SubscriptionViewModel: uploadReceipt path vacio")
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        error = "Error al subir comprobante. Intente nuevamente."
                    )
                }
            } catch (e: Exception) {
                println("SubscriptionViewModel: uploadReceipt error -> ${e.message}")
                e.printStackTrace()
                _uiState.value = _uiState.value.copy(
                    isUploading = false,
                    error = "Error al subir comprobante: ${e.message}"
                )
            }
        }
    }

    fun simulateExpiredQuota() {
        val user = _uiState.value.userProfile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val updated = user.copy(
                    subscriptionExpiresAt = 1000L,
                    isManuallyEnabled = false
                )
                userService.saveUserProfile(updated)
                _uiState.value = _uiState.value.copy(
                    message = "Simulación activada: Cuota vencida.",
                    isLoading = false
                )
                refreshStats()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error al simular cuota vencida: ${e.message}",
                    isLoading = false
                )
            }
        }
    }

    fun simulateRestoreTrial() {
        val user = _uiState.value.userProfile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000L
                val updated = user.copy(
                    subscriptionExpiresAt = System.currentTimeMillis() + thirtyDaysMs,
                    isManuallyEnabled = false
                )
                userService.saveUserProfile(updated)
                _uiState.value = _uiState.value.copy(
                    message = "Prueba Pro de 30 días restablecida.",
                    isLoading = false
                )
                refreshStats()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error al restablecer prueba: ${e.message}",
                    isLoading = false
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(uploadSuccess = false, error = null, message = null)
    }

    fun refreshStats() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val stats = quotaService.getUsageStats()
            _uiState.value = _uiState.value.copy(
                usageStats = stats,
                isLoading = false
            )
        }
    }

    fun openReceiptViewer(payment: PaymentEntry) {
        _uiState.update {
            it.copy(
                selectedPaymentReceipt = payment,
                isFetchingReceiptUrl = true,
                receiptUrl = null,
                receiptError = null
            )
        }
        viewModelScope.launch {
            try {
                if (payment.receiptRef.isNotBlank()) {
                    val url = storageRepository.getDownloadUrl(payment.receiptRef)
                    _uiState.update { it.copy(isFetchingReceiptUrl = false, receiptUrl = url) }
                } else {
                    _uiState.update {
                        it.copy(
                            isFetchingReceiptUrl = false,
                            receiptError = "El pago no contiene un comprobante adjunto válido."
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("Error fetching receipt URL for ${payment.receiptRef}", e)
                _uiState.update {
                    it.copy(
                        isFetchingReceiptUrl = false,
                        receiptError = "Error al obtener el enlace del comprobante."
                    )
                }
            }
        }
    }

    fun closeReceiptViewer() {
        _uiState.update {
            it.copy(
                selectedPaymentReceipt = null,
                isFetchingReceiptUrl = false,
                receiptUrl = null,
                receiptError = null
            )
        }
    }
}

data class SubscriptionUiState(
    val userProfile: UserModel? = null,
    val paymentRequests: List<PaymentEntry> = emptyList(),
    val usageStats: UsageStats? = null,
    val paymentInfo: PaymentInfo? = null,
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val uploadSuccess: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val selectedPaymentReceipt: PaymentEntry? = null,
    val isFetchingReceiptUrl: Boolean = false,
    val receiptUrl: String? = null,
    val receiptError: String? = null
)
