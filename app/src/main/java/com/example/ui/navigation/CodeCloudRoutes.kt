package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface CodeCloudRoute {
    @Serializable data object Splash : CodeCloudRoute
    @Serializable data object Onboarding : CodeCloudRoute
    @Serializable data class AccountSetup(val accountId: Long? = null) : CodeCloudRoute
    @Serializable data object Dialer : CodeCloudRoute
    @Serializable data object Contacts : CodeCloudRoute
    @Serializable data object Favorites : CodeCloudRoute
    @Serializable data object Recents : CodeCloudRoute
    @Serializable data class ContactDetails(val contactKey: String) : CodeCloudRoute
    @Serializable data object Accounts : CodeCloudRoute
    @Serializable data object Settings : CodeCloudRoute
    @Serializable data object About : CodeCloudRoute
    @Serializable data object IncomingCall : CodeCloudRoute
    @Serializable data object ActiveCall : CodeCloudRoute
}
