package com.mdcapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mdcapp.domain.entities.CatalogArticleModel
import com.mdcapp.domain.entities.ClientModel
import com.mdcapp.domain.entities.FactoryModel
import com.mdcapp.domain.entities.PaymentCondition
import com.mdcapp.domain.entities.toPrint
import com.mdcapp.ui.composables.common.LoadingOverlay
import com.mdcapp.ui.composables.orders.OrderArticleCardItem
import com.mdcapp.ui.viewmodels.orders.CreateOrderViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(ExperimentalMaterial3Api::class, KoinExperimentalAPI::class)
@Composable
fun CreateOrderScreen(
    clientId: String? = null,
    orderId: String? = null,
    onBack: () -> Unit,
    onManageFactories: () -> Unit = {},
    viewModel: CreateOrderViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    var showAddArticleDialog by remember { mutableStateOf(false) }

    LaunchedEffect(clientId, orderId) {
        viewModel.initData(clientId, orderId)
    }

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            onBack()
        }
    }

    LaunchedEffect(state.isDialogSuccess) {
        if (state.isDialogSuccess) {
            showAddArticleDialog = false
            viewModel.resetDialog()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.orderId != null) "Editar Pedido" else "Nuevo Pedido") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
                actions = {
                    IconButton(onClick = onManageFactories) {
                        Icon(Icons.Default.Settings, contentDescription = "Gestionar Fábricas")
                    }
                }
            )
        },
        bottomBar = {
            // BLOQUE 3: Footer Fijo de Resumen y Guardado
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val totalUnidades = state.articles
                        .sumOf { it.quantity }
                    val totalPrice = state.articles.sumOf { it.price * it.quantity }

                    val totalText = buildString {
                        if (totalUnidades > 0) append("$totalUnidades Unidades")
                    }

                    // Resumen de Cantidades e Importe
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cantidad Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = totalText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (totalPrice > 0.0) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Importe Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = totalPrice.toPrint(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.comments,
                        onValueChange = { viewModel.onCommentsChange(it) },
                        label = { Text("Notas de venta / Comentarios") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (state.error != null) {
                        Text(
                            text = state.error!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = { viewModel.saveOrder() },
                        enabled = !state.isLoading && state.articles.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Guardar Pedido",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // BLOQUE 1: Cabecera de Datos del Pedido
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = SolidColor(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Datos del Pedido",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ClientSelector(
                        clients = state.clients,
                        selectedClient = state.selectedClient,
                        onClientSelected = { viewModel.onClientSelected(it) }
                    )

                    FactorySelector(
                        factories = state.factories,
                        selectedFactory = state.selectedFactory,
                        onFactorySelected = { viewModel.onFactorySelected(it) }
                    )

                    if (state.selectedFactory != null && (state.selectedFactory!!.branchList.isNotEmpty() || state.selectedFactory!!.paymentType.isNotEmpty())) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.selectedFactory!!.branchList.isNotEmpty()) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SegmentSelector(
                                        segments = state.selectedFactory!!.branchList,
                                        selectedSegment = state.selectedSegment,
                                        onSegmentSelected = { viewModel.onSegmentSelected(it) }
                                    )
                                }
                            }

                            if (state.selectedFactory!!.paymentType.isNotEmpty()) {
                                Box(modifier = Modifier.weight(1f)) {
                                    ConditionSelector(
                                        conditions = state.selectedFactory!!.paymentType,
                                        selected = state.selectedCondition,
                                        onSelected = { viewModel.onConditionSelected(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // BLOQUE 2: Lista de Artículos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Artículos Cargados",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (state.articles.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${state.articles.size}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                FilledTonalButton(
                    onClick = { showAddArticleDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Agregar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.articles.isEmpty()) {
                // Estado vacío cuando no hay artículos
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Sin artículos en el pedido",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Presiona 'Agregar' para buscar productos en el catálogo o ingresarlos manualmente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { showAddArticleDialog = true },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Agregar Artículo")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(state.articles) { index, article ->
                        OrderArticleCardItem(
                            article = article,
                            onDelete = { viewModel.removeArticle(index) }
                        )
                    }
                }
            }
        }
    }

    AddArticleOverlay(
        state = state,
        onNameChange = { viewModel.onDialogNameChange(it) },
        onVariantChange = { viewModel.onDialogVariantChange(it) },
        onBrandChange = { viewModel.onDialogBrandChange(it) },
        onPriceChange = { viewModel.onDialogPriceChange(it) },
        onQuantityChange = { viewModel.onDialogQuantityChange(it) },
        onIncrement = { viewModel.incrementQuantity() },
        onDecrement = { viewModel.decrementQuantity() },
        onClearName = { viewModel.onDialogNameChange(TextFieldValue("")) },
        onClearVariant = { viewModel.onDialogVariantChange(TextFieldValue("")) },
        onClearBrand = { viewModel.onDialogBrandChange(TextFieldValue("")) },
        onClearPrice = { viewModel.onDialogPriceChange("") },
        onSuggestionSelected = { viewModel.onCatalogSuggestionSelected(it) },
        onConfirm = {
            viewModel.addArticle(
                state.dialogArticleName.text,
                state.dialogArticleVariant.text,
                state.dialogArticleQuantity.toIntOrNull() ?: 0,
                state.dialogArticleBrand.text,
                state.dialogArticlePrice.toDoubleOrNull() ?: 0.0
            )
        },
        onConfirmAndContinue = { viewModel.addArticleAndContinue() },
        onDismiss = {
            showAddArticleDialog = false
            viewModel.resetDialog()
        },
        isVisible = showAddArticleDialog
    )

    LoadingOverlay(state.isLoading)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientSelector(
    clients: List<ClientModel>,
    selectedClient: ClientModel?,
    onClientSelected: (ClientModel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedClient?.clientName ?: "Seleccionar Cliente",
            onValueChange = {},
            readOnly = true,
            label = { Text("Cliente") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            clients.forEach { client ->
                DropdownMenuItem(
                    text = { Text(client.clientName) },
                    onClick = {
                        onClientSelected(client)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FactorySelector(
    factories: List<FactoryModel>,
    selectedFactory: FactoryModel?,
    onFactorySelected: (FactoryModel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedFactory?.name ?: "Seleccionar Fábrica",
            onValueChange = {},
            readOnly = true,
            label = { Text("Fábrica") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            factories.forEach { factory ->
                DropdownMenuItem(
                    text = { Text(factory.name) },
                    onClick = {
                        onFactorySelected(factory)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentSelector(
    segments: List<String>,
    selectedSegment: String,
    onSegmentSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedSegment.ifEmpty { "Seleccionar" },
            onValueChange = {},
            readOnly = true,
            label = { Text("Segmento / Marca") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            segments.forEach { segment ->
                DropdownMenuItem(
                    text = { Text(segment) },
                    onClick = {
                        onSegmentSelected(segment)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConditionSelector(
    conditions: List<PaymentCondition>,
    selected: PaymentCondition?,
    onSelected: (PaymentCondition?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            placeholder = { Text("Opcional") },
            value = selected?.paymentName ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Condición de Pago") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Ninguna (Opcional)") },
                onClick = {
                    onSelected(null)
                    expanded = false
                }
            )
            conditions.forEach { condition ->
                DropdownMenuItem(
                    text = { Text("${condition.paymentName} (-${(condition.discount * 100).toInt()}%)") },
                    onClick = {
                        onSelected(condition)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun AddArticleContent(
    state: CreateOrderViewModel.UiState,
    onNameChange: (TextFieldValue) -> Unit,
    onVariantChange: (TextFieldValue) -> Unit,
    onBrandChange: (TextFieldValue) -> Unit,
    onPriceChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onSuggestionSelected: (CatalogArticleModel) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onClearName: () -> Unit,
    onClearVariant: () -> Unit,
    onClearBrand: () -> Unit,
    onClearPrice: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.dialogError != null) {
            Text(
                text = state.dialogError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium
            )
        }

        OutlinedTextField(
            value = state.dialogArticleName,
            onValueChange = onNameChange,
            label = { Text("Nombre del Artículo") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.Words
            ),
            keyboardActions = KeyboardActions(
                onNext = {
                    if (state.catalogSuggestions.isNotEmpty()) {
                        focusManager.clearFocus()
                        onSuggestionSelected(state.catalogSuggestions.first())
                    } else {
                        focusManager.moveFocus(FocusDirection.Down)
                    }
                }
            ),
            isError = state.dialogError != null && state.dialogArticleName.text.isBlank(),
            trailingIcon = {
                if (state.dialogArticleName.text.isNotEmpty()) {
                    IconButton(onClick = onClearName) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                    }
                }
            }
        )

        // Sugerencias del Catálogo en Tarjeta Estilizada
        if (state.catalogSuggestions.isNotEmpty()) {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = SolidColor(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    )
                )
            ) {
                LazyColumn {
                    items(state.catalogSuggestions) { suggestion ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = suggestion.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            supportingContent = {
                                val details = listOfNotNull(
                                    suggestion.variant.takeIf { it.isNotBlank() },
                                    suggestion.brand.takeIf { it.isNotBlank() }
                                        ?.let { "Marca: $it" },
                                    if (suggestion.price > 0.0) "$${suggestion.price}" else null
                                ).joinToString(" - ")
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    onSuggestionSelected(suggestion)
                                }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.dialogArticleVariant,
            onValueChange = onVariantChange,
            label = { Text("Presentación (ej. 500g)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.Words
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            isError = state.dialogError != null && state.dialogArticleVariant.text.isBlank(),
            trailingIcon = {
                if (state.dialogArticleVariant.text.isNotEmpty()) {
                    IconButton(onClick = onClearVariant) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                    }
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.dialogArticleBrand,
                onValueChange = onBrandChange,
                label = { Text("Marca (Opcional)") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                trailingIcon = {
                    if (state.dialogArticleBrand.text.isNotEmpty()) {
                        IconButton(onClick = onClearBrand) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                        }
                    }
                }
            )
            OutlinedTextField(
                value = state.dialogArticlePrice,
                onValueChange = onPriceChange,
                label = { Text("Precio (Opcional)") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                prefix = { Text("$") },
                trailingIcon = {
                    if (state.dialogArticlePrice.isNotEmpty()) {
                        IconButton(onClick = onClearPrice) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                        }
                    }
                }
            )
        }

        // Stepper Numérico para Cantidad
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Cantidad",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledIconButton(
                    onClick = onDecrement,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Text(
                        "-",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = state.dialogArticleQuantity,
                    onValueChange = onQuantityChange,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = state.dialogError != null && (state.dialogArticleQuantity.toIntOrNull()
                        ?: 0) <= 0,
                    textStyle = TextStyle(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                )

                FilledIconButton(
                    onClick = onIncrement,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Aumentar")
                }
            }
        }
        Text(
            "Múltiplos de 12 (Docena)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 48.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddArticleOverlay(
    state: CreateOrderViewModel.UiState,
    onNameChange: (TextFieldValue) -> Unit,
    onVariantChange: (TextFieldValue) -> Unit,
    onBrandChange: (TextFieldValue) -> Unit,
    onPriceChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onSuggestionSelected: (CatalogArticleModel) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onConfirm: () -> Unit,
    onConfirmAndContinue: () -> Unit,
    onDismiss: () -> Unit,
    onClearName: () -> Unit,
    onClearVariant: () -> Unit,
    onClearBrand: () -> Unit,
    onClearPrice: () -> Unit,
    isVisible: Boolean
) {
    if (isVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Agregar Artículo al Pedido",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                AddArticleContent(
                    state = state,
                    onNameChange = onNameChange,
                    onVariantChange = onVariantChange,
                    onBrandChange = onBrandChange,
                    onPriceChange = onPriceChange,
                    onQuantityChange = onQuantityChange,
                    onSuggestionSelected = onSuggestionSelected,
                    onIncrement = onIncrement,
                    onDecrement = onDecrement,
                    onClearName = onClearName,
                    onClearVariant = onClearVariant,
                    onClearBrand = onClearBrand,
                    onClearPrice = onClearPrice
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onConfirmAndContinue,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Agregar y Seguir", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            onConfirm()
                            if (state.dialogError == null) {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Agregar al Pedido", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
