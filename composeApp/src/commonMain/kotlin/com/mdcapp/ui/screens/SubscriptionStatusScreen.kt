package com.mdcapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdcapp.domain.entities.PaymentEntry
import com.mdcapp.domain.entities.PlanLimits
import com.mdcapp.domain.entities.PlanTier
import com.mdcapp.domain.entities.getLimits
import com.mdcapp.domain.entities.getPriceAnnualArs
import com.mdcapp.domain.entities.getPriceArs
import com.mdcapp.domain.entities.toFormattedDate
import com.mdcapp.ui.composables.common.LoadingIndicator
import com.mdcapp.ui.theme.AccentAmberContainer
import com.mdcapp.ui.utils.rememberFilePickerLauncher
import com.mdcapp.ui.viewmodels.SubscriptionViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(ExperimentalMaterial3Api::class, KoinExperimentalAPI::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionStatusScreen(
    vm: SubscriptionViewModel = koinViewModel(),
    onBack: (() -> Unit)? = null,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToReceiptView: () -> Unit = {},
    onLogout: () -> Unit
) {
    val state by vm.uiState.collectAsState()
    var pendingDoc by remember { mutableStateOf<com.mdcapp.domain.logic.SharedDocument?>(null) }
    var selectedPlanForPayment by remember { mutableStateOf<PlanTier?>(null) }
    val uriHandler = LocalUriHandler.current
    val launchFilePicker = rememberFilePickerLauncher { doc ->
        pendingDoc = doc
    }

    LaunchedEffect(state.isUploading) {
        if (!state.isUploading) {
            if (state.uploadSuccess || state.error != null) {
                selectedPlanForPayment = null
                if (state.uploadSuccess) {
                    pendingDoc = null
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi Plan & Suscripción") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                        }
                    }
                },
                actions = {
                    TextButton(onClick = onLogout) {
                        Text("Cerrar Sesión")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading && state.usageStats == null) {
                LoadingIndicator(true)
            } else {
                val stats = state.usageStats
                val currentTier = stats?.tier ?: PlanTier.EXPIRED
                val remoteConfig = stats?.remoteConfig

                val basicLimits = PlanTier.BASIC.getLimits(remoteConfig)
                val proLimits = PlanTier.PRO.getLimits(remoteConfig)
                val teamLimits = PlanTier.TEAM.getLimits(remoteConfig)

                val basicPriceArs = PlanTier.BASIC.getPriceArs(remoteConfig)
                val proPriceArs = PlanTier.PRO.getPriceArs(remoteConfig)
                val teamPriceArs = PlanTier.TEAM.getPriceArs(remoteConfig)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Mensajes de éxito o error
                    if (state.message != null) {
                        item {
                            StatusNotificationCard(
                                message = state.message!!,
                                isError = false,
                                onClose = { vm.clearMessages() }
                            )
                        }
                    }
                    if (state.error != null) {
                        item {
                            StatusNotificationCard(
                                message = state.error!!,
                                isError = true,
                                onClose = { vm.clearMessages() }
                            )
                        }
                    }

                    // 1. Banner de Estado Actual del Usuario
                    item {
                        CurrentPlanBanner(
                            userEmail = state.userProfile?.email ?: "",
                            tier = currentTier,
                            isManuallyEnabled = state.userProfile?.isManuallyEnabled == true,
                            expiresAt = state.userProfile?.subscriptionExpiresAt ?: 0L
                        )
                    }

                    // 3. Tarjeta de Consumo Actual
                    if (stats != null && currentTier != PlanTier.EXPIRED) {
                        item {
                            UsageQuotaCard(stats = stats)
                        }
                    }

                    // 4. Encabezado de Selección de Planes
                    item {
                        Column(modifier = Modifier.padding(top = 8.dp)) {
                            Text(
                                text = "Planes Disponibles",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Selecciona el plan para renovar o cambiar tu suscripción",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 5. Tarjetas de Planes (Básico, Pro, Equipo)
                    val isExpiredGeneral = currentTier == PlanTier.EXPIRED ||
                            ((state.userProfile?.subscriptionExpiresAt
                                ?: 0L) in 1..<System.currentTimeMillis() && state.userProfile?.isManuallyEnabled != true)

                    item {
                        PlanCardItem(
                            tier = PlanTier.BASIC,
                            currentTier = currentTier,
                            isExpired = isExpiredGeneral,
                            title = remoteConfig?.basic?.displayName?.ifBlank { "Plan Básico" }
                                ?: "Plan Básico",
                            priceText = "$%,.0f ARS / mes".format(basicPriceArs),
                            subtitle = "O $%,.0f ARS / año".format(basicPriceArs * 10),
                            features = formatPlanFeatures(basicLimits),
                            isPopular = false,
                            onSelectPlan = { selectedPlanForPayment = PlanTier.BASIC }
                        )
                    }

                    item {
                        PlanCardItem(
                            tier = PlanTier.PRO,
                            currentTier = currentTier,
                            isExpired = isExpiredGeneral,
                            title = remoteConfig?.pro?.displayName?.ifBlank { "Plan Profesional" }
                                ?: "Plan Profesional",
                            priceText = "$%,.0f ARS / mes".format(proPriceArs),
                            subtitle = "O $%,.0f ARS / año".format(proPriceArs * 10),
                            features = formatPlanFeatures(proLimits),
                            isPopular = true,
                            onSelectPlan = { selectedPlanForPayment = PlanTier.PRO }
                        )
                    }

                    item {
                        PlanCardItem(
                            tier = PlanTier.TEAM,
                            currentTier = currentTier,
                            isExpired = isExpiredGeneral,
                            title = remoteConfig?.team?.displayName?.ifBlank { "Plan Equipo" }
                                ?: "Plan Equipo / Distribuidora",
                            priceText = "$%,.0f ARS / mes".format(teamPriceArs),
                            subtitle = "Para equipos de ventas multi-usuario",
                            features = formatPlanFeatures(teamLimits),
                            isPopular = false,
                            onSelectPlan = { selectedPlanForPayment = PlanTier.TEAM }
                        )
                    }

                    // 6. Historial de Pagos
                    val history = state.userProfile?.paymentHistory?.reversed() ?: emptyList()
                    if (history.isNotEmpty()) {
                        item {
                            Text(
                                text = "Historial de Pagos y Comprobantes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
                        }

                        items(history) { payment ->
                            PaymentHistoryItem(
                                payment = payment,
                                supportEmail = state.paymentInfo?.supportEmail ?: "",
                                userId = state.userProfile?.uid ?: "",
                                onViewReceipt = {
                                    vm.openReceiptViewer(it)
                                    onNavigateToReceiptView()
                                },
                                onContactSupport = {
                                    val subject =
                                        "MDCapp - Soporte de Pago N° ${it.paymentId}"
                                    val body =
                                        "Hola soporte,\n\nTengo un problema con el pago N° ${it.paymentId}.\nID de usuario: ${state.userProfile?.uid}\n\nDetalles:\n"
                                    val mailToUrl =
                                        "mailto:${state.paymentInfo?.supportEmail}?subject=${subject}&body=${body}"
                                    try {
                                        uriHandler.openUri(mailToUrl)
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }

            if (selectedPlanForPayment != null && state.paymentInfo != null) {
                com.mdcapp.ui.composables.billings.PaymentCheckoutBottomSheet(
                    enable = true,
                    planTier = selectedPlanForPayment!!,
                    planAmountArs = selectedPlanForPayment!!.getPriceArs(state.usageStats?.remoteConfig),
                    planAmountAnnualArs = selectedPlanForPayment!!.getPriceAnnualArs(state.usageStats?.remoteConfig),
                    paymentInfo = state.paymentInfo!!,
                    pendingDocName = pendingDoc?.fileName,
                    isUploading = state.isUploading,
                    onDismissRequest = {
                        selectedPlanForPayment = null
                        pendingDoc = null
                    },
                    onPickFile = { launchFilePicker() },
                    onClearFile = { pendingDoc = null },
                    onUploadClick = { billingCycle, finalAmount ->
                        val doc = pendingDoc
                        if (doc != null) {
                            vm.uploadReceipt(
                                fileBytes = doc.fileBytes,
                                mimeType = doc.mimeType,
                                fileName = doc.fileName,
                                amount = finalAmount,
                                planTier = selectedPlanForPayment!!.name,
                                billingCycle = billingCycle
                            )
                            // El BottomSheet se mantendrá abierto durante la subida (isUploading = true).
                            // Se cerrará automáticamente cuando uploadSuccess sea true en el LaunchedEffect.
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun StatusNotificationCard(
    message: String,
    isError: Boolean,
    onClose: () -> Unit
) {
    val bgColor =
        if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val textColor =
        if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Warning else Icons.Default.Check,
                contentDescription = null,
                tint = textColor
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClose) {
                Text("Cerrar", color = textColor, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CurrentPlanBanner(
    userEmail: String,
    tier: PlanTier,
    isManuallyEnabled: Boolean,
    expiresAt: Long
) {
    val now = System.currentTimeMillis()
    val isExpired = tier == PlanTier.EXPIRED || (expiresAt in 1..<now && !isManuallyEnabled)

    val bannerBg = when {
        isExpired -> MaterialTheme.colorScheme.errorContainer
        tier == PlanTier.PRO_TRIAL -> AccentAmberContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    val bannerTitle = when {
        isManuallyEnabled -> PlanTier.PRO.displayName
        isExpired -> "Suscripción Expirada (Cuota Vencida)"
        tier == PlanTier.PRO_TRIAL -> "Prueba Gratuita Pro Activa"
        else -> tier.displayName
    }

    val subtitleText = when {
        isManuallyEnabled -> "Suscripción Activa • Usuario: $userEmail"
        isExpired -> "Tu período de prueba o cuota mensual ha vencido. Puedes consultar tus datos, pero debes renovar para registrar nuevos movimientos."
        tier == PlanTier.PRO_TRIAL -> "Tu prueba Pro vence el ${expiresAt.toFormattedDate()}"
        else -> "Vence el ${expiresAt.toFormattedDate()} • Usuario: $userEmail"
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = bannerBg)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isExpired) Icons.Default.Warning else if (tier == PlanTier.PRO_TRIAL) Icons.Default.Star else Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bannerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isExpired) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isExpired) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


@Composable
fun UsageQuotaCard(stats: com.mdcapp.domain.service.UsageStats) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Consumo Actual de Cuotas",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            QuotaProgressItem(
                label = "Clientes Activos",
                current = stats.currentClients,
                limit = stats.limits.maxClients
            )

            QuotaProgressItem(
                label = "Pedidos de este Mes",
                current = stats.currentMonthlyOrders,
                limit = stats.limits.maxMonthlyOrders
            )

            QuotaProgressItem(
                label = "Facturaciones de este Mes",
                current = stats.currentMonthlyBillings,
                limit = stats.limits.maxMonthlyBillings
            )

            QuotaProgressItem(
                label = "Distribuidores / Fábricas",
                current = stats.currentFactories,
                limit = stats.limits.maxFactories
            )

            QuotaProgressItem(
                label = "Artículos en Catálogo",
                current = stats.currentArticles,
                limit = stats.limits.maxCatalogArticles
            )
        }
    }
}

@Composable
fun QuotaProgressItem(
    label: String,
    current: Int,
    limit: Int
) {
    val isUnlimited = limit >= 10000 || limit == Int.MAX_VALUE
    val ratioText = if (isUnlimited) "$current / ∞" else "$current / $limit"
    val safeLimit = if (limit <= 0) 1 else limit
    val calcProgress = (current.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    val displayProgress = if (current > 0 && calcProgress < 0.03f) 0.03f else calcProgress
    val isNearLimit = !isUnlimited && calcProgress >= 0.8f

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = ratioText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isNearLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }

        LinearProgressIndicator(
            progress = { displayProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = if (isNearLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        )
    }
}

@Composable
fun PlanCardItem(
    tier: PlanTier,
    currentTier: PlanTier,
    isExpired: Boolean,
    title: String,
    priceText: String,
    subtitle: String? = null,
    features: List<String>,
    isPopular: Boolean = false,
    onSelectPlan: () -> Unit
) {
    val isCurrent = tier == currentTier

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isPopular) AccentAmberContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = SolidColor(
                if (isPopular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = 0.6f
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = priceText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = feature,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (isCurrent && !isExpired) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Plan Actual (Vigente)", fontWeight = FontWeight.Bold)
                }
            } else if (isCurrent && isExpired) {
                Button(
                    onClick = onSelectPlan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Renovar $title", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onSelectPlan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cambiar a este Plan", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PaymentHistoryItem(
    payment: PaymentEntry,
    supportEmail: String = "",
    userId: String = "",
    onViewReceipt: ((PaymentEntry) -> Unit)? = null,
    onContactSupport: ((PaymentEntry) -> Unit)? = null
) {
    val statusColor = when (payment.status.uppercase()) {
        "APROBADO" -> MaterialTheme.colorScheme.primary
        "PENDIENTE" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    val statusBg = when (payment.status.uppercase()) {
        "APROBADO" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        "PENDIENTE" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            // Fila Superior: ID y Estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val title = if (payment.paymentId > 0) "#${payment.paymentId}" else "Comprobante"
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = statusBg
                ) {
                    Text(
                        text = payment.status.uppercase(),
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fila Central: Importe y Fecha
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (payment.amount > 0) {
                    Text(
                        text = "$%,.2f ARS".format(payment.amount),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = "Sin importe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = payment.date.toFormattedDate(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Motivo del Rechazo (si existe)
            if (!payment.reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = payment.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Fila Inferior: Acciones
            val hasReceipt = payment.receiptRef.isNotBlank() && onViewReceipt != null
            val canSupport =
                payment.status.uppercase() != "APROBADO" && supportEmail.isNotBlank() && onContactSupport != null

            if (hasReceipt || canSupport) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (canSupport) {
                        TextButton(
                            onClick = { onContactSupport!!(payment) }
                        ) {
                            Text(
                                text = "Contactar Soporte",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    if (hasReceipt) {
                        TextButton(
                            onClick = { onViewReceipt!!(payment) }
                        ) {
                            Text(
                                text = "Ver Comprobante",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatPlanFeatures(limits: PlanLimits): List<String> {
    val sellersText = if (limits.maxSellers > 1) {
        "Hasta ${limits.maxSellers} Licencias de Vendedores (Multi-usuario)"
    } else {
        "1 Licencia / Vendedor Individual"
    }

    val clientsText = if (limits.maxClients >= 10000) {
        "Clientes Ilimitados"
    } else {
        "Hasta ${limits.maxClients} Clientes activos"
    }

    val ordersText = if (limits.maxMonthlyOrders >= 10000) {
        "Pedidos Ilimitados"
    } else {
        "Hasta ${limits.maxMonthlyOrders} Pedidos por mes"
    }

    val billingsText = if (limits.maxMonthlyBillings >= 10000) {
        "Facturaciones Ilimitadas"
    } else {
        "Hasta ${limits.maxMonthlyBillings} Facturaciones por mes"
    }

    val factoriesText = if (limits.maxFactories >= 50) {
        "Distribuidores / Fábricas Ilimitadas"
    } else {
        "Hasta ${limits.maxFactories} Distribuidores / Fábricas"
    }

    val articlesText = if (limits.maxCatalogArticles >= 10000) {
        "Artículos en Catálogo Ilimitados"
    } else {
        "Hasta ${limits.maxCatalogArticles} Artículos en Catálogo"
    }

    val storageText = when {
        limits.storageMbLimit <= 0 -> "0 MB Almacenamiento Nube"
        limits.storageMbLimit >= 1000 -> "${limits.storageMbLimit / 1000} GB Almacenamiento en Nube"
        else -> "${limits.storageMbLimit} MB Almacenamiento Nube"
    }

    return listOf(
        sellersText,
        clientsText,
        ordersText,
        billingsText,
        factoriesText,
        articlesText,
        storageText
    )
}
