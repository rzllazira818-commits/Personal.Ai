package com.example

import android.app.Application
import com.example.data.json.AvatarStorageHelper
import com.example.data.local.AppDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.GeminiApiService
import com.example.data.repository.PersonaRepository

class PersonaApplication : Application() {
    val repository: PersonaRepository by lazy {
        val db = AppDatabase.getInstance(this)
        PersonaRepository(
            context = this,
            characterDao = db.characterDao(),
            chatMessageDao = db.chatMessageDao(),
            settingsDataStore = SettingsDataStore(this),
            geminiApiService = GeminiApiService(),
            avatarStorageHelper = AvatarStorageHelper(this)
        )
    }
}
