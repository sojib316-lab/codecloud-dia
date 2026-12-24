package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.repository.CallHistoryRepository
import com.example.data.repository.ContactsRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.SipAccountRepository
import com.example.security.AndroidKeystorePasswordCipher
import com.example.security.PasswordCipher
import com.example.service.CallAudioHelper
import com.example.service.CallNotificationHelper
import com.example.sip.SipEngineManager
import com.example.telecom.TelecomCallBridge

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val passwordCipher: PasswordCipher = AndroidKeystorePasswordCipher()
    val database: AppDatabase = AppDatabase.getInstance(appContext)

    val sipAccountRepository = SipAccountRepository(
        dao = database.sipAccountDao(),
        passwordCipher = passwordCipher
    )

    val callHistoryRepository = CallHistoryRepository(
        dao = database.callHistoryDao()
    )

    val contactsRepository = ContactsRepository(
        context = appContext,
        favoriteDao = database.favoriteContactDao(),
        localContactDao = database.localContactDao()
    )

    val settingsRepository = SettingsRepository(
        dao = database.appSettingsDao()
    )

    val notificationHelper = CallNotificationHelper(appContext)
    val audioHelper = CallAudioHelper(appContext)
    val telecomBridge = TelecomCallBridge(appContext)

    val sipEngineManager = SipEngineManager(
        context = appContext,
        accountRepository = sipAccountRepository,
        callHistoryRepository = callHistoryRepository,
        contactsRepository = contactsRepository,
        settingsRepository = settingsRepository,
        notificationHelper = notificationHelper,
        audioHelper = audioHelper,
        telecomBridge = telecomBridge
    )
}
