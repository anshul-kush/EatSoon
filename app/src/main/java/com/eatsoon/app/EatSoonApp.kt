package com.eatsoon.app

import android.app.Application
import com.eatsoon.app.data.backup.BackupManager
import com.eatsoon.app.data.local.AppDatabase
import com.eatsoon.app.data.preferences.SettingsDataStore
import com.eatsoon.app.data.repository.InventoryRepository
import com.eatsoon.app.data.updater.AppUpdater
import com.eatsoon.app.notifications.NotificationHelper
import com.eatsoon.app.notifications.ScheduleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EatSoonApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var settingsStore: SettingsDataStore
        private set
    lateinit var repository: InventoryRepository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var appUpdater: AppUpdater
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsStore = SettingsDataStore(this)
        repository = InventoryRepository(database)
        backupManager = BackupManager(database, settingsStore)
        appUpdater = AppUpdater(this)

        NotificationHelper.ensureChannel(this)
        applicationScope.launch {
            val settings = settingsStore.getCurrent()
            ScheduleManager.rescheduleAll(this@EatSoonApp, settings)
        }
    }
}
