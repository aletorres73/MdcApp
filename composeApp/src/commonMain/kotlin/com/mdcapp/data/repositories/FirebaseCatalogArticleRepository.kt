package com.mdcapp.data.repositories

import com.mdcapp.data.service.AuthService
import com.mdcapp.domain.entities.CatalogArticleModel
import com.mdcapp.domain.repositories.ICatalogArticleRepository
import com.mdcapp.domain.repositories.IDatabaseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteCatalogArticleModel(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("variant") val variant: String = "",
    @SerialName("unitType") val unitType: String = "Bultos",
    @SerialName("factory") val factory: String = "",
    @SerialName("brand") val brand: String = "",
    @SerialName("price") val price: Double = 0.0,
    @SerialName("searchTerms") val searchTerms: List<String> = emptyList()
)

fun RemoteCatalogArticleModel.toDomain() = CatalogArticleModel(
    id = id,
    name = name,
    variant = variant,
    unitType = unitType,
    factory = factory,
    brand = brand,
    price = price,
    searchTerms = searchTerms
)

fun CatalogArticleModel.toRemote() = RemoteCatalogArticleModel(
    id = id,
    name = name,
    variant = variant,
    unitType = unitType,
    factory = factory,
    brand = brand,
    price = price,
    searchTerms = searchTerms
)

class FirebaseCatalogArticleRepository(
    private val db: IDatabaseRepository,
    private val authService: AuthService
) : ICatalogArticleRepository {

    private val userId: String
        get() = authService.currentUser?.uid ?: "unknown"

    private val catalogPath get() = "users/$userId/catalogArticles"

    override fun observeArticlesByFactory(factory: String): Flow<List<CatalogArticleModel>> {
        return db.observeCollection(catalogPath, RemoteCatalogArticleModel.serializer())
            .map { list ->
                list.map { it.toDomain() }
                    .filter { factory.isBlank() || it.factory.equals(factory, ignoreCase = true) }
            }
    }

    override fun searchArticles(factory: String, query: String): Flow<List<CatalogArticleModel>> {
        val cleanQuery = query.trim().lowercase()
        val queryTokens = cleanQuery.split(" ").filter { it.isNotBlank() }

        return db.observeCollection(catalogPath, RemoteCatalogArticleModel.serializer())
            .map { list ->
                list.map { it.toDomain() }
                    .filter { article ->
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
        // Query to check if the article already exists with the same name and factory
        val existingList = db.getCollection(catalogPath, RemoteCatalogArticleModel.serializer())
            .filter {
                it.name.equals(
                    article.name,
                    ignoreCase = true
                ) && it.factory.equals(article.factory, ignoreCase = true)
            }

        if (existingList.isNotEmpty()) {
            // Update existing
            val existingId = existingList.first().id
            val path = "$catalogPath/$existingId"
            db.updateDocument(
                path,
                article.copy(id = existingId).toRemote(),
                RemoteCatalogArticleModel.serializer()
            )
        } else {
            // Add new
            val remoteArticle = article.toRemote()
            val newId =
                db.addDocument(catalogPath, remoteArticle, RemoteCatalogArticleModel.serializer())
            // Optionally update the document to include its generated ID if the addDocument implementation doesn't do it automatically
            db.updateDocument(
                "$catalogPath/$newId",
                remoteArticle.copy(id = newId),
                RemoteCatalogArticleModel.serializer()
            )
        }
    }

    override suspend fun deleteArticle(articleId: String) {
        if (articleId.isNotBlank()) {
            db.deleteDocument("$catalogPath/$articleId")
        }
    }
}