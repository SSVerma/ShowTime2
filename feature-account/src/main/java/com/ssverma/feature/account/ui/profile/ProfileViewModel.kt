package com.ssverma.feature.account.ui.profile

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ssverma.core.backup.BackupRepository
import com.ssverma.core.backup.model.isGoogleSignInCancelled
import com.ssverma.core.billing.BillingRepository
import com.ssverma.core.billing.model.BillingProduct
import com.ssverma.core.billing.model.DebugProOverride
import com.ssverma.core.billing.model.PurchaseResult
import com.ssverma.core.ccm.AppConfigProvider
import com.ssverma.core.ui.UiText
import com.ssverma.feature.account.R
import com.ssverma.feature.account.domain.model.Profile
import com.ssverma.feature.account.domain.repository.AccountRepository
import com.ssverma.feature.account.domain.seeder.DatabaseSeeder
import com.ssverma.shared.data.debug.DebugConfigManager
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.auth.TmdbAuthProvider
import com.ssverma.shared.domain.auth.TraktAuthProvider
import com.ssverma.shared.domain.model.AppTheme
import com.ssverma.shared.domain.model.auth.AuthState
import com.ssverma.shared.domain.model.library.FourFavoritesDefaults
import com.ssverma.shared.domain.model.library.FourFavoritesSlotItem
import com.ssverma.shared.domain.model.library.PinnedFavoriteRef
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.release.ReleaseRadarConfig
import com.ssverma.shared.domain.repository.AppConfigRepository
import com.ssverma.shared.domain.repository.ConfigurationRepository
import com.ssverma.shared.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val tmdbAuthProvider: TmdbAuthProvider,
    private val billingRepository: BillingRepository,
    private val backupRepository: BackupRepository,
    private val appConfigRepository: AppConfigRepository,
    private val configurationRepository: ConfigurationRepository,
    private val libraryRepository: LibraryRepository,
    private val appConfigProvider: AppConfigProvider,
    private val traktAuthProvider: TraktAuthProvider,
    private val debugConfigManager: DebugConfigManager,
    private val optionalDatabaseSeeder: Optional<DatabaseSeeder>
) : ViewModel() {

    private val databaseSeeder: DatabaseSeeder
        get() = if (optionalDatabaseSeeder.isPresent) optionalDatabaseSeeder.get() else DatabaseSeeder.NoOp

    private val _uiState = MutableStateFlow(ProfileScreenState())
    val uiState = _uiState.asStateFlow()

    private var currentPinnedRefs: List<PinnedFavoriteRef> = emptyList()

    init {
        val isPaywallEnabledRemotely = appConfigProvider.getBoolean(
            key = "show_pro_paywall_enabled",
            defaultValue = true
        )
        _uiState.update { it.copy(isPaywallRemoteEnabled = isPaywallEnabledRemotely) }

        viewModelScope.launch {
            debugConfigManager.proOverride.collectLatest { override ->
                _uiState.update { it.copy(proOverride = override) }
            }
        }
        viewModelScope.launch {
            debugConfigManager.isMockTraktEnabled.collectLatest { isMock ->
                _uiState.update { it.copy(isMockTraktEnabled = isMock) }
            }
        }
        viewModelScope.launch {
            debugConfigManager.customTraktClientId.collectLatest { clientId ->
                _uiState.update { it.copy(customTraktClientId = clientId) }
            }
        }
        viewModelScope.launch {
            debugConfigManager.isAdsDisabled.collectLatest { disabled ->
                _uiState.update { it.copy(isAdsDisabled = disabled) }
            }
        }

        viewModelScope.launch {
            traktAuthProvider.authState.collectLatest { traktState ->
                _uiState.update { it.copy(traktAuthState = traktState) }
            }
        }

        viewModelScope.launch {
            billingRepository.isProActive.collectLatest { isPro ->
                _uiState.update { it.copy(isProActive = isPro) }
            }
        }

        viewModelScope.launch {
            billingRepository.purchaseEvents.collect { event ->
                when (event) {
                    is PurchaseResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isPurchasingProduct = false,
                                isPaywallVisible = false,
                                message = UiText.StaticText(R.string.purchase_success)
                            )
                        }
                    }

                    is PurchaseResult.Error -> {
                        val errorText = if (!event.message.isNullOrBlank()) {
                            UiText.DynamicText(event.message)
                        } else {
                            UiText.StaticText(R.string.purchase_failed)
                        }
                        _uiState.update {
                            it.copy(
                                isPurchasingProduct = false,
                                paywallErrorMessage = errorText
                            )
                        }
                    }

                    is PurchaseResult.UserCancelled -> {
                        _uiState.update {
                            it.copy(
                                isPurchasingProduct = false,
                                paywallErrorMessage = null
                            )
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            val uid = backupRepository.getEffectiveUserId()
            val pseudonym = "Cinephile #${kotlin.math.abs(uid.hashCode() % 900) + 100}"
            _uiState.update { it.copy(guestPseudonym = pseudonym) }
        }

        viewModelScope.launch {
            backupRepository.googleUser.collectLatest { user ->
                _uiState.update { state ->
                    val updatedProfile = if (state.profileContent is ProfileContentState.Success) {
                        if (state.profileContent.profile.id == 0 && user != null) {
                            state.profileContent.profile.copy(
                                displayName = user.displayName,
                                imageUrl = user.photoUrl.orEmpty()
                            )
                        } else {
                            state.profileContent.profile
                        }
                    } else null
                    state.copy(
                        googleUser = user,
                        profileContent = if (updatedProfile != null)
                            ProfileContentState.Success(updatedProfile)
                        else state.profileContent
                    )
                }
            }
        }

        viewModelScope.launch {
            backupRepository.backupStatus.collectLatest { status ->
                _uiState.update { it.copy(backupStatus = status) }
            }
        }

        viewModelScope.launch {
            backupRepository.lastBackupMetadata.collectLatest { metadata ->
                _uiState.update { it.copy(lastBackupMetadata = metadata) }
            }
        }

        viewModelScope.launch {
            backupRepository.backupFrequency.collectLatest { frequency ->
                _uiState.update { it.copy(backupFrequency = frequency) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.appTheme.collectLatest { theme ->
                _uiState.update { it.copy(currentTheme = theme) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.isDynamicColorEnabled.collectLatest { dynamicColor ->
                _uiState.update { it.copy(isDynamicColorEnabled = dynamicColor) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.watchProviderRegion.collectLatest { region ->
                _uiState.update { it.copy(watchProviderRegion = region) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.userStreamingSubscriptions.collectLatest { subscriptions ->
                _uiState.update { it.copy(userStreamingSubscriptions = subscriptions) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.userSeededGenres.collectLatest { genres ->
                _uiState.update { it.copy(userSeededGenres = genres) }
            }
        }

        viewModelScope.launch {
            combine(
                appConfigRepository.fourFavorites,
                libraryRepository.getAllFavorites()
            ) { pinnedRefs, favorites ->
                currentPinnedRefs = pinnedRefs
                val slots = FourFavoritesDefaults.resolveSlots(
                    pinnedRefs = pinnedRefs,
                    allFavorites = favorites
                )
                FourFavoritesUiPayload(
                    slots = slots,
                    candidates = favorites
                )
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { payload ->
                    _uiState.update { state ->
                        state.copy(
                            fourFavoritesSlots = payload.slots,
                            favoriteCandidates = payload.candidates
                        )
                    }
                }
        }

        viewModelScope.launch {
            appConfigRepository.isReleaseRadarEnabled.collectLatest { enabled ->
                _uiState.update { it.copy(isReleaseRadarEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            appConfigProvider.observeBoolean(
                ReleaseRadarConfig.REMOTE_KEY_RELEASE_RADAR_ENABLED,
                ReleaseRadarConfig.DEFAULT_RELEASE_RADAR_ENABLED
            ).collectLatest { remoteEnabled ->
                _uiState.update { it.copy(isReleaseRadarRemoteEnabled = remoteEnabled) }
            }
        }

        viewModelScope.launch {
            appConfigRepository.contentLanguage.collectLatest { language ->
                _uiState.update { it.copy(contentLanguage = language) }
            }
        }

        viewModelScope.launch {
            when (val result = configurationRepository.fetchCountries()) {
                is Result.Success -> {
                    _uiState.update { it.copy(availableRegions = result.data) }
                }

                else -> Unit
            }
        }

        viewModelScope.launch {
            when (val result = configurationRepository.fetchLanguages()) {
                is Result.Success -> {
                    _uiState.update { it.copy(availableLanguages = result.data) }
                }

                else -> Unit
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(availableProducts = billingRepository.getAvailableProducts()) }
        }

        viewModelScope.launch {
            tmdbAuthProvider.authFlow.collectLatest { authState ->
                if (authState is AuthState.Authorized.WithSession) {
                    fetchProfile()
                } else {
                    accountRepository.removeUserAccount()
                    _uiState.update {
                        it.copy(
                            profileContent = ProfileContentState.Success(
                                profile = Profile(
                                    id = 0,
                                    userName = "guest",
                                    displayName = "Guest User",
                                    imageUrl = ""
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    fun fetchProfile() {
        val user = backupRepository.googleUser.value
        val initialProfile = Profile(
            id = 0,
            userName = user?.displayName ?: "guest",
            displayName = user?.displayName ?: "Guest User",
            imageUrl = user?.photoUrl.orEmpty()
        )

        _uiState.update { state ->
            if (state.profileContent is ProfileContentState.Success) {
                state
            } else {
                state.copy(profileContent = ProfileContentState.Success(initialProfile))
            }
        }

        viewModelScope.launch {
            val sessionId = tmdbAuthProvider.getSessionId()
            if (!sessionId.isNullOrBlank()) {
                val profileResult = accountRepository.fetchProfile(sessionId = sessionId)
                if (profileResult is Result.Success) {
                    _uiState.update { it.copy(profileContent = ProfileContentState.Success(profile = profileResult.data)) }
                }
            }
        }
    }

    fun openPaywall() {
        _uiState.update { it.copy(isPaywallVisible = true, paywallErrorMessage = null) }
        viewModelScope.launch {
            _uiState.update { it.copy(availableProducts = billingRepository.getAvailableProducts()) }
        }
    }

    fun dismissPaywall() {
        _uiState.update {
            it.copy(
                isPaywallVisible = false,
                isPurchasingProduct = false,
                paywallErrorMessage = null
            )
        }
    }

    fun purchaseProduct(activity: Activity, product: BillingProduct) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPurchasingProduct = true, paywallErrorMessage = null) }
            val launched = billingRepository.purchaseProduct(activity, product)
            if (!launched) {
                val errorText = UiText.StaticText(R.string.purchase_failed)
                _uiState.update {
                    it.copy(
                        isPurchasingProduct = false,
                        paywallErrorMessage = errorText
                    )
                }
            }
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRestoringPurchases = true) }
            val success = billingRepository.restorePurchases()
            _uiState.update {
                it.copy(
                    isRestoringPurchases = false,
                    isPaywallVisible = if (success) false else it.isPaywallVisible,
                    message = if (success) UiText.StaticText(R.string.restore_success) else it.message,
                    paywallErrorMessage = if (!success) UiText.StaticText(R.string.restore_not_found) else null
                )
            }
        }
    }

    fun openThemeSheet() {
        _uiState.update { it.copy(isThemeSheetVisible = true) }
    }

    fun closeThemeSheet() {
        _uiState.update { it.copy(isThemeSheetVisible = false) }
    }

    fun updateTheme(theme: AppTheme) {
        viewModelScope.launch {
            appConfigRepository.updateAppTheme(theme = theme)
        }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            appConfigRepository.updateDynamicColor(enabled = enabled)
        }
    }

    fun openLocalizationSheet() {
        _uiState.update { it.copy(isLocalizationSheetVisible = true) }
    }

    fun closeLocalizationSheet() {
        _uiState.update { it.copy(isLocalizationSheetVisible = false) }
    }

    fun openStreamingSubscriptionsSheet() {
        _uiState.update { it.copy(isStreamingSubscriptionsSheetVisible = true) }
    }

    fun closeStreamingSubscriptionsSheet() {
        _uiState.update { it.copy(isStreamingSubscriptionsSheetVisible = false) }
    }

    fun openPreferredGenresSheet() {
        _uiState.update { it.copy(isPreferredGenresSheetVisible = true) }
    }

    fun closePreferredGenresSheet() {
        _uiState.update { it.copy(isPreferredGenresSheetVisible = false) }
    }

    fun openWidgetsSheet() {
        _uiState.update { it.copy(isWidgetsSheetVisible = true) }
    }

    fun closeWidgetsSheet() {
        _uiState.update { it.copy(isWidgetsSheetVisible = false) }
    }

    fun updateReleaseRadarEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appConfigRepository.updateReleaseRadarEnabled(enabled)
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true) }
            val result = backupRepository.signInWithGoogle(activity)
            result.onSuccess { user ->
                _uiState.update { state ->
                    state.copy(
                        isSigningIn = false,
                        message = UiText.DynamicText("Signed in as ${user.displayName}")
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isSigningIn = false,
                        message = if (error.isGoogleSignInCancelled()) {
                            null
                        } else {
                            UiText.StaticText(R.string.google_sign_in_failed)
                        }
                    )
                }
            }
        }
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningOut = true) }
            backupRepository.signOutGoogle()
            val uid = backupRepository.getEffectiveUserId()
            val pseudonym = "Cinephile #${kotlin.math.abs(uid.hashCode() % 900) + 100}"
            _uiState.update {
                it.copy(
                    isSigningOut = false,
                    guestPseudonym = pseudonym,
                    message = UiText.StaticText(R.string.google_signed_out)
                )
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            tmdbAuthProvider.logout()
            accountRepository.removeUserAccount()
            backupRepository.signOutGoogle()
            fetchProfile()
        }
    }

    fun openDeveloperPanel() {
        _uiState.update { it.copy(isDeveloperPanelVisible = true) }
    }

    fun dismissDeveloperPanel() {
        _uiState.update { it.copy(isDeveloperPanelVisible = false) }
    }

    fun setDebugProOverride(override: DebugProOverride) {
        viewModelScope.launch {
            debugConfigManager.setProOverride(override = override)
        }
    }

    fun setDebugMockTraktEnabled(enabled: Boolean) {
        viewModelScope.launch {
            debugConfigManager.setMockTraktEnabled(enabled = enabled)
        }
    }

    fun saveDebugCustomTraktClientId(clientId: String) {
        viewModelScope.launch {
            debugConfigManager.setCustomTraktClientId(clientId = clientId)
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_key_saved_msg)
                )
            }
        }
    }

    fun setDebugAdsDisabled(disabled: Boolean) {
        viewModelScope.launch {
            debugConfigManager.setAdsDisabled(disabled = disabled)
        }
    }

    fun instantMockConnectTrakt() {
        viewModelScope.launch {
            traktAuthProvider.instantMockConnect()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_mock_connected_msg)
                )
            }
        }
    }

    fun disconnectTrakt() {
        viewModelScope.launch {
            traktAuthProvider.disconnect()
        }
    }

    fun populateDemoFavorites() {
        viewModelScope.launch {
            databaseSeeder.seedFavorites()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_seeded_favorites_msg)
                )
            }
        }
    }

    fun populateDemoWatchlist() {
        viewModelScope.launch {
            databaseSeeder.seedWatchlist()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_seeded_watchlist_msg)
                )
            }
        }
    }

    fun populateDemoHistory() {
        viewModelScope.launch {
            databaseSeeder.seedHistory()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_seeded_history_msg)
                )
            }
        }
    }

    fun clearLocalDatabase() {
        viewModelScope.launch {
            databaseSeeder.clearDatabase()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_cleared_db_msg)
                )
            }
        }
    }

    fun resetCinemaGame() {
        viewModelScope.launch {
            databaseSeeder.resetCinemaGame()
            _uiState.update {
                it.copy(
                    message = UiText.DynamicText("Daily Cinema Challenge state reset!")
                )
            }
        }
    }

    fun resetAllDebugOverrides() {
        viewModelScope.launch {
            debugConfigManager.resetAll()
            _uiState.update {
                it.copy(
                    message = UiText.StaticText(R.string.dev_overrides_reset_msg)
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun openFourFavoritePicker(slotIndex: Int) {
        if (slotIndex !in 0 until FourFavoritesDefaults.MaxSlots) return
        _uiState.update { state -> state.copy(activeFourFavoriteSlot = slotIndex) }
    }

    fun dismissFourFavoritePicker() {
        _uiState.update { state -> state.copy(activeFourFavoriteSlot = null) }
    }

    fun pinFourFavorite(mediaItem: SavedMediaItem) {
        val targetSlot = _uiState.value.activeFourFavoriteSlot ?: return
        viewModelScope.launch {
            val remainingRefs = currentPinnedRefs.filterNot { ref ->
                ref.slotIndex == targetSlot ||
                        (ref.mediaId == mediaItem.mediaId && ref.mediaType == mediaItem.mediaType)
            }
            val updatedRefs = remainingRefs + PinnedFavoriteRef(
                mediaId = mediaItem.mediaId,
                mediaType = mediaItem.mediaType,
                slotIndex = targetSlot
            )
            appConfigRepository.updateFourFavorites(refs = updatedRefs)
            _uiState.update { state -> state.copy(activeFourFavoriteSlot = null) }
        }
    }

    fun clearFourFavoriteSlot(slotIndex: Int) {
        viewModelScope.launch {
            val updatedRefs = currentPinnedRefs.filterNot { ref -> ref.slotIndex == slotIndex }
            appConfigRepository.updateFourFavorites(refs = updatedRefs)
            _uiState.update { state -> state.copy(activeFourFavoriteSlot = null) }
        }
    }

    fun notifyFourFavoritesShareFailed() {
        _uiState.update { state ->
            state.copy(message = UiText.StaticText(R.string.four_favorites_share_failed))
        }
    }

    fun openLibraryImportSheet() {
        _uiState.update { state -> state.copy(isLibraryImportSheetVisible = true) }
    }

    fun closeLibraryImportSheet() {
        _uiState.update { state -> state.copy(isLibraryImportSheetVisible = false) }
    }

    private data class FourFavoritesUiPayload(
        val slots: List<FourFavoritesSlotItem>,
        val candidates: List<SavedMediaItem>
    )
}
