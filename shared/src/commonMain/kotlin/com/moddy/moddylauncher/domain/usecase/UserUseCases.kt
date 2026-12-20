package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.repository.UserRepository

class GetUserUseCase(
    private val userRepository: UserRepository,
) {
    operator fun invoke(): UserData? = userRepository.getUser()
}

class CreateUserUseCase(
    private val userRepository: UserRepository,
) {
    operator fun invoke(rawUsername: String): UserData {
        val sanitized = sanitizeUsername(rawUsername)
        require(sanitized.isNotEmpty()) { "El nombre de usuario no puede estar vacio." }
        val existing = userRepository.getUser()
        val user = if (existing != null) {
            existing.copy(username = sanitized)
        } else {
            UserData(username = sanitized)
        }
        userRepository.saveUser(user)
        return user
    }

    companion object {
        fun sanitizeUsername(input: String): String {
            return input
                .trim()
                .replace(Regex("\\s+"), "_")
                .filter { it.isLetterOrDigit() || it == '_' }
                .take(AppConfig.MAX_USERNAME_LENGTH)
        }
    }
}

class DeleteUserUseCase(
    private val userRepository: UserRepository,
) {
    operator fun invoke() = userRepository.deleteUser()
}
