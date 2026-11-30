package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.data.local.AppDatabase
import com.example.data.local.ThemeRepository
import com.example.data.local.TuningPreferencesRepository
import com.example.runtime.CactusEngineManager
import com.example.runtime.LocalAudioRecorder
import com.example.runtime.ModelStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SaguaroApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var themeRepository: ThemeRepository
        private set
    lateinit var tuningRepository: TuningPreferencesRepository
        private set
    lateinit var storageManager: ModelStorageManager
        private set
    lateinit var engineManager: CactusEngineManager
        private set
    lateinit var audioRecorder: LocalAudioRecorder
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.build(this)
        themeRepository = ThemeRepository(this)
        tuningRepository = TuningPreferencesRepository(this)
        storageManager = ModelStorageManager(this)
        engineManager = CactusEngineManager(this)
        audioRecorder = LocalAudioRecorder(this)

        engineManager.initializeContextSafely()

        appScope.launch {
            AppDatabase.seedDefaultsIfNeeded(database)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            appScope.launch {
                engineManager.handleTrimMemory()
            }
        }
    }
}
