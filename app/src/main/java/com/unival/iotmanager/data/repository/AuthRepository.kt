package com.unival.iotmanager.data.repository

import com.unival.iotmanager.data.model.AuthUser
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUser: Flow<AuthUser?>

    suspend fun signIn(email: String, password: String)

    fun signOut()
}
