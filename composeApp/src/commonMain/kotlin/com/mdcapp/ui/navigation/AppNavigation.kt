package com.mdcapp.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mdcapp.domain.config.AppConfig
import com.mdcapp.domain.entities.AppRoute
import com.mdcapp.ui.screens.LoginScreen
import com.mdcapp.ui.screens.MainScreen
import com.mdcapp.ui.screens.SignUpScreen
import com.mdcapp.ui.screens.SubscriptionStatusScreen
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(KoinExperimentalAPI::class)
@Composable
fun AppNavigation(startRoute: String) {
    val navController = rememberNavController()
    val authRepo: com.mdcapp.domain.repositories.AuthRepository = koinInject()
    val userService: com.mdcapp.data.service.UserService = koinInject()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    println("🔑 [MDC_SESSION] AppNavigation composed. startRoute: $startRoute, isLogged: ${authRepo.isLogged()}, user: ${authRepo.getCurrentUser()?.uid}")

    androidx.compose.runtime.LaunchedEffect(Unit) {
        authRepo.observeAuthState().collectLatest { user ->
            val currentRoute = navController.currentDestination?.route
            println("🔑 [MDC_SESSION] AppNavigation authState emitted -> user: ${user?.uid} (${user?.email}), currentRoute: $currentRoute")
            if (user != null && (currentRoute == AppRoute.Login.route || currentRoute == null)) {
                val profile = authRepo.getUserProfile()
                val foundAppType = profile?.appType ?: "null"
                println("🔑 [MDC_SESSION] AppNavigation authState profile fetched -> email: ${profile?.email}, appType: '$foundAppType', required: '${AppConfig.APP_VARIANT}'")
                if (profile != null && profile.appType.equals(
                        AppConfig.APP_VARIANT,
                        ignoreCase = true
                    )
                ) {
                    println("🚀 [MDC_SESSION] [Navigation] Sesión válida detectada, redirigiendo a Home...")
                    navController.navigate(AppRoute.Home.route) {
                        popUpTo(AppRoute.Login.route) { inclusive = true }
                    }
                } else {
                    println("❌ [MDC_SESSION] [Navigation] Sesión con appType no válido ('$foundAppType' != '${AppConfig.APP_VARIANT}'). Cerrando sesión...")
                    authRepo.logout()
                }
            }
        }
    }

    // Lógica de validación de perfil y suscripción en tiempo real
    androidx.compose.runtime.LaunchedEffect(Unit) {
        userService.observeUserProfile()
            .catch { println("⚠️ [MDC_SESSION] [Navigation] Error observando perfil: ${it.message}") }
            .collectLatest { profile ->
                val currentRoute = navController.currentDestination?.route
                val isLogged = authRepo.isLogged()
                println("🔑 [MDC_SESSION] AppNavigation userProfile emitted -> email: ${profile?.email}, appType: ${profile?.appType}, isLogged: $isLogged, currentRoute: $currentRoute")
                if (isLogged) {
                    if (profile == null) {
                        println("⚠️ [MDC_SESSION] User profile is null while logged in!")
                        return@collectLatest
                    }

                    // Validar variante de la aplicación (appType)
                    if (!profile.appType.equals(AppConfig.APP_VARIANT, ignoreCase = true)) {
                        println("❌ [MDC_SESSION] Mismatched appType (${profile.appType} != ${AppConfig.APP_VARIANT}). Logging out...")
                        scope.launch {
                            authRepo.logout()
                            if (currentRoute != AppRoute.Login.route) {
                                navController.navigate(AppRoute.Login.route) {
                                    popUpTo(AppRoute.Login.route) { inclusive = true }
                                }
                            }
                        }
                        return@collectLatest
                    }

                    // Lógica de validación de estado de suscripción (Opción B: Bloqueo Operativo)
                    val now = System.currentTimeMillis()
                    val isExpired =
                        profile.subscriptionExpiresAt < now && !profile.isManuallyEnabled
                    println("🔑 [MDC_SESSION] Subscription status -> expiresAt: ${profile.subscriptionExpiresAt}, now: $now, isExpired: $isExpired, isManuallyEnabled: ${profile.isManuallyEnabled}")
                }
            }
    }

    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        composable(route = AppRoute.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(AppRoute.Home.route) {
                        popUpTo(AppRoute.Login.route) { inclusive = true }
                    }
                },
                onRegisterClick = {
                    navController.navigate(AppRoute.SignUp.route)
                }
            )
        }

        composable(route = AppRoute.SignUp.route) {
            SignUpScreen(
                onBack = { navController.popBackStack() },
                onSignUpSuccess = {
                    navController.navigate(AppRoute.Home.route) {
                        popUpTo(AppRoute.SignUp.route) { inclusive = true }
                    }
                }
            )
        }

        composable(route = AppRoute.Home.route) {
            MainScreen(
                onLogout = {
                    scope.launch {
                        authRepo.logout()
                        navController.navigate(AppRoute.Login.route) {
                            popUpTo(AppRoute.Home.route) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(route = AppRoute.SubscriptionStatus.route) {
            SubscriptionStatusScreen(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(AppRoute.Home.route)
                    }
                },
                onLogout = {
                    scope.launch {
                        authRepo.logout()
                        navController.navigate(AppRoute.Login.route) {
                            popUpTo(AppRoute.Login.route) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
