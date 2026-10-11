package com.mdcapp.data.repositories

import com.mdcapp.domain.entities.CatalogArticleModel
import com.mdcapp.domain.repositories.ICatalogArticleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class MockCatalogArticleRepository : ICatalogArticleRepository {
    private val memoryStore = MutableStateFlow<List<CatalogArticleModel>>(
        listOf(
            CatalogArticleModel("1", "Galletas Surtidas", "500g", "Bultos", "Arcor", "Bagley"),
            CatalogArticleModel("2", "Turrón de Maní", "Display x50", "Bultos", "Arcor", "Arcor"),
            CatalogArticleModel(
                "3",
                "Mermelada Durazno",
                "Frasco 400g",
                "Unidades",
                "Arcor",
                "La Campagnola"
            ),
            CatalogArticleModel("4", "Bon o Bon", "Display x30", "Bultos", "Arcor", "Arcor")
        )
    )

    override fun observeArticlesByFactory(factory: String): Flow<List<CatalogArticleModel>> {
        return memoryStore.map { list ->
            list.filter { factory.isBlank() || it.factory.equals(factory, ignoreCase = true) }
        }
    }

    override fun searchArticles(factory: String, query: String): Flow<List<CatalogArticleModel>> {
        val cleanQuery = query.trim().lowercase()
        val queryTokens = cleanQuery.split(" ").filter { it.isNotBlank() }

        return memoryStore.map { list ->
            list.filter { article ->
                val matchesFactory =
                    factory.isBlank() || article.factory.equals(factory, ignoreCase = true)

                val matchesQuery = if (queryTokens.isEmpty()) {
                    true
                } else {
                    val lowerSearchTerms = article.searchTerms.map { it.lowercase() }
                    val combinedText =
                        "${article.name} ${article.brand} ${article.variant} ${article.factory}".lowercase()

                    queryTokens.all { token ->
                        lowerSearchTerms.any { term -> term.contains(token) } || combinedText.contains(
                            token
                        )
                    }
                }

                matchesFactory && matchesQuery
            }
        }
    }

    override suspend fun saveOrUpdateArticle(article: CatalogArticleModel) {
        val currentList = memoryStore.value.toMutableList()
        val existingIndex = currentList.indexOfFirst {
            it.name.equals(article.name, ignoreCase = true) &&
                    it.factory.equals(article.factory, ignoreCase = true)
        }

        if (existingIndex != -1) {
            currentList[existingIndex] = article.copy(id = currentList[existingIndex].id)
        } else {
            val newId = (currentList.size + 1).toString()
            currentList.add(article.copy(id = newId))
        }

        memoryStore.value = currentList
    }

    override suspend fun deleteArticle(articleId: String) {
        memoryStore.value = memoryStore.value.filter { it.id != articleId }
    }
}