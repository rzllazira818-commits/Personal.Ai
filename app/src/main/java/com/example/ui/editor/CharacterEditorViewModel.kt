package com.example.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GachaPoolCardEntity
import com.example.data.local.VoicePreset
import com.example.data.repository.PersonaRepository
import com.example.ui.theme.CharacterAccentOptions
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CharacterEditorUiState(
    val existingId: String? = null,
    val name: String = "",
    val avatarPath: String? = null,
    val wallpaperPath: String? = null,
    val accentColorHex: Long = CharacterAccentOptions.first(),
    val greeting: String = "",
    val systemPrompt: String = "",
    val voicePreset: VoicePreset = VoicePreset.MANJA_LEMBUT,
    val voicePitch: Float = VoicePreset.MANJA_LEMBUT.defaultPitch,
    val voiceSpeed: Float = VoicePreset.MANJA_LEMBUT.defaultSpeed,
    val voiceStyleDescription: String = "",
    val gachaPoolCards: List<GachaPoolCardEntity> = emptyList(),
    val isPickingPoolCards: Boolean = false,
    val nameError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isPickingAvatar: Boolean = false,
    val showAiGeneratorDialog: Boolean = false,
    val aiImagePrompt: String = "",
    val aiImageStyle: String = "Anime Ilustrasi",
    val isGeneratingAiImage: Boolean = false,
    val aiImageError: String? = null,
    val isApiKeyConfigured: Boolean = false,
    val showAiKeyGuideDialog: Boolean = false,
    val isPublic: Boolean = false
)

