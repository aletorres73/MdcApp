package com.mdcapp.ui.viewmodels.orders

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.domain.entities.ArticleOrderModel
import com.mdcapp.domain.entities.BuyOrderModel
import com.mdcapp.domain.entities.CatalogArticleModel
import com.mdcapp.domain.entities.ClientModel
import com.mdcapp.domain.entities.FactoryModel
import com.mdcapp.domain.entities.PaymentCondition
import com.mdcapp.domain.repositories.ICatalogArticleRepository
import com.mdcapp.domain.repositories.OrderRepository
import com.mdcapp.domain.service.AnalyticsService
import com.mdcapp.domain.service.QuotaCheckResult
import com.mdcapp.domain.service.UsageQuotaService
import com.mdcapp.domain.usescases.clientsusecase.GetClientsUseCase
import com.mdcapp.domain.usescases.ordersusescases.BuyOrderUseCase
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CreateOrderViewModel(
    private val saveOrderUseCase: BuyOrderUseCase.SaveOrder,
    private val updateOrderUseCase: BuyOrderUseCase.UpdateOrder,
    private val getBuyOrderByIdUseCase: BuyOrderUseCase.GetBuyOrderById,
    private val repository: OrderRepository,
    private val catalogRepository: ICatalogArticleRepository,
    private val getClientsUseCase: GetClientsUseCase,
    private val quotaService: UsageQuotaService,
    private val analytics: AnalyticsService
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    init {
        analytics.logScreenView("CreateOrder")
    }

    data class UiState(
        val isLoading: Boolean = false,
        val orderId: String? = null,
        val factories: List<FactoryModel> = emptyList(),
        val selectedFactory: FactoryModel? = null,
        val selectedSegment: String = "",
        val selectedCondition: PaymentCondition? = null,
        val clients: List<ClientModel> = emptyList(),
        val selectedClient: ClientModel? = null,
        val articles: List<ArticleOrderModel> = emptyList(),
        val comments: String = "",
        val loadedDate: Long = 0L,
        val isSuccess: Boolean = false,
        val error: String? = null,
        val quotaLimitReached: QuotaCheckResult.LimitReached? = null,
        // Dialog / BottomSheet state
        val catalogSuggestions: List<CatalogArticleModel> = emptyList(),
        val dialogArticleName: TextFieldValue = TextFieldValue(""),
        val dialogArticleVariant: TextFieldValue = TextFieldValue(""),
        val dialogArticleQuantity: String = "12",
        val dialogArticleBrand: TextFieldValue = TextFieldValue(""),
        val dialogArticlePrice: String = "",
        val dialogError: String? = null,
        val isDialogSuccess: Boolean = false
    )

    fun initData(clientId: String? = null, orderId: String? = null) {
        observeFactories()
        loadInitialData(clientId, orderId)
    }

    private fun observeFactories() {
        repository.observeFactories()
            .onEach { factories ->
                _state.update { state ->
                    val updatedSelectedFactory =
                        factories.find { it.name == state.selectedFactory?.name }
                    state.copy(
                        factories = factories,
                        selectedFactory = updatedSelectedFactory
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private fun loadInitialData(clientId: String? = null, orderId: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, orderId = orderId) }
            try {
                val clients = getClientsUseCase.getAll().filter { it.isActive }
                var selectedClient =
                    if (clientId != null) clients.find { it.clientId == clientId } else null

                if (orderId != null) {
                    val order = getBuyOrderByIdUseCase(clientId ?: "", orderId)
                    val factory = repository.getFactories().find { it.name == order.factory }
                    if (selectedClient == null) {
                        selectedClient = clients.find { it.clientId == order.clientId }
                    }

                    if (factory != null) {
                        observeCatalogForFactory(factory.name)
                    }

                    _state.update {
                        it.copy(
                            selectedClient = selectedClient,
                            selectedFactory = factory,
                            selectedSegment = order.branch,
                            articles = order.articles,
                            comments = order.comments,
                            loadedDate = order.loadedDate,
                            selectedCondition = factory?.paymentType?.find { it.paymentName == order.paymentCondition }
                        )
                    }
                }

                _state.update {
                    it.copy(
                        isLoading = false,
                        clients = clients,
                        selectedClient = selectedClient
                    )
                }
            } catch (e: Exception) {
                Napier.e("Error loading data for CreateOrder", e)
                _state.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun onClientSelected(client: ClientModel) {
        _state.update { it.copy(selectedClient = client) }
    }

    fun onFactorySelected(factory: FactoryModel) {
        _state.update {
            it.copy(
                selectedFactory = factory,
                selectedSegment = "",
                selectedCondition = null
            )
        }
        observeCatalogForFactory(factory.name)
    }

    private var catalogJob: kotlinx.coroutines.Job? = null

    private fun observeCatalogForFactory(factoryName: String) {
        catalogJob?.cancel()
        catalogJob = catalogRepository.observeArticlesByFactory(factoryName)
            .onEach { articles ->
                this.fullCatalog = articles
                filterCatalog(_state.value.dialogArticleName.text)
            }
            .launchIn(viewModelScope)
    }

    private var fullCatalog: List<CatalogArticleModel> = emptyList()
    private var searchJob: kotlinx.coroutines.Job? = null

    private fun filterCatalog(query: String) {
        val factoryName = _state.value.selectedFactory?.name ?: ""
        if (query.isBlank()) {
            _state.update { it.copy(catalogSuggestions = emptyList()) }
            return
        }

        searchJob?.cancel()
        searchJob = catalogRepository.searchArticles(factoryName, query)
            .onEach { suggestions ->
                _state.update { it.copy(catalogSuggestions = suggestions) }
            }
            .launchIn(viewModelScope)
    }

    fun onSegmentSelected(segment: String) {
        _state.update { it.copy(selectedSegment = segment) }
    }

    fun onConditionSelected(condition: PaymentCondition?) {
        _state.update { it.copy(selectedCondition = condition) }
    }

    fun addArticle(
        name: String,
        variant: String,
        quantity: Int,
        brand: String,
        price: Double
    ) {
        val isValid = name.isNotBlank() && variant.isNotBlank() && quantity > 0

        if (isValid) {
            val newArticle = ArticleOrderModel(
                name = name,
                variant = variant,
                quantity = quantity,
                brand = brand,
                price = price
            )

            viewModelScope.launch {
                _state.value.selectedFactory?.name?.let { factory ->
                    catalogRepository.saveOrUpdateArticle(
                        CatalogArticleModel(
                            name = name,
                            variant = variant,
                            factory = factory,
                            brand = brand,
                            price = price
                        )
                    )
                }
            }

            _state.update {
                it.copy(
                    articles = it.articles + newArticle,
                    isDialogSuccess = true,
                    dialogError = null
                )
            }
        } else {
            _state.update {
                it.copy(
                    isDialogSuccess = true,
                    dialogError = null
                )
            }
        }
    }

    fun addArticleAndContinue() {
        val currentState = _state.value
        val name = currentState.dialogArticleName.text
        val variant = currentState.dialogArticleVariant.text
        val brand = currentState.dialogArticleBrand.text
        val price = currentState.dialogArticlePrice.toDoubleOrNull() ?: 0.0
        val quantity = currentState.dialogArticleQuantity.toIntOrNull() ?: 0

        if (name.isBlank() || variant.isBlank() || quantity <= 0) {
            _state.update { it.copy(dialogError = "Complete todos los campos del artículo") }
            return
        }

        val newArticle = ArticleOrderModel(
            name = name,
            variant = variant,
            quantity = quantity,
            brand = brand,
            price = price
        )

        viewModelScope.launch {
            currentState.selectedFactory?.name?.let { factory ->
                catalogRepository.saveOrUpdateArticle(
                    CatalogArticleModel(
                        name = name,
                        variant = variant,
                        factory = factory,
                        brand = brand,
                        price = price
                    )
                )
            }
        }

        _state.update {
            it.copy(
                articles = it.articles + newArticle,
                dialogArticleVariant = TextFieldValue(""),
                dialogArticleBrand = TextFieldValue(""),
                dialogArticlePrice = "",
                dialogArticleQuantity = "12",
                dialogError = null,
                catalogSuggestions = emptyList()
            )
        }
    }

    fun resetDialog() {
        _state.update {
            it.copy(
                dialogArticleName = TextFieldValue(""),
                dialogArticleVariant = TextFieldValue(""),
                dialogArticleBrand = TextFieldValue(""),
                dialogArticlePrice = "",
                dialogArticleQuantity = "12",
                dialogError = null,
                isDialogSuccess = false,
                catalogSuggestions = emptyList()
            )
        }
    }

    fun onDialogNameChange(name: TextFieldValue) {
        val safeSelection = TextRange(
            name.selection.start.coerceIn(0, name.text.length),
            name.selection.end.coerceIn(0, name.text.length)
        )
        val safeName = name.copy(selection = safeSelection)
        _state.update { it.copy(dialogArticleName = safeName, dialogError = null) }
        filterCatalog(safeName.text)
    }

    fun onCatalogSuggestionSelected(suggestion: CatalogArticleModel) {
        _state.update {
            it.copy(
                dialogArticleName = TextFieldValue(
                    text = suggestion.name,
                    selection = TextRange(suggestion.name.length)
                ),
                dialogArticleVariant = TextFieldValue(
                    text = suggestion.variant,
                    selection = TextRange(suggestion.variant.length)
                ),
                dialogArticleBrand = TextFieldValue(
                    text = suggestion.brand,
                    selection = TextRange(suggestion.brand.length)
                ),
                dialogArticlePrice = if (suggestion.price > 0.0) suggestion.price.toString() else "",
                dialogError = null,
                catalogSuggestions = emptyList()
            )
        }
    }

    fun onDialogVariantChange(variant: TextFieldValue) {
        val safeSelection = TextRange(
            variant.selection.start.coerceIn(0, variant.text.length),
            variant.selection.end.coerceIn(0, variant.text.length)
        )
        _state.update {
            it.copy(
                dialogArticleVariant = variant.copy(selection = safeSelection),
                dialogError = null
            )
        }
    }

    fun onDialogBrandChange(brand: TextFieldValue) {
        val safeSelection = TextRange(
            brand.selection.start.coerceIn(0, brand.text.length),
            brand.selection.end.coerceIn(0, brand.text.length)
        )
        _state.update {
            it.copy(
                dialogArticleBrand = brand.copy(selection = safeSelection),
                dialogError = null
            )
        }
    }

    fun onDialogPriceChange(price: String) {
        _state.update { it.copy(dialogArticlePrice = price, dialogError = null) }
    }

    fun onDialogQuantityChange(quantity: String) {
        _state.update { it.copy(dialogArticleQuantity = quantity, dialogError = null) }
    }

    fun incrementQuantity() {
        val current = _state.value.dialogArticleQuantity.toIntOrNull() ?: 0
        _state.update { it.copy(dialogArticleQuantity = (current + 12).toString()) }
    }

    fun decrementQuantity() {
        val current = _state.value.dialogArticleQuantity.toIntOrNull() ?: 0
        val next = if (current >= 12) current - 12 else 0
        _state.update { it.copy(dialogArticleQuantity = next.toString()) }
    }

    fun removeArticle(index: Int) {
        _state.update {
            val newList = it.articles.toMutableList()
            newList.removeAt(index)
            it.copy(articles = newList)
        }
    }

    fun onCommentsChange(comments: String) {
        _state.update { it.copy(comments = comments) }
    }

    fun saveOrder() {
        val currentState = _state.value
        if (currentState.selectedClient == null || currentState.selectedFactory == null || currentState.articles.isEmpty()) {
            _state.update { it.copy(error = "Complete todos los campos obligatorios") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                // Verificar cuotas al crear un pedido nuevo
                if (currentState.orderId == null) {
                    val quotaCheck = quotaService.checkCanAddOrder()
                    if (quotaCheck is QuotaCheckResult.LimitReached) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                quotaLimitReached = quotaCheck
                            )
                        }
                        return@launch
                    }
                }

                val order = BuyOrderModel(
                    id = currentState.orderId ?: "",
                    clientId = currentState.selectedClient.clientId,
                    client = currentState.selectedClient.clientName,
                    factory = currentState.selectedFactory.name,
                    branch = currentState.selectedSegment,
                    articles = currentState.articles,
                    comments = currentState.comments,
                    loadedDate = if (currentState.orderId != null && currentState.loadedDate > 0L) currentState.loadedDate else System.currentTimeMillis(),
                    order = currentState.orderId ?: "",
                    paymentCondition = currentState.selectedCondition?.paymentName ?: "",
                    discount = currentState.selectedCondition?.discount ?: 0.0,
                    expirationDays = currentState.selectedCondition?.expiration ?: 0,
                    timeStamp = System.currentTimeMillis()
                )

                val success = if (currentState.orderId != null) {
                    updateOrderUseCase(currentState.selectedClient.clientId, order)
                } else {
                    saveOrderUseCase(currentState.selectedClient.clientId, order)
                }

                if (success) {
                    analytics.logEvent(
                        if (currentState.orderId != null) "update_order_success" else "create_order_success",
                        mapOf(
                            "client" to order.client,
                            "factory" to order.factory,
                            "articles_count" to order.articles.size
                        )
                    )
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                } else {
                    analytics.logEvent(
                        if (currentState.orderId != null) "update_order_failure" else "create_order_failure",
                        mapOf("reason" to "repository_error")
                    )
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Error al guardar el pedido"
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("Error saving order", e)
                analytics.logEvent("create_order_error", mapOf("error" to e.message))
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Error desconocido"
                    )
                }
            }
        }
    }

    fun clearQuotaDialog() {
        _state.update { it.copy(quotaLimitReached = null) }
    }
}
