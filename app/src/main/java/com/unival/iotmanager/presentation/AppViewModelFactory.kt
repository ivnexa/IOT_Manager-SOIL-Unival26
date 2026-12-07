package com.unival.iotmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.unival.iotmanager.di.AppContainer
import com.unival.iotmanager.presentation.control.ControlViewModel
import com.unival.iotmanager.presentation.dashboard.DashboardViewModel
import com.unival.iotmanager.presentation.history.HistoryViewModel
import com.unival.iotmanager.presentation.login.AuthViewModel
import com.unival.iotmanager.presentation.settings.SettingsViewModel

/**
 * Small manual factory that wires ViewModels with the application container.
 * It replaces Hilt while preserving constructor injection and testability.
 */
class AppViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel: ViewModel = when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(container.authRepository)

            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(container.deviceRepository, container.alertEngine)

            modelClass.isAssignableFrom(ControlViewModel::class.java) ->
                ControlViewModel(container.deviceRepository, container.alertEngine)

            modelClass.isAssignableFrom(HistoryViewModel::class.java) ->
                HistoryViewModel(container.deviceRepository)

            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container.deviceRepository)

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return viewModel as T
    }
}