class CharacterEditorViewModel(
    private val repository: PersonaRepository,
    characterId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CharacterEditorUiState(
            existingId = characterId,
            isLoading = characterId != null
        )
    )
    val uiState: StateFlow<CharacterEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(isApiKeyConfigured = settings.apiKey.isNotBlank()) }
            }
        }
        if (characterId != null) {
            viewModelScope.launch {
                val char = repository.getCharacterOnce(characterId)
                val pool = repository.getGachaPoolOnce(characterId)
                if (char != null) {
                    _uiState.update {
                        it.copy(
                            existingId = char.id,
                            name = char.name,
                            avatarPath = char.avatarPath,
                            wallpaperPath = char.wallpaperPath,
                            accentColorHex = char.accentColorHex,
                            greeting = char.greeting,
                            systemPrompt = char.systemPrompt,
                            voicePreset = VoicePreset.fromStored(char.voicePreset),
                            voicePitch = char.voicePitch,
                            voiceSpeed = char.voiceSpeed,
                            voiceStyleDescription = char.voiceStyleDescription,
                            gachaPoolCards = pool,
                            isPublic = char.isPublic,
                            isLoading = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null) }
    }

    fun onGreetingChange(value: String) {
        _uiState.update { it.copy(greeting = value) }
    }

    fun onSystemPromptChange(value: String) {
        _uiState.update { it.copy(systemPrompt = value) }
    }

    fun onAccentColorSelected(colorHex: Long) {
        _uiState.update { it.copy(accentColorHex = colorHex) }
    }

    fun onVisibilityChange(isPublic: Boolean) {
        _uiState.update { it.copy(isPublic = isPublic) }
    }

    fun onVoicePresetSelected(preset: VoicePreset) {
        _uiState.update {
            it.copy(
                voicePreset = preset,
                voicePitch = preset.defaultPitch,
                voiceSpeed = preset.defaultSpeed
            )
        }
    }

    fun onVoicePitchChange(pitch: Float) {
        val rounded = ((pitch * 20f).roundToInt() / 20f).coerceIn(0.6f, 1.5f)
        _uiState.update { it.copy(voicePitch = rounded) }
    }

    fun onVoiceSpeedChange(speed: Float) {
        val rounded = ((speed * 20f).roundToInt() / 20f).coerceIn(0.65f, 1.45f)
        _uiState.update { it.copy(voiceSpeed = rounded) }
    }

    fun onVoiceStyleDescriptionChange(description: String) {
        _uiState.update { it.copy(voiceStyleDescription = description) }
    }

    fun onPoolCardsPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPickingPoolCards = true) }
            val existingCount = _uiState.value.gachaPoolCards.size
            val charId = _uiState.value.existingId.orEmpty()
            val added = mutableListOf<GachaPoolCardEntity>()
            uris.forEachIndexed { idx, uri ->
                val savedPath = repository.saveGachaPoolCardFromUri(uri)
                if (!savedPath.isNullOrBlank()) {
                    val slotNum = existingCount + idx + 1
                    val defaultRarity = when {
                        slotNum % 5 == 0 -> "SSR"
                        slotNum % 3 == 0 -> "SR"
                        else -> "R"
                    }
                    added.add(
                        GachaPoolCardEntity(
                            id = UUID.randomUUID().toString(),
                            characterId = charId,
                            imagePath = savedPath,
                            rarity = defaultRarity,
                            title = "Kartu Eksklusif #$slotNum",
                            createdAt = System.currentTimeMillis() + idx
                        )
                    )
                }
            }
            _uiState.update {
                it.copy(
                    gachaPoolCards = it.gachaPoolCards + added,
                    isPickingPoolCards = false
                )
            }
        }
    }

    fun cyclePoolCardRarity(cardId: String) {
        _uiState.update { state ->
            val updated = state.gachaPoolCards.map { card ->
                if (card.id == cardId) {
                    val nextRarity = when (card.rarity) {
                        "R" -> "SR"
                        "SR" -> "SSR"
                        else -> "R"
                    }
                    card.copy(rarity = nextRarity)
                } else {
                    card
                }
            }
            state.copy(gachaPoolCards = updated)
        }
    }

    fun removePoolCard(cardId: String) {
        _uiState.update { state ->
            state.copy(gachaPoolCards = state.gachaPoolCards.filterNot { it.id == cardId })
        }
    }

    fun applyTemplate(greeting: String, systemPrompt: String) {
        _uiState.update { state ->
            state.copy(
                greeting = if (state.greeting.isBlank()) greeting else state.greeting,
                systemPrompt = systemPrompt
            )
        }
    }

    fun isAbsoluteLoyal(prompt: String): Boolean {
        val lower = prompt.lowercase()
        val absoluteMarkers = listOf(
            "setia mutlak",
            "cinta mati",
            "tidak akan pernah selingkuh",
            "tak akan pernah selingkuh",
            "anti selingkuh",
            "loyalitas mutlak",
            "hanya mencintai",
            "setia selamanya",
            "tidak mungkin selingkuh",
            "setia 100%",
            "sangat setia"
        )
        return absoluteMarkers.any { lower.contains(it) }
    }

    fun setLoyaltyStatus(absolute: Boolean) {
        _uiState.update { state ->
            var prompt = state.systemPrompt.trim()
            val absoluteMarkers = listOf(
                "setia mutlak",
                "cinta mati",
                "tidak akan pernah selingkuh",
                "tak akan pernah selingkuh",
                "anti selingkuh",
                "loyalitas mutlak",
                "hanya mencintai",
                "setia selamanya",
                "tidak mungkin selingkuh",
                "setia 100%",
                "sangat setia"
            )
            for (m in absoluteMarkers) {
                prompt = prompt.replace(Regex("(?i)\\b$m\\b"), "").trim()
            }
            if (absolute) {
                prompt = if (prompt.isEmpty()) "Setia mutlak kepada pengguna." else "$prompt. Setia mutlak."
            }
            state.copy(systemPrompt = prompt)
        }
    }

    fun onAvatarPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPickingAvatar = true) }
            val savedPath = repository.savePickedAvatar(uri)
            _uiState.update { state ->
                val updatedWallpaper = if (state.wallpaperPath == null || state.wallpaperPath == state.avatarPath) {
                    savedPath ?: state.wallpaperPath
                } else {
                    state.wallpaperPath
                }
                state.copy(
                    avatarPath = savedPath ?: state.avatarPath,
                    wallpaperPath = updatedWallpaper,
                    isPickingAvatar = false
                )
            }
        }
    }

    fun removeAvatar() {
        _uiState.update { state ->
            val updatedWallpaper = if (state.wallpaperPath == state.avatarPath) null else state.wallpaperPath
            state.copy(avatarPath = null, wallpaperPath = updatedWallpaper)
        }
    }

    fun openAiGenerator() {
        if (!_uiState.value.isApiKeyConfigured) {
            _uiState.update { it.copy(showAiKeyGuideDialog = true) }
            return
        }
        _uiState.update {
            it.copy(
                showAiGeneratorDialog = true,
                aiImageError = null,
                aiImagePrompt = it.aiImagePrompt.ifBlank {
                    it.systemPrompt.take(120)
                }
            )
        }
    }

    fun dismissAiKeyGuide() {
        _uiState.update { it.copy(showAiKeyGuideDialog = false) }
    }

    fun activateApiKeyFromGuide(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveApiKey(clean)
            _uiState.update {
                it.copy(
                    isApiKeyConfigured = true,
                    showAiKeyGuideDialog = false,
                    showAiGeneratorDialog = true,
                    aiImageError = null,
                    aiImagePrompt = it.aiImagePrompt.ifBlank { it.systemPrompt.take(120) }
                )
            }
        }
    }

    fun dismissAiGenerator() {
        if (_uiState.value.isGeneratingAiImage) return
        _uiState.update { it.copy(showAiGeneratorDialog = false, aiImageError = null) }
    }

    fun onAiPromptChange(value: String) {
        _uiState.update { it.copy(aiImagePrompt = value, aiImageError = null) }
    }

    fun onAiStyleSelected(style: String) {
        _uiState.update { it.copy(aiImageStyle = style) }
    }

    fun generateAiPortrait() {
        val current = _uiState.value
        val prompt = current.aiImagePrompt.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(aiImageError = "Masukkan deskripsi tampilan karakter.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingAiImage = true, aiImageError = null) }
            val result = repository.generateCharacterPortrait(
                description = prompt,
                styleLabel = current.aiImageStyle
            )
            result.fold(
                onSuccess = { path ->
                    _uiState.update {
                        it.copy(
                            avatarPath = path,
                            wallpaperPath = path,
                            isGeneratingAiImage = false,
                            showAiGeneratorDialog = false,
                            aiImageError = null
                        )
                    }
                },
                onFailure = { err ->
                    val needsKey = err is com.example.data.repository.MissingAiAccessKeyException
                    _uiState.update {
                        it.copy(
                            isGeneratingAiImage = false,
                            showAiKeyGuideDialog = needsKey,
                            aiImageError = err.message ?: "Gagal generate gambar karakter."
                        )
                    }
                }
            )
        }
    }

    fun saveCharacter(onSaved: (String) -> Unit) {
        val current = _uiState.value
        val trimmedName = current.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(nameError = "Nama karakter tidak boleh kosong.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val savedId = repository.saveCharacter(
                existingId = current.existingId,
                name = trimmedName,
                avatarPath = current.avatarPath,
                wallpaperPath = current.wallpaperPath,
                accentColorHex = current.accentColorHex,
                greeting = current.greeting,
                systemPrompt = current.systemPrompt,
                voicePreset = current.voicePreset.name,
                voicePitch = current.voicePitch,
                voiceSpeed = current.voiceSpeed,
                voiceStyleDescription = current.voiceStyleDescription,
                isPublic = current.isPublic,
                gachaPoolCards = current.gachaPoolCards
            )
            _uiState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterEditorViewModel(repository, characterId) as T
        }
    }
}
