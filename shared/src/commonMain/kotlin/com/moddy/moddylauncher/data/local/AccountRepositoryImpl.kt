package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.AccountType
import com.moddy.moddylauncher.domain.model.AccountsStore
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.*

class AccountRepositoryImpl(
    private val userRepository: UserRepository? = null,
    private val microsoftAuthRepository: MicrosoftAuthRepository,
    private val json: Json,
    private val file: File = LauncherPaths.accountsFile,
) : AccountRepository {

    private val lock = Any()
    private val refreshMutex = Mutex()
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
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                "ACCOUNT",
                "Saved ${account.type.name} account '${account.username}' (active=$makeActive)",
            )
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
            val target = _accounts.value.find { it.id == accountId } ?: return
            persistAndEmit(_accounts.value, accountId)
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                "ACCOUNT",
                "Switched active account to '${target.username}' (${target.type.name})",
            )
        }
    }

    override fun removeAccount(accountId: String) {
        synchronized(lock) {
            val removed = _accounts.value.find { it.id == accountId }
            val remaining = _accounts.value.filterNot { it.id == accountId }
            val nextActive = if (_activeAccount.value?.id == accountId) {
                remaining.firstOrNull()?.id
            } else {
                _activeAccount.value?.id
            }
            persistAndEmit(remaining, nextActive)
            if (removed != null) {
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                    "ACCOUNT",
                    "Removed ${removed.type.name} account '${removed.username}'",
                )
            }
        }
    }

    override fun clearAllAccounts() {
        synchronized(lock) {
            _accounts.value = emptyList()
            _activeAccount.value = null
            syncLegacyUserRepo(null)
            runCatching { if (file.exists()) file.delete() }
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn("ACCOUNT", "Cleared all saved accounts")
        }
    }

    override suspend fun ensureFreshActiveAccount(): MinecraftAccount? = refreshMutex.withLock {
        val current = getActiveAccount() ?: return@withLock null
        if (!current.isOfficial || !current.isTokenExpired()) {
            return@withLock current
        }
        return@withLock try {
            val refreshed = microsoftAuthRepository.refreshAccount(current)
            saveAccount(refreshed, makeActive = true)
        } catch (e: com.moddy.moddylauncher.data.remote.MicrosoftAuthRepositoryImpl.SessionExpiredException) {
            throw e
        } catch (e: Exception) {
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            // Transient network/offline failure: allow launching singleplayer with cached official profile
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn(
                "ACCOUNT",
                "Could not refresh Microsoft token (network/service error: ${e.message}); falling back to cached profile for '${current.username}'",
            )
            current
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

            // Fallback migration if an injected legacy UserRepository holds a profile
            val legacyUser = runCatching { userRepository?.getUser() }.getOrNull()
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
            val payload = json.encodeToString(
                AccountsStore(
                    accounts = accounts,
                    activeAccountId = resolvedActive?.id,
                ),
            )
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(payload)
            try {
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun syncLegacyUserRepo(active: MinecraftAccount?) {
        val repo = userRepository ?: return
        runCatching {
            if (active != null) {
                repo.saveUser(active.toUserData())
            } else {
                repo.deleteUser()
            }
        }
    }
}
