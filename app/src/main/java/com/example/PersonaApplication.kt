package com.example

import android.app.Application
import com.example.data.json.AvatarStorageHelper
import com.example.data.local.AppDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.GeminiApiService
import com.example.data.remote.VelvetBackendApi
import com.example.data.repository.PersonaRepository

class PersonaApplication : Application() {
    val repository: PersonaRepository by lazy {
        val db = AppDatabase.getInstance(this)
        PersonaRepository(
            context = this,
            characterDao = db.characterDao(),
            chatMessageDao = db.chatMessageDao(),
            gachaCardDao = db.gachaCardDao(),
            gachaPoolCardDao = db.gachaPoolCardDao(),
            characterMemoryDao = db.characterMemoryDao(),
            giftCodeDao = db.giftCodeDao(),
            characterPhoneEconomyDao = db.characterPhoneEconomyDao(),
            settingsDataStore = SettingsDataStore(this),
            geminiApiService = GeminiApiService(),
            velvetBackendApi = VelvetBackendApi(),
            avatarStorageHelper = AvatarStorageHelper(this)
        )
    }

    override fun onCreate() {
        super.onCreate()
        com.example.ads.RewardedAdManager.initialize(this)
    }
}
