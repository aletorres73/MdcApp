package com.mdcapp.ui.composables.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdcapp.domain.entities.BuyOrderModel
import com.mdcapp.domain.entities.toFormattedDate
import com.mdcapp.domain.entities.toPrint
import com.mdcapp.ui.theme.AccentAmberContainer
import com.mdcapp.ui.theme.WhatsAppGreen

@Composable
fun DashboardOrderCard(
    order: BuyOrderModel,
    onOrderClick: (BuyOrderModel) -> Unit,
    onWhatsAppClick: (BuyOrderModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalAmount = order.articles.sumOf { it.price * it.quantity }
    val totalQuantity = order.articles.sumOf { it.quantity }

    val displayTotal = if (totalAmount > 0.0) {
        totalAmount.toPrint()
    } else if (totalQuantity > 0) {
        "$totalQuantity bultos/un."
    } else {
        "${order.articles.size} art."
    }

    Card(
        onClick = { onOrderClick(order) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = AccentAmberContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pedido ${order.order}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )

                    val dateMillis = if (order.loadedDate > 0) order.loadedDate else order.timeStamp
                    if (dateMillis > 0) {
                        Text(
                            text = dateMillis.toFormattedDate(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = order.client.ifEmpty { "Cliente" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )

                val details = buildString {
                    if (order.branch.isNotBlank()) {
                        append("Marca: ${order.branch}")
                    } else if (order.factory.isNotBlank()) {
                        append("Distribuidor: ${order.factory}")
                    }
                }
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayTotal,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Badge Facturado / No facturado
                    val isBilled = order.billing.contains(
                        "Facturad",
                        ignoreCase = true
                    ) || order.billing == "Facturado"
                    val statusText = if (isBilled) "Facturado" else "No facturado"
                    val statusBgColor = if (isBilled) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                    val statusTextColor = if (isBilled) Color(0xFF2E7D32) else Color(0xFFE65100)

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusBgColor
                    ) {
                        Text(
                            text = statusText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = statusTextColor
                        )
                    }

                    // Botón WhatsApp
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(WhatsAppGreen.copy(alpha = 0.15f))
                            .clickable { onWhatsAppClick(order) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Compartir WhatsApp",
                            tint = Color(0xFF128C7E),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
