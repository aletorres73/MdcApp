package com.mdcapp.ui.viewmodels.invoices

import androidx.compose.ui.platform.UriHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.domain.entities.BillingComments
import com.mdcapp.domain.entities.BillingModel
import com.mdcapp.domain.entities.BuyOrderModel
import com.mdcapp.domain.entities.FactoryModel
import com.mdcapp.domain.entities.MovementMethod
import com.mdcapp.domain.entities.MovementStatus
import com.mdcapp.domain.entities.PaymentCondition
import com.mdcapp.domain.entities.PaymentRegisterModel
import com.mdcapp.domain.entities.recalculate
import com.mdcapp.domain.repositories.IStorageRepository
import com.mdcapp.domain.repositories.OrderRepository
import com.mdcapp.domain.service.AnalyticsService
import com.mdcapp.domain.usescases.invoiceusecase.InvoiceUseCase
import com.mdcapp.domain.usescases.ordersusescases.BuyOrderUseCase
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DetailInvoiceViewModel(
    invoiceNumber: String,
    private val observeInvoiceUseCase: InvoiceUseCase.ObserveInvoice,
    private val getBuyOrderUseCase: BuyOrderUseCase.GetBuyOrderById,
    private val getPaymentConditionUseCase: InvoiceUseCase.GetPaymentCondition,
    private val updateInvoiceUseCase: InvoiceUseCase.UpdateInvoice,
    private val observePaymentsRegisterUseCase: InvoiceUseCase.ObservePaymentsByInvoice,
    private val addPaymentToRegisterUseCase: BuyOrderUseCase.AddPaymentToRegister,
    private val deletePaymentFromRegisterUseCase: BuyOrderUseCase.DeletePaymentFromRegister,
    private val getLastIdPaymentUseCase: BuyOrderUseCase.GetLastIdPaymentFromRegister,
    private val deleteInvoiceUseCase: InvoiceUseCase.DeleteInvoice,
    private val analytics: AnalyticsService,
    private val storageRepository: IStorageRepository,
    private val orderRepository: OrderRepository,
    private val observeBuyOrdersByClientUseCase: BuyOrderUseCase.ObserveBuyOrdersByClient
) : ViewModel() {

    private val _state = MutableStateFlow(UiState(invoiceNumber = invoiceNumber))
    val state = _state.asStateFlow()

    private var clientOrdersJob: kotlinx.coroutines.Job? = null

    private fun observeClientOrders(clientId: String) {
        if (clientId.isBlank() || clientOrdersJob != null) return
        clientOrdersJob = observeBuyOrdersByClientUseCase(clientId)
            .onEach { orders ->
                _state.update { it.copy(clientOrders = orders) }
            }
            .catch { e ->
                Napier.e("Error observing client buy orders", e)
            }
            .launchIn(viewModelScope)
    }

    data class UiState(
        val invoiceNumber: String = "",
        val isLoading: Boolean = false,
        val isProcessingPayment: Boolean = false,
        val isDeleted: Boolean = false,
        val billing: BillingModel = BillingModel(),
        val buyOrder: BuyOrderModel = BuyOrderModel(),
        val error: String? = null,
        val paymentConditionList: List<PaymentCondition> = emptyList(),
        val message: String? = null,
        val payments: List<PaymentRegisterModel> = emptyList(),
        val resolvedDocumentUrl: String = "",
        val factories: List<FactoryModel> = emptyList(),
        val selectedFactory: FactoryModel? = null,
        val selectedBranch: String = "",
        val clientOrders: List<BuyOrderModel> = emptyList()
    )

    init {
        analytics.logScreenView("DetailInvoice", invoiceNumber)
        loadData(invoiceNumber)
        loadFactories()
    }

    private fun loadFactories() {
        viewModelScope.launch {
            try {
                val list = orderRepository.getFactories()
                val currentBrand = _state.value.billing.brand
                val currentFactory = list.find { it.name.equals(currentBrand, ignoreCase = true) }
                _state.update {
                    it.copy(
                        factories = list,
                        selectedFactory = currentFactory ?: it.selectedFactory,
                        selectedBranch = it.selectedBranch.ifEmpty { _state.value.billing.branch }
                    )
                }
            } catch (e: Exception) {
                Napier.e("Error loading factories in DetailInvoiceViewModel", e)
            }
        }
    }

    fun onFactorySelected(factory: FactoryModel) {
        viewModelScope.launch {
            val defaultBranch = factory.branchList.firstOrNull() ?: ""
            _state.update {
                it.copy(
                    selectedFactory = factory,
                    selectedBranch = defaultBranch
                )
            }
            try {
                val conditions =
                    getPaymentConditionUseCase(factory.name, _state.value.buyOrder.factory)
                _state.update { it.copy(paymentConditionList = conditions) }
            } catch (e: Exception) {
                Napier.e("Error loading conditions for selected factory", e)
            }
        }
    }

    fun onBranchSelected(branch: String) {
        _state.update { it.copy(selectedBranch = branch) }
    }

    /** SECUENCIA: Billing → BuyOrder */
    private fun loadData(invoiceNumber: String) {
        observeInvoiceUseCase(invoiceNumber)
            .onEach { billing ->
                if (billing.billingNumber.isEmpty()) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "No se encontró la factura"
                        )
                    }
                    return@onEach
                }

                if (billing.clientId.isNotEmpty()) {
                    observeClientOrders(billing.clientId)
                }

                // Cargar BuyOrder solo si existe orderId y cambia o si aún no se tiene
                if (billing.orderId.isNotEmpty()) {
                    if (_state.value.buyOrder.id != billing.orderId) {
                        viewModelScope.launch {
                            try {
                                val buyOrder = getBuyOrderUseCase(billing.clientId, billing.orderId)
                                _state.update { it.copy(buyOrder = buyOrder) }

                                // Si aún no tenemos condiciones, intentar cargarlas con la fábrica del pedido
                                if (_state.value.paymentConditionList.isEmpty()) {
                                    val paymentConditions =
                                        getPaymentConditionUseCase(billing.brand, buyOrder.factory)
                                    _state.update { it.copy(paymentConditionList = paymentConditions) }
                                }
                            } catch (e: Exception) {
                                Napier.e("Error loading BuyOrder or Conditions", e)
                            }
                        }
                    } else if (_state.value.paymentConditionList.isEmpty()) {
                        // Si ya tenemos el BuyOrder pero no las condiciones
                        viewModelScope.launch {
                            try {
                                val paymentConditions = getPaymentConditionUseCase(
                                    billing.brand,
                                    _state.value.buyOrder.factory
                                )
                                _state.update { it.copy(paymentConditionList = paymentConditions) }
                            } catch (e: Exception) {
                                Napier.e("Error loading PaymentConditions", e)
                            }
                        }
                    }
                } else if (_state.value.paymentConditionList.isEmpty()) {
                    // Factura sin pedido: cargar condiciones usando solo la marca
                    viewModelScope.launch {
                        try {
                            val paymentConditions = getPaymentConditionUseCase(billing.brand, "")
                            _state.update { it.copy(paymentConditionList = paymentConditions) }
                        } catch (e: Exception) {
                            Napier.e("Error loading PaymentConditions for direct invoice", e)
                        }
                    }
                }

                val updatedBilling = billing.recalculate()

                // Silent Sync: Si el estado cambia por el paso del tiempo, sincronizar con Firestore
                if (updatedBilling.stateBilling != billing.stateBilling) {
                    viewModelScope.launch {
                        updateInvoiceUseCase(
                            updatedBilling.clientId,
                            updatedBilling.orderId,
                            updatedBilling.billingNumber,
                            updatedBilling
                        )
                    }
                }

                val matchedFactory = _state.value.factories.find {
                    it.name.equals(
                        updatedBilling.brand,
                        ignoreCase = true
                    )
                }
                _state.update {
                    it.copy(
                        billing = updatedBilling,
                        selectedFactory = matchedFactory ?: it.selectedFactory,
                        selectedBranch = it.selectedBranch.ifEmpty { updatedBilling.branch },
                        isLoading = false
                    )
                }
                if (updatedBilling.documentUrl.isNotEmpty()) {
                    resolveDocumentUrl(updatedBilling.documentUrl)
                }
                Napier.d("DetailInvoiceViewModel --- reactive billing update: $billing")
            }.launchIn(viewModelScope)

        observePaymentsRegisterUseCase(invoiceNumber)
            .onEach { payments ->
                _state.update { it.copy(payments = payments) }
            }.launchIn(viewModelScope)
    }

    private fun resolveDocumentUrl(docPath: String) {
        if (docPath.startsWith("http://") || docPath.startsWith("https://")) {
            _state.update { it.copy(resolvedDocumentUrl = docPath) }
        } else {
            viewModelScope.launch {
                try {
                    val fullUrl = storageRepository.getDownloadUrl(docPath)
                    if (fullUrl.isNotEmpty()) {
                        _state.update { it.copy(resolvedDocumentUrl = fullUrl) }
                    }
                } catch (e: Exception) {
                    Napier.e("Error resolving document URL for $docPath", e)
                }
            }
        }
    }

    fun openDocument(uriHandler: UriHandler) {
        val currentUrl = _state.value.resolvedDocumentUrl
        val docPath = _state.value.billing.documentUrl

        if (currentUrl.startsWith("http://") || currentUrl.startsWith("https://")) {
            try {
                uriHandler.openUri(currentUrl)
            } catch (e: Exception) {
                Napier.e("Error opening URI: $currentUrl", e)
            }
        } else if (docPath.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    val resolved =
                        if (docPath.startsWith("http://") || docPath.startsWith("https://")) {
                            docPath
                        } else {
                            storageRepository.getDownloadUrl(docPath)
                        }

                    if (resolved.startsWith("http://") || resolved.startsWith("https://")) {
                        _state.update { it.copy(resolvedDocumentUrl = resolved) }
                        try {
                            uriHandler.openUri(resolved)
                        } catch (e: Exception) {
                            Napier.e("Error opening resolved URI: $resolved", e)
                        }
                    } else {
                        Napier.w("Invalid resolved URL for document: $resolved")
                    }
                } catch (e: Exception) {
                    Napier.e("Error fetching download URL on demand for $docPath", e)
                }
            }
        }
    }

    fun updateSelectedPaymentCondition(condition: PaymentCondition) {
        viewModelScope.launch {
            val current = _state.value.billing

            val updated = current.copy(
                expectedDiscount = condition.discount,
                paymentCondition = condition.paymentName
            ).recalculate(condition)

            _state.update {
                it.copy(billing = updated)
            }

            saveBilling()
        }
    }


    fun updateDeliveryDate(newDate: Long) {
        val current = _state.value

        val condition = current.paymentConditionList
            .find { it.paymentName == current.billing.paymentCondition }

        val updated = current.billing
            .copy(deliveryDate = newDate)
            .recalculate(condition)

        _state.update {
            it.copy(billing = updated)
        }

        saveBilling()

        Napier.d("DetailInvoiceViewModel --- on updateDeliveryDate: $updated")
    }

    fun registerMovement(
        amount: Double,
        notes: String,
        method: MovementMethod,
        date: Long = System.currentTimeMillis()
    ) {
        if (_state.value.isProcessingPayment) return

        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true) }
            val current = _state.value

            try {
                // 1. Get Last ID
                val lastId = getLastIdPaymentUseCase()
                val nextId = lastId + 1

                // 2. Create Payment Register
                val now = System.currentTimeMillis()
                val movementDate = if (date > 0) date else now

                val paymentRegister = PaymentRegisterModel(
                    id = nextId,
                    clientId = current.billing.clientId,
                    branch = current.billing.brand,
                    date = movementDate,
                    clientName = current.billing.clientName,
                    documentNumber = current.billing.billingNumber,
                    type = current.billing.type.ifEmpty { "Factura" },
                    total = amount,
                    notes = notes,
                    method = method.name,
                    status = MovementStatus.PENDIENTE.name,
                    isVirtual = method.isVirtual
                )

                // 3. Save Movement
                val registerResult = addPaymentToRegisterUseCase(paymentRegister)

                if (registerResult) {
                    analytics.logEvent(
                        "register_movement_success", mapOf(
                            "amount" to amount,
                            "method" to method.name
                        )
                    )
                    // 4. Update Billing payed total (sum all existing + new)
                    val totalPayed = (current.payments + paymentRegister).sumOf { it.total }
                    val updatedBilling = current.billing.copy(
                        payed = totalPayed
                    ).recalculate()

                    _state.update {
                        it.copy(
                            billing = updatedBilling,
                            message = "Movimiento registrado",
                            isProcessingPayment = false
                        )
                    }
                    saveBilling()
                } else {
                    _state.update {
                        it.copy(
                            message = "Error al registrar el movimiento",
                            isProcessingPayment = false
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("Error registering movement", e)
                _state.update {
                    it.copy(
                        message = "Error: ${e.message}",
                        isProcessingPayment = false
                    )
                }
            }
        }
    }

    fun reconcileMovement(payment: PaymentRegisterModel) {
        if (_state.value.isProcessingPayment) return

        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true) }
            try {
                val updated = payment.copy(
                    status = MovementStatus.IMPUTADO.name,
                    reconciliationDate = System.currentTimeMillis(),
                    confirmationTimestamp = System.currentTimeMillis()
                )
                val result = addPaymentToRegisterUseCase(updated)
                if (result) {
                    _state.update {
                        it.copy(
                            message = "Movimiento conciliado",
                            isProcessingPayment = false
                        )
                    }
                    saveBilling()
                } else {
                    _state.update {
                        it.copy(
                            message = "Error al conciliar",
                            isProcessingPayment = false
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        message = "Error: ${e.message}",
                        isProcessingPayment = false
                    )
                }
            }
        }
    }

    fun editPayment(
        originalPayment: PaymentRegisterModel,
        newAmount: Double,
        newNotes: String,
        newMethod: MovementMethod,
        newDate: Long
    ) {
        if (_state.value.isProcessingPayment) return

        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true) }
            val current = _state.value

            try {
                val updatedPayment = originalPayment.copy(
                    total = newAmount,
                    notes = newNotes,
                    method = newMethod.name,
                    isVirtual = newMethod.isVirtual,
                    date = newDate
                )

                // 1. Update Payment in Firestore
                val registerResult = addPaymentToRegisterUseCase(updatedPayment)

                if (registerResult) {
                    // 2. Recalculate total payed from ALL payments to ensure precision
                    val allPayments = current.payments.map {
                        if (it.id == originalPayment.id) updatedPayment else it
                    }
                    val totalPayed = allPayments.sumOf { it.total }

                    // 3. Update Billing
                    val updatedBilling = current.billing.copy(
                        payed = totalPayed
                    ).recalculate()

                    _state.update {
                        it.copy(
                            billing = updatedBilling,
                            message = "Movimiento actualizado",
                            isProcessingPayment = false
                        )
                    }
                    saveBilling()
                } else {
                    _state.update {
                        it.copy(
                            message = "Error al actualizar el movimiento",
                            isProcessingPayment = false
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("Error editing movement", e)
                _state.update {
                    it.copy(
                        message = "Error: ${e.message}",
                        isProcessingPayment = false
                    )
                }
            }
        }
    }

    fun deletePayment(payment: PaymentRegisterModel) {
        if (_state.value.isProcessingPayment) return

        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true) }
            val current = _state.value

            try {
                // 1. Delete Payment in Firestore
                val deleteResult = deletePaymentFromRegisterUseCase(payment.id)

                if (deleteResult) {
                    analytics.logEvent(
                        "delete_movement_success", mapOf(
                            "amount" to payment.total,
                            "method" to payment.method
                        )
                    )

                    // 2. Recalculate total payed from ALL payments excluding the deleted one
                    val allPayments = current.payments.filter { it.id != payment.id }
                    val totalPayed = allPayments.sumOf { it.total }

                    // 3. Update Billing
                    val updatedBilling = current.billing.copy(
                        payed = totalPayed
                    ).recalculate()

                    _state.update {
                        it.copy(
                            billing = updatedBilling,
                            message = "Movimiento eliminado",
                            isProcessingPayment = false
                        )
                    }
                    saveBilling()
                } else {
                    _state.update {
                        it.copy(
                            message = "Error al eliminar el movimiento",
                            isProcessingPayment = false
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("Error deleting movement", e)
                _state.update {
                    it.copy(
                        message = "Error: ${e.message}",
                        isProcessingPayment = false
                    )
                }
            }
        }
    }

    fun addComment(text: String) {
        val now = System.currentTimeMillis()

        val newComment = BillingComments(text, now)
        val current = _state.value
        val updated = current.billing.copy(
            comments = current.billing.comments + newComment
        )

        _state.update { it.copy(billing = updated) }
        saveBilling()
    }

    fun updateState(newState: String) {
        val current = _state.value
        val updated = current.billing.copy(stateBilling = newState)
        _state.update { it.copy(billing = updated) }
        saveBilling()
    }

    fun updateInvoiceDetails(
        newBillingNumber: String,
        newType: String,
        newTotal: Double,
        newBrand: String,
        newBranch: String,
        newLoadDate: Long,
        newDeliveryDate: Long,
        newOrderId: String? = null
    ) {
        val current = _state.value
        val condition = current.paymentConditionList
            .find { it.paymentName == current.billing.paymentCondition }

        val finalOrderId = newOrderId ?: current.billing.orderId

        val updatedBilling = current.billing.copy(
            billingNumber = newBillingNumber.ifBlank { current.billing.billingNumber },
            type = newType.ifBlank { current.billing.type },
            total = newTotal,
            brand = newBrand,
            branch = newBranch,
            loadDate = if (newLoadDate > 0) newLoadDate else current.billing.loadDate,
            deliveryDate = if (newDeliveryDate > 0) newDeliveryDate else current.billing.deliveryDate,
            orderId = finalOrderId
        ).recalculate(condition)

        val matchedFactory = current.factories.find { it.name.equals(newBrand, ignoreCase = true) }
        val matchedOrder = current.clientOrders.find { it.id == finalOrderId } ?: current.buyOrder

        _state.update {
            it.copy(
                billing = updatedBilling,
                buyOrder = if (finalOrderId.isEmpty()) BuyOrderModel() else matchedOrder,
                selectedFactory = matchedFactory ?: it.selectedFactory,
                selectedBranch = newBranch
            )
        }

        saveBilling()
        Napier.d("DetailInvoiceViewModel --- on updateInvoiceDetails: $updatedBilling")
    }

    fun deleteInvoice() {
        if (_state.value.payments.isNotEmpty()) {
            _state.update { it.copy(message = "No se puede eliminar una factura con movimientos en su historial") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val docUrl = _state.value.billing.documentUrl
            if (docUrl.isNotEmpty()) {
                try {
                    storageRepository.deleteFile(docUrl)
                } catch (e: Exception) {
                    Napier.e("Error deleting document from storage: $docUrl", e)
                }
            }

            val result = deleteInvoiceUseCase(_state.value.invoiceNumber)
            if (result) {
                _state.update { it.copy(isDeleted = true, isLoading = false) }
            } else {
                _state.update {
                    it.copy(
                        message = "Error al eliminar factura",
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun saveBilling() {
        viewModelScope.launch {
            val billing = _state.value.billing.copy(timeStamp = System.currentTimeMillis())
            val result = updateInvoiceUseCase(
                billing.clientId,
                billing.orderId,
                billing.billingNumber,
                billing
            )

            _state.update {
                it.copy(
                    billing = billing,
                    message = if (result) "Actualizado" else "Error al guardar"
                )
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}

