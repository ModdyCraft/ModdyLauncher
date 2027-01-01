package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.domain.model.AccountType
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.UserRepository

/**
 * [UserRepository] backed directly by [AccountRepository] (`accounts.json`),
 * avoiding any duplicate user storage or SQLite database dependency.
 */
class AccountBackedUserRepository(
    private val accountRepository: AccountRepository,
) : UserRepository {

    override fun getUser(): UserData? =
        accountRepository.getActiveAccount()?.toUserData()

    override fun saveUser(user: UserData) {
        val existing = accountRepository.observeAccounts().value.find { it.id == user.uuid }
        val account = existing?.copy(username = user.username) ?: MinecraftAccount(
            id = user.uuid,
            username = user.username,
            type = AccountType.OFFLINE,
        )
        accountRepository.saveAccount(account, makeActive = true)
    }

    override fun deleteUser() {
        accountRepository.clearAllAccounts()
    }
}
