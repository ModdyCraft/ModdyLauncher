package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.model.UserData

interface UserRepository {
    fun getUser(): UserData?
    fun saveUser(user: UserData)
    fun deleteUser()
}
