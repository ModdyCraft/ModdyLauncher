package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SharedLogicDesktopTest {

    @Test
    fun sanitizeUsernameTrimsReplacesSpacesAndEnforcesMaxLength() {
        assertEquals("Moddy_Player_01", CreateUserUseCase.sanitizeUsername("  Moddy  Player 01  "))
        assertEquals("SixteenCharsMax1", CreateUserUseCase.sanitizeUsername("SixteenCharsMax123456789"))
        assertEquals("Clean_Name", CreateUserUseCase.sanitizeUsername("Clean!@# Name$%"))
    }

    @Test
    fun createUserPreservesUuidOnRenameAndRejectsBlank() {
        val repo = InMemoryUserRepository()
        val createUser = CreateUserUseCase(repo)

        val first = createUser("Alex")
        val renamed = createUser("Alex_Pro")

        assertEquals("Alex_Pro", renamed.username)
        assertEquals(first.uuid, renamed.uuid)
        assertFailsWith<IllegalArgumentException> { createUser("   ") }
    }

    @Test
    fun instanceUseCasesSaveListAndDelete() {
        val repo = InMemoryInstanceRepository()
        val save = SaveInstanceUseCase(repo)
        val getAll = GetInstancesUseCase(repo)
        val delete = DeleteInstanceUseCase(repo)

        save(
            InstanceData(
                instanceName = "Survival",
                versionFilter = VersionType.release.name,
                clientFilter = ClientType.vanilla.name,
                version = "1.21.4",
            ),
        )
        assertEquals(1, getAll().size)

        val created = getAll().first()
        save(created.copy(instanceName = "Hardcore"))
        assertEquals("Hardcore", getAll().first().instanceName)

        delete(created.id)
        assertEquals(0, getAll().size)
    }

    @Test
    fun launchArgResolverResolvesVersionsAndMultiplePlaceholders() {
        assertEquals(-1, LaunchArgResolver.compareVersions("10.0.1", "10.0.2"))
        assertEquals(0, LaunchArgResolver.compareVersions("1.21", "1.21.0"))
        assertEquals(1, LaunchArgResolver.compareVersions("11.0", "10.0.19045"))

        val jvmArg = LaunchArgResolver.resolveJvmArgument(
            argument = "-Dlauncher=\${launcher_name}/\${launcher_version}",
            launcherName = "ModdyLauncher",
            launcherVersion = "1.0.1-beta",
        )
        assertEquals("-Dlauncher=ModdyLauncher/1.0.1-beta", jvmArg)

        val gameArg = LaunchArgResolver.resolveGameArgument(
            argument = "\${auth_player_name}",
            versionId = "1.21.4",
            assetIndex = "19",
            versionType = "release",
            directory = "/tmp/mc",
            width = "1280",
            height = "720",
            userData = UserData(username = "Bill", uuid = "uuid-123"),
        )
        assertEquals("Bill", gameArg)
    }

    @Test
    fun byteFormatterFormatsHumanReadableSizes() {
        assertEquals("512 B", ByteFormatter.format(512))
        assertEquals("1.00 KB", ByteFormatter.format(1024))
        assertEquals("2.00 MB", ByteFormatter.format(2L * 1024 * 1024))
        assertEquals("Unknown", ByteFormatter.format(-1))
    }

    private class InMemoryUserRepository : UserRepository {
        private var stored: UserData? = null
        override fun getUser(): UserData? = stored
        override fun saveUser(user: UserData) { stored = user }
        override fun deleteUser() { stored = null }
    }

    private class InMemoryInstanceRepository : InstanceRepository {
        private val items = mutableListOf<InstanceData>()
        private var nextId = 1

        override fun getAll(): List<InstanceData> = items.toList()
        override fun getById(id: Int): InstanceData? = items.find { it.id == id }
        override fun insert(instance: InstanceData) {
            items += instance.copy(id = nextId++)
        }

        override fun update(instance: InstanceData) {
            val idx = items.indexOfFirst { it.id == instance.id }
            if (idx >= 0) items[idx] = instance
        }

        override fun delete(id: Int) {
            items.removeAll { it.id == id }
        }
    }
}