package com.example.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.GoogleSignInCancelledException
import com.example.auth.GoogleSignInConfigException
import com.example.auth.GoogleSignInHelper
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import com.example.data.repository.CharacterSummary
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MyCollectionMediaItem(
    val id: String,
    val characterId: String,
    val characterName: String,
    val title: String,
    val badge: String, // "SSR", "SR", "R", or "PAP"
    val imagePath: String,
    val isPap: Boolean,
    val timestamp: Long
)

data class UserProfileUiState(
    val userName: String = "Pengguna Velvet",
    val userBio: String = "Mencari teman ngobrol hangat & cerita roleplay seru.",
    val userAvatarPath: String? = null,
    val userAccountId: String = "VC-104829",
    val userLevel: Int = 1,
    val userLevelTitle: String = "Lv.1 Teman",
    val totalMessagesCount: Int = 0,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val dailyLoginClaimed: Boolean = false,
    val dailyChatCount: Int = 0,
    val dailyChatClaimed: Boolean = false,
    val dailyExportDone: Boolean = false,
    val dailyExportClaimed: Boolean = false,
    val isApiKeyConfigured: Boolean = false,
    val ageVerified18Plus: Boolean = false,
    val adultModeEnabled: Boolean = false,
    val adultModePurchased: Boolean = false,
    val adultModeExpiresAtMillis: Long = 0L,
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val isOwnerAccount: Boolean = false,
    val googleEmail: String? = null,
    val googlePhotoUrl: String? = null,
    val isGoogleSignedIn: Boolean = false,
    val isSigningInGoogle: Boolean = false,
    val showLocalOwnerAuthDialog: Boolean = false,
    val isCheckingIdPhoto: Boolean = false,
    val adultVerifyError: String? = null,
    val characters: List<CharacterSummary> = emptyList(),
    val myCardsAndPaps: List<MyCollectionMediaItem> = emptyList(),
    val isSavingProfile: Boolean = false
) {
    val isOwnerOrVip: Boolean
        get() = isOwnerAccount || isOwnerBypass || isVipUnlocked

    val hasPermanentAdultAccess: Boolean
        get() = isOwnerAccount || isOwnerBypass || isVipUnlocked || (adultModePurchased && adultModeExpiresAtMillis > System.currentTimeMillis())
}

private data class ProfileControlsState(
    val isCheckingIdPhoto: Boolean,
    val adultVerifyError: String?,
    val isSavingProfile: Boolean,
    val isSigningInGoogle: Boolean,
    val showLocalOwnerAuthDialog: Boolean
)

class UserProfileViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val isCheckingIdPhotoFlow = MutableStateFlow(false)
    private val adultVerifyErrorFlow = MutableStateFlow<String?>(null)
    private val isSavingProfileFlow = MutableStateFlow(false)
    private val isSigningInGoogleFlow = MutableStateFlow(false)
    private val showLocalOwnerAuthDialogFlow = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserAccountId()
            repository.syncOwnerByAccountIdIfMatched()
            repository.expireAdultModeIfNeeded()
        }
    }

    private val profileControlsFlow = combine(
        isCheckingIdPhotoFlow,
        adultVerifyErrorFlow,
        isSavingProfileFlow,
        isSigningInGoogleFlow,
        showLocalOwnerAuthDialogFlow
    ) { checkingId, verifyErr, saving, signingInGoogle, showLocalOwner ->
        ProfileControlsState(
            isCheckingIdPhoto = checkingId,
            adultVerifyError = verifyErr,
            isSavingProfile = saving,
            isSigningInGoogle = signingInGoogle,
            showLocalOwnerAuthDialog = showLocalOwner
        )
    }

    val uiState: StateFlow<UserProfileUiState> = combine(
        repository.settingsFlow,
        repository.characterSummariesFlow,
        repository.allGachaCardsFlow,
        repository.allMessagesFlow,
        profileControlsFlow
    ) { settings, summaries, allCards, allMessages, controls ->
        val charMap = summaries.associate { it.character.id to it.character.name }
        val totalExp = summaries.sumOf { it.character.exp }
        val userLevel = ((totalExp / 150) + 1).coerceIn(1, 30)
        val levelTitle = when {
            userLevel >= 15 -> "Lv.$userLevel Legenda"
            userLevel >= 10 -> "Lv.$userLevel Bintang"
            userLevel >= 5 -> "Lv.$userLevel Akrab"
            else -> "Lv.$userLevel Teman"
        }

        val gachaItems = allCards.mapNotNull { card ->
            val path = card.imagePath?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            MyCollectionMediaItem(
                id = "gacha_${card.id}",
                characterId = card.characterId,
                characterName = charMap[card.characterId] ?: "Karakter",
                title = card.title,
                badge = card.rarity,
                imagePath = path,
                isPap = false,
                timestamp = card.obtainedAt
            )
        }

        val papItems = allMessages
            .filter { it.role == "model" && !it.imagePath.isNullOrBlank() && it.videoPath.isNullOrBlank() }
            .map { msg ->
                MyCollectionMediaItem(
                    id = "pap_${msg.id}",
                    characterId = msg.characterId,
                    characterName = charMap[msg.characterId] ?: "Karakter",
                    title = msg.content.ifBlank { "Pap Selfie" },
                    badge = "PAP",
                    imagePath = msg.imagePath!!,
                    isPap = true,
                    timestamp = msg.timestamp
                )
            }

        val combinedMedia = (gachaItems + papItems).sortedByDescending { it.timestamp }

        UserProfileUiState(
            userName = settings.userName,
            userBio = settings.userBio,
            userAvatarPath = settings.userAvatarPath,
            userAccountId = settings.userAccountId,
            userLevel = userLevel,
            userLevelTitle = levelTitle,
            totalMessagesCount = allMessages.size,
            diamondBalance = settings.diamondBalance,
            claimableDailyCount = settings.claimableDailyRewardsCount,
            dailyLoginClaimed = settings.dailyLoginClaimedToday,
            dailyChatCount = settings.dailyChatCountToday,
            dailyChatClaimed = settings.dailyChatClaimedToday,
            dailyExportDone = settings.dailyExportDoneToday,
            dailyExportClaimed = settings.dailyExportClaimedToday,
            isApiKeyConfigured = settings.apiKey.isNotBlank(),
            ageVerified18Plus = settings.ageVerified18Plus,
            adultModeEnabled = settings.adultModeEnabled,
            adultModePurchased = settings.adultModePurchased,
            adultModeExpiresAtMillis = settings.adultModeExpiresAtMillis,
            isVipUnlocked = settings.isVipUnlocked,
            isOwnerBypass = settings.isOwnerBypass,
            isOwnerAccount = settings.isOwnerAccount,
            googleEmail = settings.googleEmail,
            googlePhotoUrl = settings.googlePhotoUrl,
            isGoogleSignedIn = settings.isGoogleSignedIn,
            isSigningInGoogle = controls.isSigningInGoogle,
            showLocalOwnerAuthDialog = controls.showLocalOwnerAuthDialog,
            isCheckingIdPhoto = controls.isCheckingIdPhoto,
            adultVerifyError = controls.adultVerifyError,
            characters = summaries,
            myCardsAndPaps = combinedMedia,
            isSavingProfile = controls.isSavingProfile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserProfileUiState()
    )

    fun saveUserProfile(
        name: String,
        bio: String,
        newAvatarUri: Uri?,
        removeAvatar: Boolean,
        onDone: () -> Unit
    ) {
        if (isSavingProfileFlow.value) return
        isSavingProfileFlow.value = true
        viewModelScope.launch {
            val currentPath = uiState.value.userAvatarPath
            val resolvedPath = when {
                newAvatarUri != null -> repository.savePickedUserAvatar(newAvatarUri) ?: currentPath
                removeAvatar -> null
                else -> currentPath
            }
            repository.saveUserProfile(name = name, bio = bio, avatarPath = resolvedPath)
            isSavingProfileFlow.value = false
            onDone()
            _snackbarEvents.emit("Profil pengguna berhasil diperbarui.")
        }
    }

    fun claimDailyLogin() {
        viewModelScope.launch {
            repository.claimDailyLoginMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Berhasil klaim +$reward Diamond dari Login Harian!")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal klaim misi.")
                }
            )
        }
    }

    fun claimDailyChat15() {
        viewModelScope.launch {
            repository.claimDailyChatMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Berhasil klaim +$reward Diamond dari Misi 15 Pesan!")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal klaim misi.")
                }
            )
        }
    }

    fun claimDailyExport() {
        viewModelScope.launch {
            repository.claimDailyExportMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Berhasil klaim +$reward Diamond dari Misi Export Karakter!")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal klaim misi.")
                }
            )
        }
    }

    fun activateApiKeyFromGuide(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveApiKey(clean)
            _snackbarEvents.emit("Kode Akses AI Pribadi berhasil diaktifkan!")
        }
    }

    fun confirmAgeVerified18Plus() {
        viewModelScope.launch {
            adultVerifyErrorFlow.value = null
            repository.setAgeVerified18Plus(true)
            _snackbarEvents.emit("Verifikasi usia 18+ berhasil disimpan.")
        }
    }

    fun verifyIdPhotoWithAi(uri: Uri) {
        if (isCheckingIdPhotoFlow.value) return
        isCheckingIdPhotoFlow.value = true
        adultVerifyErrorFlow.value = null
        viewModelScope.launch {
            val result = repository.verifyAdultIdPhotoWithVision(uri)
            isCheckingIdPhotoFlow.value = false
            result.fold(
                onSuccess = {
                    repository.setAgeVerified18Plus(true)
                    _snackbarEvents.emit("Foto ID terverifikasi berusia 18+.")
                },
                onFailure = { err ->
                    adultVerifyErrorFlow.value = err.message ?: "Gagal memverifikasi foto ID."
                }
            )
        }
    }

    fun onAdultModeToggled(enabled: Boolean) {
        viewModelScope.launch {
            adultVerifyErrorFlow.value = null
            repository.setAdultModeEnabled(enabled)
            _snackbarEvents.emit(
                if (enabled) "Mode Dewasa (18+) diaktifkan." else "Mode Aman diaktifkan."
            )
        }
    }

    fun purchaseAndEnableAdultMode(onSuccess: () -> Unit) {
        viewModelScope.launch {
            adultVerifyErrorFlow.value = null
            repository.unlockAdultMode30DaysWithDiamonds().fold(
                onSuccess = {
                    onSuccess()
                    _snackbarEvents.emit("Mode Dewasa (18+) aktif selama 30 hari (1 bulan)!")
                },
                onFailure = { err ->
                    adultVerifyErrorFlow.value = err.message ?: "Saldo Diamond tidak cukup."
                }
            )
        }
    }

    fun clearAdultVerifyError() {
        adultVerifyErrorFlow.value = null
    }

    fun verifyOwnerPin(pin: String): Boolean {
        return if (pin.trim() == AppSettings.OWNER_SECRET_PIN) {
            showLocalOwnerAuthDialogFlow.value = false
            viewModelScope.launch {
                adultVerifyErrorFlow.value = null
                repository.activateOwnerVipPermanent()
                _snackbarEvents.emit("Status Owner aktif! 999.999 Diamond, Mode 18+, Memori & Energi Tanpa Batas telah dibuka.")
            }
            true
        } else {
            false
        }
    }

    fun toggleCharacterVisibility(characterId: String, makePublic: Boolean) {
        viewModelScope.launch {
            repository.toggleCharacterVisibility(characterId, makePublic)
            _snackbarEvents.emit(
                if (makePublic) "Status karakter diubah ke Publik." else "Status karakter diubah ke Pribadi."
            )
        }
    }

    fun openLocalOwnerAuthDialog() {
        showLocalOwnerAuthDialogFlow.value = true
    }

    fun dismissLocalOwnerAuthDialog() {
        showLocalOwnerAuthDialogFlow.value = false
    }

    fun signInWithGoogle(context: Context) {
        if (isSigningInGoogleFlow.value) return
        if (!GoogleSignInHelper.isWebClientIdConfigured(context)) {
            showLocalOwnerAuthDialogFlow.value = true
            return
        }
        isSigningInGoogleFlow.value = true
        viewModelScope.launch {
            val result = GoogleSignInHelper.signInWithGoogle(context)
            result.fold(
                onSuccess = { account ->
                    val isOwner = repository.saveGoogleSignInSession(
                        uid = account.uid,
                        email = account.email,
                        displayName = account.displayName,
                        photoUrl = account.photoUrl
                    )
                    isSigningInGoogleFlow.value = false
                    if (isOwner) {
                        _snackbarEvents.emit(
                            "Selamat datang Owner (${account.email})! Status VIP, 999.999 Diamond, Mode 18+, Memori & Energi Tanpa Batas aktif."
                        )
                    } else {
                        _snackbarEvents.emit("Berhasil masuk dengan Google: ${account.email}")
                    }
                },
                onFailure = { err ->
                    isSigningInGoogleFlow.value = false
                    when (err) {
                        is GoogleSignInConfigException -> {
                            showLocalOwnerAuthDialogFlow.value = true
                        }
                        is GoogleSignInCancelledException -> {
                            _snackbarEvents.emit("Login Google dibatalkan.")
                        }
                        else -> {
                            _snackbarEvents.emit(err.message ?: "Gagal masuk dengan Google.")
                        }
                    }
                }
            )
        }
    }

    fun signOutGoogle(context: Context) {
        if (isSigningInGoogleFlow.value) return
        isSigningInGoogleFlow.value = true
        viewModelScope.launch {
            GoogleSignInHelper.signOut(context)
            repository.clearGoogleSignInSession()
            isSigningInGoogleFlow.value = false
            _snackbarEvents.emit("Sesi keluar. Beralih ke akun tamu lokal unik.")
        }
    }

    fun notifyMessage(msg: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(msg)
        }
    }

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UserProfileViewModel(repository) as T
        }
    }
}
