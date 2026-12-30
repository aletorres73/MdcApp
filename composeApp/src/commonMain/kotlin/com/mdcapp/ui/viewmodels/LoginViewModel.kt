package com.mdcapp.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.domain.config.AppConfig
import com.mdcapp.domain.repositories.AuthRepository
import com.mdcapp.domain.service.AnalyticsService
import com.mdcapp.domain.utils.isValidEmail
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val analytics: AnalyticsService
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    init {
        analytics.logScreenView("Login")
    }

    data class UiState(
        val isLoading: Boolean = false,
        val error: String? = null,
        val isSuccess: Boolean = false
    )

    fun login(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Complete todos los campos") }
            return
        }
        if (!trimmedEmail.isValidEmail()) {
            _state.update { it.copy(error = "Ingrese un correo electrónico válido") }
            return
        }

        println("🔑 [MDC_SESSION] LoginViewModel.login() started for: $trimmedEmail")
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val user = authRepository.login(trimmedEmail, password)
                if (user != null) {
                    val profile = authRepository.getUserProfile()
                    val foundAppType = profile?.appType ?: "null"
                    println("🔑 [MDC_SESSION] LoginViewModel.login() profile fetched -> email: ${profile?.email}, appType: '$foundAppType', required: '${AppConfig.APP_VARIANT}'")

                    if (profile == null || !profile.appType.equals(
                            AppConfig.APP_VARIANT,
                            ignoreCase = true
                        )
                    ) {
                        println("❌ [MDC_SESSION] LoginViewModel.login() failed: appType mismatch ('$foundAppType' != '${AppConfig.APP_VARIANT}')")
                        authRepository.logout()
                        analytics.logEvent(
                            "login_failure",
                            mapOf(
                                "email" to email,
                                "reason" to "app_variant_mismatch",
                                "appType" to foundAppType
                            )
                        )
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Este usuario no está habilitado para la aplicación ${AppConfig.APP_NAME}."
                            )
                        }
                        return@launch
                    }
                    println("🔑 [MDC_SESSION] LoginViewModel.login() success for uid: ${user.uid}")
                    analytics.logEvent("login_success", mapOf("email" to email))
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                } else {
                    println("❌ [MDC_SESSION] LoginViewModel.login() failed: user returned null")
                    analytics.logEvent(
                        "login_failure",
                        mapOf("email" to email, "reason" to "invalid_credentials")
                    )
                    _state.update { it.copy(isLoading = false, error = "Credenciales inválidas") }
                }
            } catch (e: Exception) {
                println("❌ [MDC_SESSION] LoginViewModel.login() exception: ${e.message}")
                e.printStackTrace()
                Napier.e("Login error", e)
                analytics.logEvent("login_error", mapOf("email" to email, "error" to e.message))
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Error desconocido"
                    )
                }
            }
        }
    }

    fun resetState() {
        _state.update { UiState() }
    }
}

