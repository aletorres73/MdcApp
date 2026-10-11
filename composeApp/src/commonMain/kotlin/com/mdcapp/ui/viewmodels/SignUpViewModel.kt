package com.mdcapp.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdcapp.data.service.UserService
import com.mdcapp.domain.config.AppConfig
import com.mdcapp.domain.entities.UserModel
import com.mdcapp.domain.repositories.AuthRepository
import com.mdcapp.domain.service.AnalyticsService
import com.mdcapp.domain.utils.isValidEmail
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignUpViewModel(
    private val authRepository: AuthRepository,
    private val userService: UserService,
    private val analytics: AnalyticsService
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    init {
        analytics.logScreenView("SignUp")
    }

    data class UiState(
        val isLoading: Boolean = false,
        val error: String? = null,
        val isSuccess: Boolean = false
    )

    fun register(
        name: String,
        lastName: String,
        email: String,
        password: String,
        confirm: String
    ) {
        val trimmedName = name.trim()
        val trimmedLastName = lastName.trim()
        val trimmedEmail = email.trim()

        if (trimmedName.isBlank() || trimmedLastName.isBlank() || trimmedEmail.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Complete todos los campos") }
            return
        }
        if (!trimmedEmail.isValidEmail()) {
            _state.update { it.copy(error = "Ingrese un correo electrónico válido (ej. usuario@dominio.com)") }
            return
        }
        if (password != confirm) {
            _state.update { it.copy(error = "Las contraseñas no coinciden") }
            return
        }
        if (password.length < 6) {
            _state.update { it.copy(error = "La contraseña debe tener al menos 6 caracteres") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                // Verificar previamente si el correo ya existe en Firestore
                if (userService.isEmailRegistered(trimmedEmail)) {
                    println("❌ [MDC_SESSION] SignUpViewModel.register() failed: Email '$trimmedEmail' is already registered in Firestore")
                    analytics.logEvent(
                        "sign_up_failure",
                        mapOf("email" to trimmedEmail, "reason" to "email_already_exists")
                    )
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "El correo electrónico $trimmedEmail ya se encuentra registrado en el sistema."
                        )
                    }
                    return@launch
                }

                val appUser = authRepository.register(trimmedEmail, password)
                if (appUser != null) {
                    val trialDurationMs = 30L * 24 * 60 * 60 * 1000L
                    val trialExpiration = System.currentTimeMillis() + trialDurationMs

                    val newUserProfile = UserModel(
                        uid = appUser.uid,
                        name = trimmedName,
                        lastName = trimmedLastName,
                        email = trimmedEmail,
                        isNewUser = true,
                        subscriptionExpiresAt = trialExpiration,
                        isManuallyEnabled = false,
                        paymentHistory = emptyList(),
                        appType = AppConfig.APP_VARIANT
                    )

                    try {
                        authRepository.saveUserProfile(newUserProfile)
                    } catch (e: Exception) {
                        Napier.e("Error guardando perfil en Firestore", e)
                    }

                    // Enviar correo de verificación posterior a la creación del usuario
                    try {
                        authRepository.sendEmailVerification()
                        println("📧 [MDC_SESSION] Correo de verificación solicitado para $trimmedEmail")
                    } catch (e: Exception) {
                        println("⚠️ [MDC_SESSION] Error enviando correo de verificación: ${e.message}")
                    }

                    analytics.logEvent("sign_up_success", mapOf("email" to trimmedEmail))
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                } else {
                    analytics.logEvent(
                        "sign_up_failure",
                        mapOf("email" to trimmedEmail, "reason" to "unknown")
                    )
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Error al registrar usuario. Email ya en uso o inválido."
                        )
                    }
                }
            } catch (e: Exception) {
                Napier.e("SignUp error", e)
                analytics.logEvent(
                    "sign_up_error",
                    mapOf("email" to trimmedEmail, "error" to e.message)
                )
                val errorMessage =
                    if (e.message?.contains("EMAIL_EXISTS", ignoreCase = true) == true ||
                        e.message?.contains("already in use", ignoreCase = true) == true
                    ) {
                        "El correo electrónico $trimmedEmail ya se encuentra registrado en el sistema. Puedes iniciar sesión con tus credenciales."
                    } else {
                        e.message ?: "Error desconocido al registrar usuario."
                    }
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = errorMessage
                    )
                }
            }
        }
    }

    fun resetState() {
        _state.update { UiState() }
    }
}

