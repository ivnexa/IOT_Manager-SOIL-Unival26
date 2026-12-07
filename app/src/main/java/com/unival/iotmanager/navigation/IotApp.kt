package com.unival.iotmanager.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unival.iotmanager.di.AppContainer
import com.unival.iotmanager.presentation.AppViewModelFactory
import com.unival.iotmanager.presentation.login.AuthSession
import com.unival.iotmanager.presentation.login.AuthViewModel
import com.unival.iotmanager.presentation.login.LoginScreen

@Composable
fun IotApp(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val authViewModel: AuthViewModel = viewModel(factory = factory)
    val session by authViewModel.session.collectAsStateWithLifecycle()
    val loginState by authViewModel.loginState.collectAsStateWithLifecycle()

    when (val current = session) {
        AuthSession.Loading -> SplashContent(modifier = modifier)
        AuthSession.LoggedOut -> LoginScreen(
            state = loginState,
            onSignIn = authViewModel::signIn,
            onClearError = authViewModel::clearError,
        )
        is AuthSession.LoggedIn -> MainScaffold(
            factory = factory,
            onLogout = authViewModel::signOut,
            modifier = modifier,
        )
    }
}

@Composable
private fun SplashContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(48.dp))
            Text(
                text = "IOT Manager",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Memeriksa sesi login...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}
