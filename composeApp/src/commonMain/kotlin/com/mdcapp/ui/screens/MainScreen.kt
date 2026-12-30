package com.mdcapp.ui.screens

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mdcapp.domain.entities.AppRoute
import com.mdcapp.domain.entities.UpdateState
import com.mdcapp.domain.logic.SharedDocumentHandler
import com.mdcapp.domain.service.RefreshController
import com.mdcapp.ui.screens.catalog.CatalogArticlesScreen
import com.mdcapp.ui.screens.clients.AddClientScreen
import com.mdcapp.ui.screens.clients.ClientOrdersScreen
import com.mdcapp.ui.screens.clients.ClientsListScreen
import com.mdcapp.ui.screens.invoicesClientDetail.DetailInvoiceScreen
import com.mdcapp.ui.screens.invoicesClientDetail.InvoicesScreen
import com.mdcapp.ui.screens.invoicesPage.InvoicesPageScreen
import com.mdcapp.ui.theme.AccentAmberContainer
import com.mdcapp.ui.utils.AppBackHandler
import com.mdcapp.ui.utils.closeApp
import com.mdcapp.ui.utils.getAppInstaller
import com.mdcapp.ui.utils.isAndroid
import com.mdcapp.ui.viewmodels.ClientsViewModel
import com.mdcapp.ui.viewmodels.invoices.DetailInvoiceViewModel
import com.mdcapp.ui.viewmodels.invoices.InvoicesPagedViewModel
import com.mdcapp.ui.viewmodels.invoices.InvoicesViewModel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, KoinExperimentalAPI::class)
@Composable
fun MainScreen(
    onLogout: () -> Unit,
    refreshController: RefreshController = koinInject(),
    clientsViewModel: ClientsViewModel = koinViewModel(),
    invoicesPagedViewModel: InvoicesPagedViewModel = koinViewModel(),
    subscriptionViewModel: com.mdcapp.ui.viewmodels.SubscriptionViewModel = koinViewModel()
) {
    val navController = rememberNavController()
    val userService: com.mdcapp.data.service.UserService = koinInject()
    val authRepo: com.mdcapp.domain.repositories.AuthRepository = koinInject()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    var isEmailVerified by remember { mutableStateOf(true) }
    var userEmail by remember { mutableStateOf("") }
    var currentUserProfile by remember { mutableStateOf<com.mdcapp.domain.entities.UserModel?>(null) }
    var verificationMessage by remember { mutableStateOf<String?>(null) }
    var isCheckingVerification by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        userService.observeUserProfile().collect { profile ->
            currentUserProfile = profile
            userEmail = profile?.email ?: ""
            if (profile != null) {
                if (profile.isEmailVerified) {
                    isEmailVerified = true
                } else {
                    val checked = authRepo.checkIsEmailVerified()
                    if (checked) {
                        isEmailVerified = true
                        userService.saveUserProfile(profile.copy(isEmailVerified = true))
                    } else {
                        isEmailVerified = false
                    }
                }
            }
        }
    }

    val clientsState by clientsViewModel.state.collectAsState()
    val invoicesPagedState by invoicesPagedViewModel.uiState.collectAsState()
    val pendingDocument by SharedDocumentHandler.pendingDocument.collectAsState()

    val tabRoutes = listOf(
        AppRoute.InvoicesPaged.route,
        AppRoute.Agenda.route,
        AppRoute.Commissions.route,
        AppRoute.CatalogArticles.route,
        AppRoute.Clients.route
    )

    val items = listOf(
        NavigationItem("Dashboard", AppRoute.InvoicesPaged.route, Icons.AutoMirrored.Filled.List),
        NavigationItem("Agenda", AppRoute.Agenda.route, Icons.Default.DateRange),
        NavigationItem("Comisiones", AppRoute.Commissions.route, Icons.Default.ShoppingCart),
        NavigationItem("Catálogo", AppRoute.CatalogArticles.route, Icons.Default.Search),
        NavigationItem("Clientes", AppRoute.Clients.route, Icons.Default.AccountBox)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val isTabActive = currentRoute in tabRoutes

    AppBackHandler {
        if (!isTabActive) {
            navController.popBackStack()
        } else if (currentRoute != AppRoute.InvoicesPaged.route) {
            navController.navigate(AppRoute.InvoicesPaged.route) {
                navController.graph.findStartDestination().route?.let { route ->
                    popUpTo(route) {
                        inclusive = false
                    }
                }
                launchSingleTop = true
            }
        } else {
            closeApp()
        }
    }

    // Estados para acciones dinámicas
    val showCommissionDatePicker = remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            val isClientsSearch =
                currentRoute == AppRoute.Clients.route && clientsState.isSearchMode
            val isInvoicesSearch =
                currentRoute == AppRoute.InvoicesPaged.route && invoicesPagedState.isSearchMode

            if (isTabActive && !isClientsSearch && !isInvoicesSearch) {
                TopAppBar(
                    title = {
                        val title = when (currentRoute) {
                            AppRoute.Clients.route -> "Mis Clientes"
                            AppRoute.Agenda.route -> "Agenda de Pagos"
                            AppRoute.Commissions.route -> "Mis Comisiones"
                            AppRoute.CatalogArticles.route -> "Catálogo de Artículos"
                            else -> "Inicio"
                        }
                        Text(title)
                    },
                    actions = {
                        // Acciones dinámicas según la ruta
                        if (currentRoute == AppRoute.Commissions.route) {
                            IconButton(onClick = { showCommissionDatePicker.value = true }) {
                                Icon(
                                    Icons.Default.DateRange,
                                    contentDescription = "Rango de Fechas"
                                )
                            }
                        }
                        if (currentRoute == AppRoute.Clients.route) {
                            IconButton(onClick = { clientsViewModel.setSearchMode(true) }) {
                                Icon(Icons.Default.Search, contentDescription = "Buscar")
                            }
                            if (!isAndroid) {
                                IconButton(onClick = { refreshController.triggerRefresh() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refrescar")
                                }
                            }
                            IconButton(onClick = { navController.navigate(AppRoute.Factories.route) }) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = "Gestionar Fábricas"
                                )
                            }
                        }

                        if (currentRoute == AppRoute.InvoicesPaged.route) {
                            if (!isAndroid) {
                                IconButton(onClick = { refreshController.triggerRefresh() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refrescar")
                                }
                            }
                            Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "Más opciones"
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Ver Perfil") },
                                        onClick = {
                                            showMenu = false
                                            navController.navigate(AppRoute.Profile.route)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Person, contentDescription = null)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Mi Plan & Suscripción") },
                                        onClick = {
                                            showMenu = false
                                            navController.navigate(AppRoute.SubscriptionStatus.route)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Settings,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Historial de Pagos") },
                                        onClick = {
                                            showMenu = false
                                            navController.navigate(AppRoute.PaymentHistory.route)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.AutoMirrored.Filled.List,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cerrar Sesión") },
                                        onClick = {
                                            showMenu = false
                                            showLogoutDialog = true
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.AutoMirrored.Filled.ExitToApp,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (isTabActive) {
                NavigationBar(
                    containerColor = AccentAmberContainer
                ) {
                    items.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.title) },
                            label = { Text(item.title) },
                            selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                            onClick = {
                                if (item.route == AppRoute.InvoicesPaged.route) {
                                    navController.navigate(AppRoute.InvoicesPaged.route) {
                                        navController.graph.findStartDestination().route?.let { startRoute ->
                                            popUpTo(startRoute) {
                                                inclusive = false
                                            }
                                        }
                                        launchSingleTop = true
                                    }
                                } else {
                                    navController.navigate(item.route) {
                                        navController.graph.findStartDestination().route?.let { route ->
                                            popUpTo(route) {
                                                saveState = true
                                            }
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentRoute == AppRoute.Clients.route) {
                FloatingActionButton(onClick = { navController.navigate(AppRoute.AddClient.createRoute()) }) {
                    Icon(Icons.Default.Add, contentDescription = "Agregar Cliente")
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.InvoicesPaged.route,
            enterTransition = {
                if (targetState.destination.route in tabRoutes || !isAndroid) {
                    fadeIn(animationSpec = tween(if (isAndroid) 300 else 150))
                } else {
                    slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(300)
                    )
                }
            },
            exitTransition = {
                if (initialState.destination.route in tabRoutes || !isAndroid) {
                    fadeOut(animationSpec = tween(if (isAndroid) 300 else 150))
                } else {
                    slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(300)
                    )
                }
            },
            popEnterTransition = {
                if (targetState.destination.route in tabRoutes || !isAndroid) {
                    fadeIn(animationSpec = tween(if (isAndroid) 300 else 150))
                } else {
                    slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(300)
                    )
                }
            },
            popExitTransition = {
                if (initialState.destination.route in tabRoutes || !isAndroid) {
                    fadeOut(animationSpec = tween(if (isAndroid) 300 else 150))
                } else {
                    slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(300)
                    )
                }
            }
        ) {
            composable(AppRoute.InvoicesPaged.route) {
                Box(modifier = Modifier.padding(innerPadding)) {
                    InvoicesPageScreen(
                        onNavigationInvoice = { num ->
                            navController.navigate(
                                AppRoute.DetailInvoice.createRoute(
                                    num
                                )
                            )
                        },
                        onNavigationOrder = { clientId, orderId, factoryName ->
                            navController.navigate(
                                AppRoute.OrderDetail.createRoute(
                                    clientId,
                                    orderId,
                                    factoryName
                                )
                            )
                        }
                    )
                }
            }
            composable(AppRoute.Clients.route) {
                Box(modifier = Modifier.padding(innerPadding)) {
                    ClientsListScreen(
                        viewModel = clientsViewModel,
                        onOrdersClick = { id ->
                            navController.navigate(
                                AppRoute.ClientOrders.createRoute(
                                    id
                                )
                            )
                        },
                        onCurrentAccountClick = { id ->
                            navController.navigate(
                                AppRoute.Invoices.createRoute(
                                    id
                                )
                            )
                        },
                        onEditClientClick = { id, name ->
                            navController.navigate(AppRoute.AddClient.createRoute(id, name))
                        }
                    )
                }
            }
            composable(AppRoute.Agenda.route) {
                Box(modifier = Modifier.padding(innerPadding)) {
                    AgendaScreen(
                        onInvoiceClick = { num ->
                            navController.navigate(
                                AppRoute.DetailInvoice.createRoute(
                                    num
                                )
                            )
                        }
                    )
                }
            }
            composable(AppRoute.Commissions.route) {
                Box(modifier = Modifier.padding(innerPadding)) {
                    CommissionsScreen(
                        showDatePickerRequest = showCommissionDatePicker
                    )
                }
            }
            composable(AppRoute.CatalogArticles.route) {
                Box(modifier = Modifier.padding(innerPadding)) {
                    CatalogArticlesScreen()
                }
            }

            // Detail Screens
            composable(
                route = AppRoute.AddClient.BASE_ROUTE,
                arguments = listOf(
                    navArgument("id") { nullable = true; defaultValue = null },
                    navArgument("name") { nullable = true; defaultValue = null }
                )
            ) {
                val id = it.arguments?.getString("id")
                val name = it.arguments?.getString("name")
                AddClientScreen(
                    initialId = id,
                    initialName = name,
                    onBack = { navController.popBackStack() },
                    onNavigateToPlans = { navController.navigate(AppRoute.SubscriptionStatus.route) }
                )
            }

            composable(
                route = AppRoute.CreateOrder.BASE_ROUTE,
                arguments = listOf(
                    navArgument("clientId") { nullable = true; defaultValue = null },
                    navArgument("orderId") { nullable = true; defaultValue = null }
                )
            ) {
                val clientId = it.arguments?.getString("clientId")
                val orderId = it.arguments?.getString("orderId")
                CreateOrderScreen(
                    clientId = clientId,
                    orderId = orderId,
                    onBack = { navController.popBackStack() },
                    onManageFactories = { navController.navigate(AppRoute.Factories.route) }
                )
            }

            composable(route = AppRoute.Factories.route) {
                FactoryManagementScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoute.AddInvoice.BASE_ROUTE,
                arguments = listOf(
                    navArgument("clientId") { type = NavType.StringType; nullable = true },
                    navArgument("orderId") { type = NavType.StringType; nullable = true }
                )
            ) {
                val clientId = it.arguments?.getString("clientId") ?: return@composable
                val orderId = it.arguments?.getString("orderId")
                AddInvoiceScreen(
                    clientId = clientId,
                    orderId = orderId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoute.OrderDetail.BASE_ROUTE,
                arguments = listOf(
                    navArgument("clientId") { nullable = true; defaultValue = null },
                    navArgument("orderId") { nullable = true; defaultValue = null },
                    navArgument("factoryName") { nullable = true; defaultValue = null }
                )
            ) {
                val clientId = it.arguments?.getString("clientId") ?: return@composable
                val orderId = it.arguments?.getString("orderId") ?: return@composable
                val factoryName = it.arguments?.getString("factoryName") ?: return@composable
                OrderDetailScreen(
                    clientId = clientId,
                    orderId = orderId,
                    factoryName = factoryName,
                    onBack = { navController.popBackStack() },
                    onNavigateToInvoice = { invoiceNumber ->
                        navController.navigate(AppRoute.DetailInvoice.createRoute(invoiceNumber))
                    },
                    onEditOrder = { cId, oId ->
                        navController.navigate(AppRoute.CreateOrder.createRoute(cId, oId))
                    }
                )
            }

            composable(route = AppRoute.Profile.route) {
                ProfileScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(route = AppRoute.PaymentHistory.route) {
                PaymentHistoryScreen(
                    vm = subscriptionViewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToReceiptView = { navController.navigate(AppRoute.PaymentReceiptView.route) }
                )
            }

            composable(route = AppRoute.PaymentReceiptView.route) {
                PaymentReceiptScreen(
                    vm = subscriptionViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoute.ClientOrders.BASE_ROUTE,
                arguments = listOf(navArgument("clientId") { type = NavType.StringType })
            ) {
                val clientId = it.arguments?.getString("clientId") ?: return@composable
                ClientOrdersScreen(
                    clientId = clientId,
                    onBack = { navController.popBackStack() },
                    onAddOrder = { id ->
                        navController.navigate(AppRoute.CreateOrder.createRoute(id))
                    },
                    onOrderClick = { orderId, factoryName ->
                        navController.navigate(
                            AppRoute.OrderDetail.createRoute(
                                clientId,
                                orderId,
                                factoryName
                            )
                        )
                    },
                    onAssignInvoice = { orderId ->
                        navController.navigate(AppRoute.AddInvoice.createRoute(clientId, orderId))
                    }
                )
            }

            composable(
                route = AppRoute.Invoices.BASE_ROUTE,
                arguments = listOf(navArgument("clientId") { type = NavType.StringType })
            ) {
                val clientId = it.arguments?.getString("clientId") ?: return@composable
                val vm: InvoicesViewModel = koinViewModel(parameters = { parametersOf(clientId) })
                InvoicesScreen(
                    vm,
                    onBack = { navController.popBackStack() },
                    onNavigate = { navController.popBackStack() },
                    onInvoiceClick = { invoiceNumber ->
                        navController.navigate(AppRoute.DetailInvoice.createRoute(invoiceNumber))
                    }
                )
            }

            composable(
                route = AppRoute.DetailInvoice.BASE_ROUTE,
                arguments = listOf(navArgument("invoiceNumber") { type = NavType.StringType })
            ) {
                val invoiceNumber = it.arguments?.getString("invoiceNumber") ?: return@composable
                val vm: DetailInvoiceViewModel =
                    koinViewModel(parameters = { parametersOf(invoiceNumber) })

                DetailInvoiceScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() })
            }

            composable(route = AppRoute.SubscriptionStatus.route) {
                SubscriptionStatusScreen(
                    vm = subscriptionViewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToHistory = { navController.navigate(AppRoute.PaymentHistory.route) },
                    onNavigateToReceiptView = { navController.navigate(AppRoute.PaymentReceiptView.route) },
                    onLogout = { showLogoutDialog = true }
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Cerrar Sesión") },
            text = { Text("¿Estás seguro de que deseas cerrar sesión?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onLogout()
                }) {
                    Text("Sí, salir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (!isEmailVerified) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Correo electrónico no verificado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tu correo electrónico ($userEmail) aún no ha sido verificado.\n\n" +
                                "Por favor, revisa tu casilla de correo (o carpeta de spam) y haz clic en el enlace de verificación."
                    )
                    if (verificationMessage != null) {
                        Text(
                            text = verificationMessage!!,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isCheckingVerification) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                "Comprobando verificación...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    isCheckingVerification = true
                                    verificationMessage = null
                                    val verified = authRepo.checkIsEmailVerified()
                                    isCheckingVerification = false
                                    if (verified) {
                                        isEmailVerified = true
                                        currentUserProfile?.let { prof ->
                                            userService.saveUserProfile(prof.copy(isEmailVerified = true))
                                        }
                                        verificationMessage = "¡Correo verificado con éxito!"
                                    } else {
                                        verificationMessage =
                                            "El correo aún no figura como verificado. Revisa tu casilla."
                                    }
                                }
                            }
                        ) {
                            Text("¡Ya verifiqué!")
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    verificationMessage = null
                                    try {
                                        authRepo.sendEmailVerification()
                                        verificationMessage =
                                            "Correo de verificación re-enviado a $userEmail."
                                    } catch (e: Exception) {
                                        verificationMessage = "Error enviando correo: ${e.message}"
                                    }
                                }
                            }
                        ) {
                            Text("Reenviar Correo")
                        }
                    }

                    TextButton(
                        onClick = { onLogout() },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Cerrar Sesión", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }

    val overlay = invoicesPagedState.overlay
    if (overlay is InvoicesPagedViewModel.Overlay.UpdateApp) {
        val isForce = overlay.state == UpdateState.FORCE_UPDATE
        AlertDialog(
            onDismissRequest = {
                if (!isForce && !overlay.isDownloading) {
                    invoicesPagedViewModel.closeOverlay()
                }
            },
            title = {
                Text(if (isForce) "Actualización obligatoria" else "Nueva versión disponible")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isForce)
                            "Tu versión actual ya no es compatible. Por favor, actualiza la aplicación para continuar."
                        else
                            "Hay una nueva versión disponible para descargar."
                    )
                    if (overlay.releasesNotes.isNotBlank()) {
                        Text(
                            text = "Novedades:\n${overlay.releasesNotes}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (overlay.isDownloading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("Descargando actualización...")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !overlay.isDownloading,
                    onClick = {
                        invoicesPagedViewModel.updateApk(getAppInstaller())
                    }
                ) {
                    Text(if (overlay.isDownloading) "Descargando..." else "Actualizar ahora")
                }
            },
            dismissButton = {
                if (!isForce) {
                    TextButton(
                        enabled = !overlay.isDownloading,
                        onClick = { invoicesPagedViewModel.closeOverlay() }
                    ) {
                        Text("Ahora no")
                    }
                }
            }
        )
    }

    pendingDocument?.let { doc ->
        SelectClientForDocumentDialog(
            clientsViewModel = clientsViewModel,
            documentName = doc.fileName,
            onDismiss = {
                SharedDocumentHandler.clearPendingDocument()
            },
            onClientSelected = { clientId ->
                navController.navigate(AppRoute.AddInvoice.createRoute(clientId, null))
            }
        )
    }
}

data class NavigationItem(
    val title: String,
    val route: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
