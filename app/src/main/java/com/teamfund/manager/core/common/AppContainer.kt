package com.teamfund.manager.core.common

import android.content.Context
import com.teamfund.manager.core.datastore.UserPreferencesRepository
import com.teamfund.manager.data.backup.BackupManager
import com.teamfund.manager.data.local.database.TeamFundDatabase
import com.teamfund.manager.data.repository.TeamFundRepositoryImpl
import com.teamfund.manager.domain.repository.TeamFundRepository

class AppContainer(private val context: Context) {

    val database: TeamFundDatabase by lazy {
        TeamFundDatabase.getInstance(context)
    }

    val repository: TeamFundRepository by lazy {
        TeamFundRepositoryImpl(database)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context)
    }

    val backupManager: BackupManager by lazy {
        BackupManager(context, database, userPreferencesRepository)
    }

}
