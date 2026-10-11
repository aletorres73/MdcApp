package com.mdcapp.domain.repositories

import com.mdcapp.domain.entities.CatalogArticleModel
import kotlinx.coroutines.flow.Flow

interface ICatalogArticleRepository {
    fun observeArticlesByFactory(factory: String): Flow<List<CatalogArticleModel>>
    fun searchArticles(factory: String, query: String): Flow<List<CatalogArticleModel>>
    suspend fun saveOrUpdateArticle(article: CatalogArticleModel)
    suspend fun deleteArticle(articleId: String)
}