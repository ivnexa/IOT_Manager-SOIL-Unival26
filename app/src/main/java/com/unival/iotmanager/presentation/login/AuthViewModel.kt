package com.unival.iotmanager.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthException
import com.unival.iotmanager.data.model.AuthUser
import com.unival.iotmanager.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthSession {
    data object Loading : AuthSession
    data object LoggedOut : AuthSession
    data class LoggedIn(val user: AuthUser) : AuthSession
}

data class LoginUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _session = MutableStateFlow<AuthSession>(AuthSession.Loading)
    val session: StateFlow<AuthSession> = _session.asStateFlow()

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _session.value = if (user == null) {
                    AuthSession.LoggedOut
                } else {
                    AuthSession.LoggedIn(user)
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        val trimmedEmail = email.trim()
        when {
            trimmedEmail.isBlank() -> {
                _loginState.value = LoginUiState(error = "Email wajib diisi.")
                return
            }
            !trimmedEmail.contains("@") -> {
                _loginState.value = LoginUiState(error = "Format email tidak valid.")
                return
            }
            password.isBlank() -> {
                _loginState.value = LoginUiState(error = "Password wajib diisi.")
                return
            }
            password.length < 6 -> {
                _loginState.value = LoginUiState(error = "Password minimal 6 karakter.")
                return
            }
        }

        viewModelScope.launch {
            _loginState.value = LoginUiState(isSubmitting = true)
            try {
                authRepository.signIn(trimmedEmail, password)
                _loginState.value = LoginUiState()
            } catch (error: Exception) {
                _loginState.value = LoginUiState(error = error.toLoginMessage())
            }
        }
    }

    fun signOut() {
        authRepository.signOut()
    }

    fun clearError() {
        _loginState.value = _loginState.value.copy(error = null)
    }

    private fun Exception.toLoginMessage(): String = when (this) {
        is FirebaseAuthException -> when (errorCode) {
            "ERROR_INVALID_EMAIL" -> "Format email tidak valid."
            "ERROR_WRONG_PASSWORD" -> "Password salah."
            "ERROR_USER_NOT_FOUND" -> "Akun dengan email tersebut tidak ditemukan."
            "ERROR_USER_DISABLED" -> "Akun dinonaktifkan."
            "ERROR_TOO_MANY_REQUESTS" -> "Terlalu banyak percobaan. Coba lagi beberapa saat."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Tidak ada koneksi internet."
            "ERROR_INVALID_CREDENTIAL" -> "Email atau password salah."
            else -> "Autentikasi gagal: ${message ?: errorCode}"
        }
        else -> message ?: "Terjadi kesalahan saat login."
    }
}
