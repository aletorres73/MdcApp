package com.mdcapp.domain.entities

import kotlinx.serialization.Serializable

@Serializable
data class RemotePlanItemConfig(
    val displayName: String = "",
    val priceUsd: Double = 0.0,
    val priceAnnualUsd: Double = 0.0,
    val priceArs: Double = 0.0,
    val priceAnnualArs: Double = 0.0,
    val maxSellers: Int = 1,
    val maxClients: Int = 20,
    val maxMonthlyOrders: Int = 20,
    val maxMonthlyBillings: Int = 30,
    val maxFactories: Int = 1,
    val maxCatalogArticles: Int = 100,
    val storageMbLimit: Int = 0
)

@Serializable
data class RemotePlansConfig(
    val basic: RemotePlanItemConfig = RemotePlanItemConfig(
        displayName = "Plan Básico",
        priceUsd = 12.0,
        priceAnnualUsd = 120.0,
        priceArs = 12000.0,
        priceAnnualArs = 120000.0,
        maxSellers = 1,
        maxClients = 150,
        maxMonthlyOrders = 250,
        maxMonthlyBillings = 300,
        maxFactories = 5,
        maxCatalogArticles = 1000,
        storageMbLimit = 100
    ),
    val pro: RemotePlanItemConfig = RemotePlanItemConfig(
        displayName = "Plan Profesional",
        priceUsd = 28.0,
        priceAnnualUsd = 280.0,
        priceArs = 28000.0,
        priceAnnualArs = 280000.0,
        maxSellers = 1,
        maxClients = 10000,
        maxMonthlyOrders = 10000,
        maxMonthlyBillings = 10000,
        maxFactories = 50,
        maxCatalogArticles = 10000,
        storageMbLimit = 2000
    ),
    val team: RemotePlanItemConfig = RemotePlanItemConfig(
        displayName = "Plan Equipo",
        priceUsd = 75.0,
        priceAnnualUsd = 750.0,
        priceArs = 75000.0,
        priceAnnualArs = 750000.0,
        maxSellers = 5,
        maxClients = 10000,
        maxMonthlyOrders = 10000,
        maxMonthlyBillings = 10000,
        maxFactories = 50,
        maxCatalogArticles = 10000,
        storageMbLimit = 10000
    )
)

@Serializable
data class RemotePaymentInfoConfig(
    val alias: String = "",
    val cbu: String = "",
    val titular: String = "",
    val supportEmail: String = ""
)

@Serializable
data class RemoteSubscriptionConfig(
    val paymentInfo: RemotePaymentInfoConfig = RemotePaymentInfoConfig(),
    val plans: RemotePlansConfig = RemotePlansConfig(),
    val exchangeRateUsdToArs: Double = 1000.0
)
