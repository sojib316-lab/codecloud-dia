package com.example.data.repository

import com.example.data.local.dao.SipAccountDao
import com.example.data.local.entity.SipAccountEntity
import com.example.domain.model.SipAccount
import com.example.domain.model.SipTransport
import com.example.security.PasswordCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SipAccountRepository(
    private val dao: SipAccountDao,
    private val passwordCipher: PasswordCipher
) {
    val accountsFlow: Flow<List<SipAccount>> = dao.observeAllAccounts().map { list ->
        list.map { it.toDomain(decryptPassword = false) }
    }

    suspend fun getAllAccountsWithCredentials(): List<SipAccount> =
        dao.getAllAccountsOnce().map { it.toDomain(decryptPassword = true) }

    suspend fun getAccountWithCredentials(id: Long): SipAccount? =
        dao.getAccountById(id)?.toDomain(decryptPassword = true)

    suspend fun getDefaultEnabledAccountWithCredentials(): SipAccount? {
        val defaultAccount = dao.getDefaultEnabledAccount()
        if (defaultAccount != null) return defaultAccount.toDomain(decryptPassword = true)
        return dao.getAllAccountsOnce().firstOrNull { it.isEnabled }?.toDomain(decryptPassword = true)
    }

    suspend fun saveAccount(account: SipAccount): Long {
        val now = System.currentTimeMillis()
        val existing = if (account.id > 0) dao.getAccountById(account.id) else null
        val allExisting = dao.getAllAccountsOnce()
        val shouldBeDefault = account.isDefault || allExisting.isEmpty()

        val encryptedPwd = when {
            account.password.isNotEmpty() -> passwordCipher.encrypt(account.password)
            existing != null -> existing.encryptedPassword
            else -> ""
        }

        val entity = SipAccountEntity(
            id = account.id,
            displayName = account.displayName.trim(),
            username = account.username.trim(),
            encryptedPassword = encryptedPwd,
            domain = account.domain.trim(),
            port = account.port,
            transport = account.transport.name,
            proxy = account.proxy.trim(),
            outboundProxy = account.outboundProxy.trim(),
            isEnabled = account.isEnabled,
            isDefault = shouldBeDefault,
            registrationExpiresSeconds = account.registrationExpiresSeconds,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        val savedId = if (entity.id == 0L) {
            dao.insertAccount(entity)
        } else {
            dao.updateAccount(entity)
            entity.id
        }

        if (shouldBeDefault) {
            dao.setDefaultAccount(savedId, now)
        }
        return savedId
    }

    suspend fun setDefaultAccount(id: Long) {
        dao.setDefaultAccount(id)
    }

    suspend fun setAccountEnabled(id: Long, enabled: Boolean) {
        dao.setEnabled(id, enabled, System.currentTimeMillis())
    }

    suspend fun deleteAccount(id: Long) {
        val wasDefault = dao.getAccountById(id)?.isDefault == true
        dao.deleteAccountById(id)
        if (wasDefault) {
            val next = dao.getAllAccountsOnce().firstOrNull()
            if (next != null) {
                dao.setDefaultAccount(next.id)
            }
        }
    }

    private fun SipAccountEntity.toDomain(decryptPassword: Boolean): SipAccount {
        val plainPassword = if (decryptPassword && encryptedPassword.isNotEmpty()) {
            runCatching { passwordCipher.decrypt(encryptedPassword) }.getOrDefault("")
        } else {
            ""
        }
        return SipAccount(
            id = id,
            displayName = displayName,
            username = username,
            password = plainPassword,
            domain = domain,
            port = port,
            transport = SipTransport.fromString(transport),
            proxy = proxy,
            outboundProxy = outboundProxy,
            isEnabled = isEnabled,
            isDefault = isDefault,
            registrationExpiresSeconds = registrationExpiresSeconds,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}
