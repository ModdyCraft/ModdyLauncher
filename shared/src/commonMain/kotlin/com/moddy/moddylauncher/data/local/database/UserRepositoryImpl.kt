package com.moddy.moddylauncher.data.local.database

import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.repository.UserRepository

class UserRepositoryImpl(
    database: AppDatabase,
) : UserRepository {

    private val queries = database.userQueries

    override fun getUser(): UserData? {
        return queries.getUser().executeAsOneOrNull()?.let {
            UserData(username = it.username, uuid = it.uiid)
        }
    }

    override fun saveUser(user: UserData) {
        queries.insertOrReplaceUser(user.username, user.uuid)
    }

    override fun deleteUser() {
        queries.deleteUser()
    }
}
