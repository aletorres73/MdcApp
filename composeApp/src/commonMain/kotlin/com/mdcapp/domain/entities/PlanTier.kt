package com.mdcapp.domain.entities

enum class PlanTier(val displayName: String, val priceUsd: Double) {
    PRO_TRIAL("Prueba Gratuita Pro", 0.0),
    BASIC("Plan Básico", 12.0),
    PRO("Plan Profesional", 28.0),
    TEAM("Plan Equipo", 75.0),
    EXPIRED("Cuota Vencida", 0.0)
}

data class PlanLimits(
    val maxSellers: Int,
    val maxClients: Int,
    val maxMonthlyOrders: Int,
    val maxMonthlyBillings: Int,
    val maxFactories: Int,
    val maxCatalogArticles: Int,
    val storageMbLimit: Int
)

fun PlanTier.getPrice(remoteConfig: RemotePlansConfig? = null): Double {
    if (remoteConfig == null) return this.priceUsd
    return when (this) {
        PlanTier.PRO_TRIAL, PlanTier.EXPIRED -> 0.0
        PlanTier.BASIC -> remoteConfig.basic.priceUsd
        PlanTier.PRO -> remoteConfig.pro.priceUsd
        PlanTier.TEAM -> remoteConfig.team.priceUsd
    }
}

fun PlanTier.getPriceArs(remoteConfig: RemotePlansConfig? = null): Double {
    if (remoteConfig == null) return this.priceUsd * 1000.0 // Valor fallback de conversión
    return when (this) {
        PlanTier.PRO_TRIAL, PlanTier.EXPIRED -> 0.0
        PlanTier.BASIC -> remoteConfig.basic.priceArs
        PlanTier.PRO -> remoteConfig.pro.priceArs
        PlanTier.TEAM -> remoteConfig.team.priceArs
    }
}

fun PlanTier.getPriceAnnualArs(remoteConfig: RemotePlansConfig? = null): Double {
    if (remoteConfig == null) return this.priceUsd * 1000.0 * 10.0 // Valor fallback anual (10 meses)
    return when (this) {
        PlanTier.PRO_TRIAL, PlanTier.EXPIRED -> 0.0
        PlanTier.BASIC -> remoteConfig.basic.priceAnnualArs
        PlanTier.PRO -> remoteConfig.pro.priceAnnualArs
        PlanTier.TEAM -> remoteConfig.team.priceAnnualArs
    }
}

fun PlanTier.getLimits(remoteConfig: RemotePlansConfig? = null): PlanLimits {
    if (this == PlanTier.EXPIRED) {
        return PlanLimits(
            maxSellers = 0,
            maxClients = 0,
            maxMonthlyOrders = 0,
            maxMonthlyBillings = 0,
            maxFactories = 0,
            maxCatalogArticles = 0,
            storageMbLimit = 0
        )
    }

    if (remoteConfig != null) {
        val item = when (this) {
            PlanTier.PRO_TRIAL, PlanTier.PRO -> remoteConfig.pro
            PlanTier.BASIC -> remoteConfig.basic
            PlanTier.TEAM -> remoteConfig.team
            else -> remoteConfig.basic
        }
        return PlanLimits(
            maxSellers = item.maxSellers,
            maxClients = item.maxClients,
            maxMonthlyOrders = item.maxMonthlyOrders,
            maxMonthlyBillings = item.maxMonthlyBillings,
            maxFactories = item.maxFactories,
            maxCatalogArticles = item.maxCatalogArticles,
            storageMbLimit = item.storageMbLimit
        )
    }

    return when (this) {
        PlanTier.PRO_TRIAL, PlanTier.PRO -> PlanLimits(
            maxSellers = 1,
            maxClients = 10000,
            maxMonthlyOrders = 10000,
            maxMonthlyBillings = 10000,
            maxFactories = 50,
            maxCatalogArticles = 10000,
            storageMbLimit = 2000
        )

        PlanTier.TEAM -> PlanLimits(
            maxSellers = 5,
            maxClients = 10000,
            maxMonthlyOrders = 10000,
            maxMonthlyBillings = 10000,
            maxFactories = 50,
            maxCatalogArticles = 10000,
            storageMbLimit = 10000
        )

        else -> PlanLimits(
            maxSellers = 1,
            maxClients = 150,
            maxMonthlyOrders = 250,
            maxMonthlyBillings = 300,
            maxFactories = 5,
            maxCatalogArticles = 1000,
            storageMbLimit = 100
        )
    }
}
