package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.services.AuthService
import com.example.services.DirectTransferService
import com.example.services.FileService
import com.example.services.PrivacyService
import com.example.services.ShareService
import com.example.services.UpdateService
import com.example.services.WifiTransferService
import kotlinx.coroutines.runBlocking

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val authService: AuthService by lazy { AuthService(application, database.folderLockDao()) }
    val fileService: FileService by lazy { FileService(application, database.fileItemDao()) }
    val shareService: ShareService by lazy { ShareService(application, database.shareHistoryDao()) }
    val updateService: UpdateService by lazy { UpdateService(application) }
    val privacyService: PrivacyService by lazy { PrivacyService() }
    val directTransferService: DirectTransferService by lazy { DirectTransferService(application) }
    val wifiTransferService: WifiTransferService by lazy {
        WifiTransferService { runBlocking { database.fileItemDao().getAllNow() } }
    }
}

class MiGestorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
