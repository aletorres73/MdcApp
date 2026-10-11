package com.mdcapp.domain.service

import com.mdcapp.data.service.ClientService
import com.mdcapp.data.service.InitService
import com.mdcapp.data.service.OrderService
import com.mdcapp.data.service.UserService
import com.mdcapp.domain.entities.PlanLimits
import com.mdcapp.domain.entities.PlanTier
import com.mdcapp.domain.entities.RemotePlansConfig
import com.mdcapp.domain.entities.UserModel
import com.mdcapp.domain.entities.getLimits
import com.mdcapp.domain.repositories.ICatalogArticleRepository
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.firstOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface QuotaCheckResult {
    data object Allowed : QuotaCheckResult
    data class LimitReached(
        val limit: Int,
        val current: Int,
        val resourceName: String,
        val targetPlan: String = "Plan Básico"
    ) : QuotaCheckResult
}

data class UsageStats(
    val tier: PlanTier,
    val limits: PlanLimits,
    val currentClients: Int = 0,
    val currentMonthlyOrders: Int = 0,
    val currentMonthlyBillings: Int = 0,
    val currentFactories: Int = 0,
    val currentArticles: Int = 0,
    val remoteConfig: RemotePlansConfig? = null
)

class UsageQuotaService(
    private val userService: UserService,
    private val clientService: ClientService,
    private val orderService: OrderService,
    private val catalogRepository: ICatalogArticleRepository,
    private val initService: InitService
) {
    fun resolvePlanTier(user: UserModel?): PlanTier {
        if (user == null) return PlanTier.EXPIRED

        // 1. Excepción VIP Manual (Pase silencioso absoluto -> Plan Profesional)
        if (user.isManuallyEnabled) {
            return PlanTier.PRO
        }

        // 2. Buscamos el último pago aprobado para saber qué plan tiene activo el usuario
        val lastApprovedPayment =
            user.paymentHistory.lastOrNull { it.status.equals("APROBADO", ignoreCase = true) }
        val registeredPlan =
            if (lastApprovedPayment != null && lastApprovedPayment.planTier.isNotBlank()) {
                try {
                    PlanTier.valueOf(lastApprovedPayment.planTier)
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }

        // 3. Suscripción Activa / Trial (Evaluamos el vencimiento)
        val now = System.currentTimeMillis()
        if (user.subscriptionExpiresAt > now) {
            return registeredPlan ?: PlanTier.PRO_TRIAL
        }

        // 4. Expirado (Cuota Vencida)
        return PlanTier.EXPIRED
    }

    suspend fun getUsageStats(): UsageStats {
        val user = userService.getUserProfile()
        val tier = resolvePlanTier(user)
        val remoteConfig = try {
            initService.fetchRemotePlansConfig()
        } catch (e: Exception) {
            Napier.e("Error fetching remote plans config", e)
            null
        }

        val limits = tier.getLimits(remoteConfig)

        return try {
            val clientsCount = clientService.fetchAmountClients().toInt()

            val allBuyOrders = orderService.fetchAllBuyOrders()
            val now = LocalDate.now()
            val currentYear = now.year
            val currentMonth = now.month

            val monthlyOrdersCount = allBuyOrders.count { order ->
                val dateMillis = if (order.timeStamp > 0) order.timeStamp else order.loadedDate
                if (dateMillis <= 0) false else {
                    val dt = Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault())
                        .toLocalDate()
                    dt.year == currentYear && dt.month == currentMonth
                }
            }

            val allBillings = orderService.observeAllBillings().firstOrNull() ?: emptyList()
            val monthlyBillingsCount = allBillings.count { billing ->
                val dateMillis = if (billing.loadDate > 0) billing.loadDate else billing.timeStamp
                if (dateMillis <= 0) false else {
                    val dt = Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault())
                        .toLocalDate()
                    dt.year == currentYear && dt.month == currentMonth
                }
            }

            val factoriesCount = orderService.fetchAllFactories().size

            val articlesList =
                catalogRepository.observeArticlesByFactory("").firstOrNull() ?: emptyList()
            val articlesCount = articlesList.size

            UsageStats(
                tier = tier,
                limits = limits,
                currentClients = clientsCount,
                currentMonthlyOrders = monthlyOrdersCount,
                currentMonthlyBillings = monthlyBillingsCount,
                currentFactories = factoriesCount,
                currentArticles = articlesCount,
                remoteConfig = remoteConfig
            )
        } catch (e: Exception) {
            Napier.e("Error calculando estadísticas de cuota", e)
            UsageStats(
                tier = tier,
                limits = limits,
                remoteConfig = remoteConfig
            )
        }
    }

    suspend fun checkCanAddClient(): QuotaCheckResult {
        val stats = getUsageStats()
        if (stats.tier == PlanTier.EXPIRED) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = stats.currentClients,
                resourceName = "Clientes (Cuota Vencida)"
            )
        }
        return if (stats.currentClients < stats.limits.maxClients) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = stats.limits.maxClients,
                current = stats.currentClients,
                resourceName = "Clientes"
            )
        }
    }

    suspend fun checkCanAddOrder(): QuotaCheckResult {
        val stats = getUsageStats()
        if (stats.tier == PlanTier.EXPIRED) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = stats.currentMonthlyOrders,
                resourceName = "Pedidos (Cuota Vencida)"
            )
        }
        return if (stats.currentMonthlyOrders < stats.limits.maxMonthlyOrders) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = stats.limits.maxMonthlyOrders,
                current = stats.currentMonthlyOrders,
                resourceName = "Pedidos este mes"
            )
        }
    }

    suspend fun checkCanAddBilling(): QuotaCheckResult {
        val stats = getUsageStats()
        if (stats.tier == PlanTier.EXPIRED) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = stats.currentMonthlyBillings,
                resourceName = "Facturaciones (Cuota Vencida)"
            )
        }
        return if (stats.currentMonthlyBillings < stats.limits.maxMonthlyBillings) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = stats.limits.maxMonthlyBillings,
                current = stats.currentMonthlyBillings,
                resourceName = "Facturaciones este mes"
            )
        }
    }

    suspend fun checkCanAddFactory(): QuotaCheckResult {
        val stats = getUsageStats()
        if (stats.tier == PlanTier.EXPIRED) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = stats.currentFactories,
                resourceName = "Fábricas (Cuota Vencida)"
            )
        }
        return if (stats.currentFactories < stats.limits.maxFactories) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = stats.limits.maxFactories,
                current = stats.currentFactories,
                resourceName = "Distribuidores/Fábricas"
            )
        }
    }

    suspend fun checkCanAddArticle(): QuotaCheckResult {
        val stats = getUsageStats()
        if (stats.tier == PlanTier.EXPIRED) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = stats.currentArticles,
                resourceName = "Artículos (Cuota Vencida)"
            )
        }
        return if (stats.currentArticles < stats.limits.maxCatalogArticles) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = stats.limits.maxCatalogArticles,
                current = stats.currentArticles,
                resourceName = "Artículos en Catálogo"
            )
        }
    }
}
