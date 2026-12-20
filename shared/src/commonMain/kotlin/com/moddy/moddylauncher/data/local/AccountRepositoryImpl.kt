package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.AccountType
import com.moddy.moddylauncher.domain.model.AccountsStore
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class AccountRepositoryImpl(
    private val userRepository: UserRepository,
    private val microsoftAuthRepository: MicrosoftAuthRepository,
    private val json: Json,
    private val file: File = LauncherPaths.accountsFile,
) : AccountRepository {

    private val lock = Any()
    private val _accounts = MutableStateFlow<List<MinecraftAccount>>(emptyList())
    private val _activeAccount = MutableStateFlow<MinecraftAccount?>(null)

    init {
        loadFromDisk()
    }

    override fun observeAccounts(): StateFlow<List<MinecraftAccount>> = _accounts.asStateFlow()
    override fun observeActiveAccount(): StateFlow<MinecraftAccount?> = _activeAccount.asStateFlow()
    override fun getActiveAccount(): MinecraftAccount? = _activeAccount.value

    override fun saveAccount(account: MinecraftAccount, makeActive: Boolean): MinecraftAccount {
        synchronized(lock) {
            val updated = _accounts.value
                .filterNot { it.id == account.id || (it.type == AccountType.OFFLINE && account.type == AccountType.OFFLINE && it.username.equals(account.username, ignoreCase = true)) } + account
            val activeId = if (makeActive || _activeAccount.value == null) account.id else _activeAccount.value?.id
            persistAndEmit(updated, activeId)
            return account
        }
    }

    override fun addOfflineAccount(username: String): MinecraftAccount {
        val clean = CreateUserUseCase.sanitizeUsername(username)
        require(clean.length >= 3) { "Usa al menos 3 caracteres (letras, numeros o _)." }
        val offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:$clean".toByteArray(Charsets.UTF_8)).toString()
        val account = MinecraftAccount(
            id = offlineUuid,
            username = clean,
            type = AccountType.OFFLINE,
        )
        return saveAccount(account, makeActive = true)
    }

    override fun setActiveAccount(accountId: String) {
        synchronized(lock) {
            if (_accounts.value.none { it.id == accountId }) return
            persistAndEmit(_accounts.value, accountId)
        }
    }

    override fun removeAccount(accountId: String) {
        synchronized(lock) {
            val remaining = _accounts.value.filterNot { it.id == accountId }
            val nextActive = if (_activeAccount.value?.id == accountId) {
                remaining.firstOrNull()?.id
            } else {
                _activeAccount.value?.id
            }
            persistAndEmit(remaining, nextActive)
        }
    }

    override fun clearAllAccounts() {
        synchronized(lock) {
            _accounts.value = emptyList()
            _activeAccount.value = null
            syncLegacyUserRepo(null)
            runCatching { if (file.exists()) file.delete() }
        }
    }

    override suspend fun ensureFreshActiveAccount(): MinecraftAccount? {
        val current = getActiveAccount() ?: return null
        if (!current.isOfficial || !current.isTokenExpired()) {
            return current
        }
        return runCatching {
            val refreshed = microsoftAuthRepository.refreshAccount(current)
            saveAccount(refreshed, makeActive = true)
        }.getOrElse {
            throw it
        }
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            val store = if (file.exists()) {
                runCatching { json.decodeFromString<AccountsStore>(file.readText()) }.getOrNull()
            } else {
                null
            }

            if (store != null && store.accounts.isNotEmpty()) {
                val active = store.accounts.find { it.id == store.activeAccountId } ?: store.accounts.first()
                _accounts.value = store.accounts
                _activeAccount.value = active
                syncLegacyUserRepo(active)
                return
            }

            // Seamless migration from legacy SQLite single offline user
            val legacyUser = runCatching { userRepository.getUser() }.getOrNull()
            if (legacyUser != null) {
                val migrated = MinecraftAccount(
                    id = legacyUser.uuid,
                    username = legacyUser.username,
                    type = AccountType.OFFLINE,
                )
                persistAndEmit(listOf(migrated), migrated.id)
            }
        }
    }

    private fun persistAndEmit(accounts: List<MinecraftAccount>, activeId: String?) {
        val resolvedActive = accounts.find { it.id == activeId } ?: accounts.firstOrNull()
        _accounts.value = accounts
        _activeAccount.value = resolvedActive
        syncLegacyUserRepo(resolvedActive)

        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(
                json.encodeToString(
                    AccountsStore(
                        accounts = accounts,
                        activeAccountId = resolvedActive?.id,
                    ),
                ),
            )
        }
    }

    private fun syncLegacyUserRepo(active: MinecraftAccount?) {
        runCatching {
            if (active != null) {
                userRepository.saveUser(active.toUserData())
            } else {
                userRepository.deleteUser()
            }
        }
    }
}
