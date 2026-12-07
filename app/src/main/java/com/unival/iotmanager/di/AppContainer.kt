package com.unival.iotmanager.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.unival.iotmanager.data.firebase.FirebaseAuthRepository
import com.unival.iotmanager.data.firebase.FirebaseDeviceRepository
import com.unival.iotmanager.data.repository.AuthRepository
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.domain.usecase.AlertEngine
import com.unival.iotmanager.notifications.NotificationHelper

/**
 * Manual dependency container.
 *
 * The project intentionally uses constructor injection with a single application-scoped
 * container instead of Hilt. This keeps the sample lightweight and avoids code generation;
 * the object graph can be replaced by Hilt modules without changing ViewModels or screens.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firebaseDatabase: FirebaseDatabase = FirebaseDatabase.getInstance()

    val authRepository: AuthRepository = FirebaseAuthRepository(firebaseAuth)

    val deviceRepository: DeviceRepository = FirebaseDeviceRepository(firebaseDatabase)

    val notificationHelper: NotificationHelper = NotificationHelper(appContext)

    val alertEngine: AlertEngine = AlertEngine(
        context = appContext,
        notificationHelper = notificationHelper,
    )
}
