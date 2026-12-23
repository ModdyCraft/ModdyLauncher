package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MicrosoftDeviceCodeInfo
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import kotlinx.coroutines.flow.StateFlow

interface MicrosoftAuthRepository {
    suspend fun requestDeviceCode(): MicrosoftDeviceCodeInfo

    suspend fun completeDeviceCodeLogin(
        codeInfo: MicrosoftDeviceCodeInfo,
        onStep: (MicrosoftAuthStep) -> Unit = {},
    ): MinecraftAccount

    suspend fun refreshAccount(account: MinecraftAccount): MinecraftAccount

    /**
     * Uploads and applies a PNG skin to the official Minecraft profile via Minecraft Services.
     * Returns the account updated with the new active skin URL.
     */
    suspend fun applySkinToProfile(
        account: MinecraftAccount,
        skinPngBytes: ByteArray,
        variant: String, // "classic" or "slim"
    ): MinecraftAccount
}

interface AccountRepository {
    fun observeAccounts(): StateFlow<List<MinecraftAccount>>
    fun observeActiveAccount(): StateFlow<MinecraftAccount?>
    fun getActiveAccount(): MinecraftAccount?
    fun saveAccount(account: MinecraftAccount, makeActive: Boolean = true): MinecraftAccount
    fun addOfflineAccount(username: String): MinecraftAccount
    fun setActiveAccount(accountId: String)
    fun removeAccount(accountId: String)
    fun clearAllAccounts() {}
    suspend fun ensureFreshActiveAccount(): MinecraftAccount?
}

interface InstanceStatsRepository {
    fun observeStats(): StateFlow<Map<Int, InstancePlayStats>>
    fun getStats(instanceId: Int): InstancePlayStats
    fun recordPlaySession(instanceId: Int, durationSeconds: Long)
    fun deleteStats(instanceId: Int)
    fun clearAll() {}
}
