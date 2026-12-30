package com.mdcapp.ui.viewmodels.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.domain.entities.CatalogArticleModel
import com.mdcapp.domain.entities.FactoryModel
import com.mdcapp.domain.repositories.ICatalogArticleRepository
import com.mdcapp.domain.repositories.OrderRepository
import com.mdcapp.domain.service.AnalyticsService
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class CatalogArticlesViewModel(
    private val catalogRepository: ICatalogArticleRepository,
    private val orderRepository: OrderRepository,
    private val analytics: AnalyticsService
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val articles: List<CatalogArticleModel> = emptyList(),
        val totalArticlesCount: Int = 0,
        val visibleLimit: Int = 15,
        val hasMorePages: Boolean = false,
        val factories: List<FactoryModel> = emptyList(),
        val selectedFactory: String = "",
        val searchQuery: String = "",
        val showAddEditDialog: Boolean = false,
        val editingArticle: CatalogArticleModel? = null,
        val articleToDelete: CatalogArticleModel? = null,
        val errorMessage: String? = null,
        val isSaving: Boolean = false
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _selectedFactoryFlow = MutableStateFlow("")
    private val _searchQueryFlow = MutableStateFlow("")
    private val _visibleLimitFlow = MutableStateFlow(15)

    init {
        analytics.logScreenView("CatalogArticles")
        observeFactories()
        observeArticles()
    }

    private fun observeFactories() {
        orderRepository.observeFactories()
            .onEach { factoryList ->
                _state.update { it.copy(factories = factoryList) }
            }
            .launchIn(viewModelScope)
    }

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeArticles() {
        combine(
            _selectedFactoryFlow,
            _searchQueryFlow.debounce(200L.milliseconds),
            _visibleLimitFlow
        ) { factory, query, limit ->
            Triple(factory, query, limit)
        }.flatMapLatest { (factory, query, limit) ->
            catalogRepository.searchArticles(factory = factory, query = query)
                .map { articlesList -> Triple(articlesList, articlesList.take(limit), limit) }
        }.onEach { (articlesList, paginated, limit) ->
            _state.update { currentState ->
                currentState.copy(
                    articles = paginated,
                    totalArticlesCount = articlesList.size,
                    visibleLimit = limit,
                    hasMorePages = articlesList.size > limit,
                    isLoading = false
                )
            }
        }.launchIn(viewModelScope)
    }

    fun onSearchQueryChanged(query: String) {
        _searchQueryFlow.value = query
        _visibleLimitFlow.value = 15
        _state.update { it.copy(searchQuery = query) }
    }

    fun onFactorySelected(factoryName: String) {
        val newFactory = if (_state.value.selectedFactory == factoryName) "" else factoryName
        _selectedFactoryFlow.value = newFactory
        _visibleLimitFlow.value = 15
        _state.update { it.copy(selectedFactory = newFactory) }
    }

    fun loadNextPage() {
        val currentState = _state.value
        if (!currentState.hasMorePages) return
        _visibleLimitFlow.update { it + 15 }
    }

    fun openAddArticleDialog() {
        _state.update {
            it.copy(
                showAddEditDialog = true,
                editingArticle = null,
                errorMessage = null
            )
        }
    }

    fun openEditArticleDialog(article: CatalogArticleModel) {
        _state.update {
            it.copy(
                showAddEditDialog = true,
                editingArticle = article,
                errorMessage = null
            )
        }
    }

    fun closeAddEditDialog() {
        _state.update {
            it.copy(
                showAddEditDialog = false,
                editingArticle = null,
                errorMessage = null
            )
        }
    }

    fun confirmDeleteArticle(article: CatalogArticleModel) {
        _state.update { it.copy(articleToDelete = article) }
    }

    fun closeDeleteDialog() {
        _state.update { it.copy(articleToDelete = null) }
    }

    fun saveArticle(
        name: String,
        variant: String,
        unitType: String,
        factory: String,
        brand: String,
        price: Double
    ) {
        if (name.isBlank()) {
            _state.update { it.copy(errorMessage = "El nombre del artículo es obligatorio") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val currentEditing = _state.value.editingArticle
                val searchTermsList = buildList {
                    add(name.lowercase())
                    if (brand.isNotBlank()) add(brand.lowercase())
                    if (variant.isNotBlank()) add(variant.lowercase())
                    if (factory.isNotBlank()) add(factory.lowercase())
                }

                val articleToSave = CatalogArticleModel(
                    id = currentEditing?.id ?: "",
                    name = name.trim(),
                    variant = variant.trim(),
                    unitType = if (unitType.isBlank()) "Bultos" else unitType.trim(),
                    factory = factory.trim(),
                    brand = brand.trim(),
                    price = price,
                    searchTerms = searchTermsList
                )

                catalogRepository.saveOrUpdateArticle(articleToSave)
                _state.update {
                    it.copy(
                        isSaving = false,
                        showAddEditDialog = false,
                        editingArticle = null
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Error al guardar el artículo"
                    )
                }
            }
        }
    }

    fun deleteArticleConfirmed() {
        val article = _state.value.articleToDelete ?: return
        viewModelScope.launch {
            try {
                catalogRepository.deleteArticle(article.id)
                _state.update { it.copy(articleToDelete = null) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        articleToDelete = null,
                        errorMessage = e.message ?: "Error al eliminar el artículo"
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
