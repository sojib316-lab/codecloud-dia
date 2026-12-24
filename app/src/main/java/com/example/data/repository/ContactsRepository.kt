package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.local.dao.FavoriteContactDao
import com.example.data.local.dao.LocalContactDao
import com.example.data.local.entity.FavoriteContactEntity
import com.example.data.local.entity.LocalContactEntity
import com.example.domain.model.ContactItem
import com.example.domain.model.SipUriFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class ContactsRepository(
    private val context: Context,
    private val favoriteDao: FavoriteContactDao,
    private val localContactDao: LocalContactDao
) {
    private val systemContactsState = MutableStateFlow<List<ContactItem>>(emptyList())

    val favoritesFlow: Flow<List<ContactItem>> = favoriteDao.observeAllFavorites().mapToContactItems()

    val allContactsFlow: Flow<List<ContactItem>> = combine(
        systemContactsState,
        localContactDao.observeLocalContacts(),
        favoriteDao.observeAllFavorites()
    ) { systemContacts, localContacts, favorites ->
        val favoriteKeys = favorites.map { it.contactKey }.toSet()

        val manualItems = localContacts.map { local ->
            val key = "manual:${local.id}"
            ContactItem(
                contactKey = key,
                displayName = local.displayName,
                phoneNumbers = listOf(local.numberOrUri),
                photoUri = null,
                isFavorite = key in favoriteKeys,
                isManual = true,
                localContactId = local.id
            )
        }

        val mergedSystem = systemContacts.map { item ->
            item.copy(isFavorite = item.contactKey in favoriteKeys)
        }

        (manualItems + mergedSystem).sortedBy { it.displayName.lowercase() }
    }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun refreshSystemContacts() {
        if (!hasContactsPermission()) {
            systemContactsState.value = emptyList()
            return
        }
        val loaded = withContext(Dispatchers.IO) {
            querySystemContactsReadOnly()
        }
        systemContactsState.value = loaded
    }

    suspend fun addManualContact(displayName: String, numberOrUri: String, notes: String = ""): Long {
        val entity = LocalContactEntity(
            displayName = displayName.trim(),
            numberOrUri = numberOrUri.trim(),
            notes = notes.trim(),
            createdAt = System.currentTimeMillis()
        )
        return localContactDao.insertLocalContact(entity)
    }

    suspend fun deleteManualContact(localContactId: Long) {
        val key = "manual:$localContactId"
        favoriteDao.deleteByContactKey(key)
        localContactDao.deleteById(localContactId)
    }

    suspend fun toggleFavorite(contact: ContactItem) {
        val existing = favoriteDao.getByContactKey(contact.contactKey)
        if (existing != null) {
            favoriteDao.deleteByContactKey(contact.contactKey)
        } else {
            favoriteDao.insertFavorite(
                FavoriteContactEntity(
                    contactKey = contact.contactKey,
                    displayName = contact.displayName,
                    numberOrUri = contact.primaryNumber,
                    photoUri = contact.photoUri,
                    isManual = contact.isManual,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun resolveContactName(remoteAddressOrNumber: String): String? {
        val needle = normalizeForMatch(SipUriFormatter.extractDisplayNumber(remoteAddressOrNumber))
        if (needle.isEmpty()) return null

        val localMatch = localContactDao.getLocalContactsOnce().firstOrNull { local ->
            normalizeForMatch(SipUriFormatter.extractDisplayNumber(local.numberOrUri)) == needle
        }
        if (localMatch != null) return localMatch.displayName

        val systemMatch = systemContactsState.value.firstOrNull { contact ->
            contact.phoneNumbers.any { num ->
                val normalizedNum = normalizeForMatch(SipUriFormatter.extractDisplayNumber(num))
                normalizedNum == needle ||
                    (needle.length >= 7 && normalizedNum.endsWith(needle.takeLast(7)))
            }
        }
        return systemMatch?.displayName
    }

    private fun querySystemContactsReadOnly(): List<ContactItem> {
        val contactMap = linkedMapOf<String, MutableContactBuilder>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val contactId = cursor.getLong(idIdx)
                    val lookupKey = cursor.getString(lookupIdx) ?: contactId.toString()
                    val key = "sys:$lookupKey"
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val number = cursor.getString(numberIdx)?.trim().orEmpty()
                    val photoUri = cursor.getString(photoIdx)
                    if (number.isBlank()) continue

                    val builder = contactMap.getOrPut(key) {
                        MutableContactBuilder(
                            contactKey = key,
                            displayName = name.ifBlank { number },
                            photoUri = photoUri
                        )
                    }
                    val normalizedExisting = builder.numbers.map { normalizeForMatch(it) }
                    if (normalizeForMatch(number) !in normalizedExisting) {
                        builder.numbers.add(number)
                    }
                }
            }
        }
        return contactMap.values.map {
            ContactItem(
                contactKey = it.contactKey,
                displayName = it.displayName,
                phoneNumbers = it.numbers.toList(),
                photoUri = it.photoUri,
                isFavorite = false,
                isManual = false
            )
        }
    }

    private fun Flow<List<FavoriteContactEntity>>.mapToContactItems(): Flow<List<ContactItem>> =
        kotlinx.coroutines.flow.flow {
            collect { entities ->
                emit(
                    entities.map { entity ->
                        ContactItem(
                            contactKey = entity.contactKey,
                            displayName = entity.displayName,
                            phoneNumbers = listOf(entity.numberOrUri),
                            photoUri = entity.photoUri,
                            isFavorite = true,
                            isManual = entity.isManual,
                            localContactId = if (entity.isManual) {
                                entity.contactKey.removePrefix("manual:").toLongOrNull()
                            } else null
                        )
                    }
                )
            }
        }

    private fun normalizeForMatch(value: String): String {
        val cleaned = value.trim()
        return if (cleaned.any { it.isLetter() }) {
            cleaned.lowercase()
        } else {
            cleaned.filter { it.isDigit() || it == '+' }
        }
    }

    private class MutableContactBuilder(
        val contactKey: String,
        val displayName: String,
        val photoUri: String?,
        val numbers: MutableList<String> = mutableListOf()
    )
}
