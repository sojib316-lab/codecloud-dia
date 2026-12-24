package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.CallHistoryRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.SipAccountRepository
import com.example.domain.model.CallType
import com.example.domain.model.SipAccount
import com.example.domain.model.SipTransport
import com.example.domain.model.ThemeMode
import com.example.security.PasswordCipher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase

    private val testCipher = object : PasswordCipher {
        override fun encrypt(plainText: String): String =
            if (plainText.isEmpty()) "" else "enc:" + plainText.reversed()

        override fun decrypt(cipherText: String): String =
            if (cipherText.startsWith("enc:")) cipherText.removePrefix("enc:").reversed() else ""
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name matches CodeCloud.BD Dial`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CodeCloud.BD Dial", appName)
    }

    @Test
    fun `sip account password is encrypted in database and decrypted on credential load`() = runBlocking {
        val repo = SipAccountRepository(db.sipAccountDao(), testCipher)
        val id = repo.saveAccount(
            SipAccount(
                displayName = "Office",
                username = "1001",
                password = "MySecretSipPassword!",
                domain = "sip.example.com",
                port = 5061,
                transport = SipTransport.TLS,
                isDefault = true
            )
        )

        val rawEntity = db.sipAccountDao().getAccountById(id)!!
        assertNotEquals("MySecretSipPassword!", rawEntity.encryptedPassword)
        assertTrue(rawEntity.encryptedPassword.startsWith("enc:"))

        val uiAccounts = repo.accountsFlow.first()
        assertEquals(1, uiAccounts.size)
        // UI stream should not expose decrypted secret
        assertEquals("", uiAccounts.first().password)

        val credentialAccount = repo.getAccountWithCredentials(id)!!
        assertEquals("MySecretSipPassword!", credentialAccount.password)
    }

    @Test
    fun `call history repository records, searches, and clears entries`() = runBlocking {
        val repo = CallHistoryRepository(db.callHistoryDao())
        repo.recordCall(
            remoteNumber = "1002",
            contactName = "Alice",
            callType = CallType.OUTGOING,
            durationSeconds = 95,
            accountId = 1L,
            accountLabel = "Office",
            isEncryptedMedia = true
        )
        repo.recordCall(
            remoteNumber = "1003",
            contactName = null,
            callType = CallType.MISSED,
            durationSeconds = 0,
            accountId = 1L,
            accountLabel = "Office",
            isEncryptedMedia = false
        )

        val all = repo.observeAllCalls().first()
        assertEquals(2, all.size)

        val searchAlice = repo.searchCalls("Alice").first()
        assertEquals(1, searchAlice.size)
        assertEquals("1002", searchAlice.first().remoteNumber)

        repo.clearAll()
        assertTrue(repo.observeAllCalls().first().isEmpty())
    }

    @Test
    fun `settings repository persists theme and onboarding state`() = runBlocking {
        val repo = SettingsRepository(db.appSettingsDao())
        repo.markOnboardingCompleted()
        repo.updateSettings { it.copy(themeMode = ThemeMode.DARK, mandatorySrtp = true) }

        val saved = repo.getSettingsOnce()
        assertTrue(saved.onboardingCompleted)
        assertEquals(ThemeMode.DARK, saved.themeMode)
        assertTrue(saved.mandatorySrtp)
    }
}
