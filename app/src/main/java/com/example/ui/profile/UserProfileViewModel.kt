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
import com.example.data.repository.CharacterSummary
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    val isAccountSignedIn: Boolean = false,
    val isBackendSynced: Boolean = false,
    val authProvider: String = "local",
    val accountUsername: String? = null,
    val accountEmail: String? = null,
    val isSigningInGoogle: Boolean = false,
    val isAuthLoading: Boolean = false,
    val isSyncingServer: Boolean = false,
    val authErrorMessage: String? = null,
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
    val isAuthLoading: Boolean,
    val isSyncingServer: Boolean,
    val authErrorMessage: String?
)

class UserProfileViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val isCheckingIdPhotoFlow = MutableStateFlow(false)
    private val adultVerifyErrorFlow = MutableStateFlow<String?>(null)
    private val isSavingProfileFlow = MutableStateFlow(false)
    private val isSigningInGoogleFlow = MutableStateFlow(false)
    private val isAuthLoadingFlow = MutableStateFlow(false)
    private val isSyncingServerFlow = MutableStateFlow(false)
    private val authErrorMessageFlow = MutableStateFlow<String?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserAccountId()
            repository.syncOwnerByAccountIdIfMatched()
            repository.expireAdultModeIfNeeded()
            val current = repository.settingsFlow.first()
            if (current.isBackendSynced) {
                repository.refreshAccountStateFromServer()
            }
        }
    }

    private val authStatusFlow = combine(
        isSigningInGoogleFlow,
        isAuthLoadingFlow,
        isSyncingServerFlow,
        authErrorMessageFlow
    ) { signingInGoogle, authLoading, syncingServer, authErr ->
        arrayOf<Any?>(signingInGoogle, authLoading, syncingServer, authErr)
    }

    private val profileControlsFlow = combine(
        isCheckingIdPhotoFlow,
        adultVerifyErrorFlow,
        isSavingProfileFlow,
        authStatusFlow
    ) { checkingId, verifyErr, saving, authArr ->
        ProfileControlsState(
            isCheckingIdPhoto = checkingId,
            adultVerifyError = verifyErr,
            isSavingProfile = saving,
            isSigningInGoogle = authArr[0] as Boolean,
            isAuthLoading = authArr[1] as Boolean,
            isSyncingServer = authArr[2] as Boolean,
            authErrorMessage = authArr[3] as String?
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
            isAccountSignedIn = settings.isAccountSignedIn,
            isBackendSynced = settings.isBackendSynced,
            authProvider = settings.authProvider,
            accountUsername = settings.accountUsername,
            accountEmail = settings.accountEmail,
            isSigningInGoogle = controls.isSigningInGoogle,
            isAuthLoading = controls.isAuthLoading,
            isSyncingServer = controls.isSyncingServer,
            authErrorMessage = controls.authErrorMessage,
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

    fun clearAuthError() {
        authErrorMessageFlow.value = null
    }

    fun verifyOwnerPin(pin: String): Boolean {
        val clean = pin.trim()
        return if (clean.isNotEmpty() && clean.equals(AppSettings.OWNER_SECRET_PIN, ignoreCase = true)) {
            viewModelScope.launch {
                adultVerifyErrorFlow.value = null
                repository.activateOwnerVipPermanent()
                _snackbarEvents.emit("Status VIP Penuh aktif! 999.999 Diamond, Mode 18+, Memori & Energi Tanpa Batas telah dibuka.")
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

    fun loginWithPassword(
        identifier: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        if (isAuthLoadingFlow.value) return
        val cleanEmail = identifier.trim()
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@") || password.isEmpty()) {
            authErrorMessageFlow.value = "Masukkan email yang valid dan kata sandi."
            return
        }
        isAuthLoadingFlow.value = true
        authErrorMessageFlow.value = null
        viewModelScope.launch {
            val res = repository.loginWithPasswordAndSync(cleanEmail, password)
            isAuthLoadingFlow.value = false
            res.fold(
                onSuccess = { account ->
                    onSuccess()
                    val handle = account.username?.let { "@$it" } ?: account.displayName
                    _snackbarEvents.emit("Berhasil masuk sebagai $handle (${account.accountId}). Profil & saldo Diamond tersinkron.")
                },
                onFailure = { err ->
                    authErrorMessageFlow.value = err.message ?: "Gagal masuk ke akun Supabase."
                }
            )
        }
    }

    fun registerWithPassword(
        email: String,
        username: String,
        password: String,
        displayName: String,
        onSuccess: () -> Unit
    ) {
        if (isAuthLoadingFlow.value) return
        val cleanEmail = email.trim()
        val cleanUsername = username.trim().removePrefix("@")
        val cleanDisplay = displayName.trim().ifBlank { cleanUsername }
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            authErrorMessageFlow.value = "Masukkan alamat email yang valid untuk mendaftar."
            return
        }
        if (cleanUsername.isEmpty() || cleanUsername.contains(" ")) {
            authErrorMessageFlow.value = "Username wajib diisi tanpa spasi."
            return
        }
        if (!cleanUsername.matches(Regex("^[a-zA-Z0-9_.-]{3,30}$"))) {
            authErrorMessageFlow.value = "Username harus 3-30 karakter (huruf, angka, _, ., - tanpa spasi)."
            return
        }
        if (password.length < 6) {
            authErrorMessageFlow.value = "Kata sandi minimal 6 karakter."
            return
        }
        isAuthLoadingFlow.value = true
        authErrorMessageFlow.value = null
        viewModelScope.launch {
            val res = repository.registerWithPasswordAndSync(
                email = cleanEmail,
                username = cleanUsername,
                password = password,
                displayName = cleanDisplay
            )
            isAuthLoadingFlow.value = false
            res.fold(
                onSuccess = { session ->
                    onSuccess()
                    if (session.emailConfirmationRequired) {
                        _snackbarEvents.emit("Pendaftaran berhasil! Silakan cek email ($cleanEmail) untuk verifikasi lalu masuk.")
                    } else {
                        val handle = session.username?.let { "@$it" } ?: cleanUsername
                        _snackbarEvents.emit("Akun ${session.velvetUserId} ($handle) aktif & tersimpan ke Supabase!")
                    }
                },
                onFailure = { err ->
                    authErrorMessageFlow.value = err.message ?: "Gagal mendaftarkan akun baru."
                }
            )
        }
    }

    fun syncAccountNow() {
        if (isSyncingServerFlow.value) return
        isSyncingServerFlow.value = true
        viewModelScope.launch {
            val res = repository.refreshAccountStateFromServer()
            isSyncingServerFlow.value = false
            res.fold(
                onSuccess = { snapshot ->
                    val handle = snapshot.username?.let { "@$it" } ?: snapshot.displayName
                    _snackbarEvents.emit("Tersinkron Supabase: $handle (${snapshot.accountId}) • ${snapshot.balance} 💎.")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal menyinkronkan akun dengan Supabase.")
                }
            )
        }
    }

    fun signInWithGoogle(context: Context) {
        if (isSigningInGoogleFlow.value) return
        if (!GoogleSignInHelper.isWebClientIdConfigured(context)) {
            viewModelScope.launch {
                _snackbarEvents.emit("Login Google butuh Client ID; gunakan tombol Masuk / Daftar Akun VelvetChat di atas.")
            }
            return
        }
        isSigningInGoogleFlow.value = true
        viewModelScope.launch {
            val result = GoogleSignInHelper.signInWithGoogle(context)
            result.fold(
                onSuccess = { account ->
                    val syncResult = repository.loginWithGoogleAndSync(account)
                    isSigningInGoogleFlow.value = false
                    syncResult.fold(
                        onSuccess = { isOwner ->
                            if (isOwner) {
                                _snackbarEvents.emit(
                                    "Selamat datang (${account.email})! Status VIP, 999.999 Diamond, Mode 18+ & Memori aktif."
                                )
                            } else {
                                _snackbarEvents.emit("Berhasil masuk dengan Google & sinkron server: ${account.email}")
                            }
                        },
                        onFailure = { err ->
                            GoogleSignInHelper.signOut(context)
                            _snackbarEvents.emit(
                                err.message ?: "Gagal menyambungkan akun Google ke server Diamond."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    isSigningInGoogleFlow.value = false
                    when (err) {
                        is GoogleSignInConfigException -> {
                            _snackbarEvents.emit("Login Google belum tersedia pada build ini; gunakan Login Akun VelvetChat.")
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
            repository.logoutAccountSession()
            isSigningInGoogleFlow.value = false
            _snackbarEvents.emit("Keluar dari akun. Karakter, obrolan & ingatan tetap tersimpan lokal di perangkat.")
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
