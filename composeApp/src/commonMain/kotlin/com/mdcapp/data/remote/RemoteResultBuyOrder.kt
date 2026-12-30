package com.mdcapp.data.remote

import com.mdcapp.domain.entities.ArticleOrderModel
import com.mdcapp.domain.entities.BuyOrderModel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteResultBuyOrder(
    @SerialName("Pedido Id") var id: String = "",
    @SerialName("Orden Id") var order: String = "",
    @SerialName("Cliente Id") var clientId: String = "",
    @SerialName("Razón Social") var client: String = "",
    @SerialName("Fábrica") var factory: String = "",
    @SerialName("Marca") var branch: String = "",
    @Serializable(with = FirestoreDateSerializer::class)
    @SerialName("Plazo de entrega") var deliveryDate: Long = 0L,
    @SerialName("Tipo") var type: String = "",
    @SerialName("Facturación") var billing: String = "",
    @SerialName("Comentarios") var comments: String = "",
    @SerialName("Articulos") var articles: List<RemoteArticleOrderModel> = emptyList(),
    @Serializable(with = FirestoreDateSerializer::class)
    @SerialName("Fecha de carga") var loadedDate: Long = 0L,
    @SerialName("Condición de Pago") var paymentCondition: String = "",
    @SerialName("Descuento") var discount: Double = 0.0,
    @SerialName("Días Vencimiento") var expirationDays: Int = 0,
    @Serializable(with = FirestoreDateSerializer::class)
    @SerialName("Timestamp") var timeStamp: Long = 0L,
    @SerialName("searchTerms") var searchTerms: List<String> = emptyList()
)

fun RemoteResultBuyOrder.toBuyOrderDomain() = BuyOrderModel(
    id = id,
    clientId = clientId,
    order = order,
    client = client,
    factory = factory,
    branch = branch,
    deliveryDate = deliveryDate,
    type = type,
    billing = billing,
    comments = comments,
    articles = articles.map { it.toArticleOrderDomain() },
    loadedDate = loadedDate,
    paymentCondition = paymentCondition,
    discount = discount,
    expirationDays = expirationDays,
    timeStamp = timeStamp,
    searchTerms = searchTerms
)

fun BuyOrderModel.toBuyOrderRemote() = RemoteResultBuyOrder(
    id = id,
    clientId = clientId,
    order = order,
    client = client,
    factory = factory,
    branch = branch,
    deliveryDate = deliveryDate,
    type = type,
    billing = billing,
    comments = comments,
    articles = articles.map { it.toArticleOrderRemote() },
    loadedDate = loadedDate,
    paymentCondition = paymentCondition,
    discount = discount,
    expirationDays = expirationDays,
    timeStamp = timeStamp,
    searchTerms = searchTerms
)

@Serializable
data class RemoteArticleOrderModel(
    @SerialName("Articulo") val name: String = "",
    @SerialName("Color") val variant: String = "",
    @SerialName("Entregados") val delivered: String = "",
    @SerialName("Pares") val quantity: String = "",
    @SerialName("Marca") val brand: String = "",
    @SerialName("Precio") val price: Double = 0.0,
    @SerialName("searchTerms") val searchTerms: List<String> = emptyList()
)

fun RemoteArticleOrderModel.toArticleOrderDomain() = ArticleOrderModel(
    name,
    variant,
    delivered.toIntOrNull() ?: 0,
    quantity.toIntOrNull() ?: 0,
    brand,
    price,
    searchTerms
)

fun ArticleOrderModel.toArticleOrderRemote() = RemoteArticleOrderModel(
    name = name,
    variant = variant,
    delivered = delivered.toString(),
    quantity = quantity.toString(),
    brand = brand,
    price = price,
    searchTerms = searchTerms
)
