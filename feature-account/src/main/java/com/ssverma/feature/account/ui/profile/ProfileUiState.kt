package com.ssverma.feature.account.ui.profile

import androidx.compose.runtime.Immutable
import com.ssverma.core.backup.model.BackupFrequency
import com.ssverma.core.backup.model.BackupMetadata
import com.ssverma.core.backup.model.BackupStatus
import com.ssverma.core.backup.model.GoogleUser
import com.ssverma.core.billing.model.BillingProduct
import com.ssverma.core.billing.model.DebugProOverride
import com.ssverma.core.ui.UiText
import com.ssverma.feature.account.domain.model.Profile
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.AppTheme
import com.ssverma.shared.domain.model.Language
import com.ssverma.shared.domain.model.WatchProviderRegion
import com.ssverma.shared.domain.model.auth.TraktAuthState
import com.ssverma.shared.domain.model.library.FourFavoritesDefaults
import com.ssverma.shared.domain.model.library.FourFavoritesSlotItem
import com.ssverma.shared.domain.model.library.SavedMediaItem

@Immutable
data class ProfileScreenState(
    val profileContent: ProfileContentState = ProfileContentState.Loading,
    val isProActive: Boolean = false,
    val isPaywallVisible: Boolean = false,
    val isPaywallRemoteEnabled: Boolean = false,
    val availableProducts: List<BillingProduct> = emptyList(),
    val isRestoringPurchases: Boolean = false,
    val isPurchasingProduct: Boolean = false,
    val currentTheme: AppTheme = AppTheme.System,
    val isDynamicColorEnabled: Boolean = true,
    val isThemeSheetVisible: Boolean = false,
    val watchProviderRegion: String = "US",
    val availableRegions: List<WatchProviderRegion> = emptyList(),
    val contentLanguage: String = "en",
    val availableLanguages: List<Language> = emptyList(),
    val isLocalizationSheetVisible: Boolean = false,
    val userStreamingSubscriptions: Set<Int> = emptySet(),
    val isStreamingSubscriptionsSheetVisible: Boolean = false,
    val userSeededGenres: Set<Int> = emptySet(),
    val isPreferredGenresSheetVisible: Boolean = false,
    val isWidgetsSheetVisible: Boolean = false,
    val isLibraryImportSheetVisible: Boolean = false,
    val isReleaseRadarEnabled: Boolean = true,
    val isReleaseRadarRemoteEnabled: Boolean = true,
    val googleUser: GoogleUser? = null,
    val guestPseudonym: String = "Cinephile",
    val isSigningIn: Boolean = false,
    val isSigningOut: Boolean = false,
    val backupStatus: BackupStatus = BackupStatus.Idle,
    val lastBackupMetadata: BackupMetadata? = null,
    val backupFrequency: BackupFrequency = BackupFrequency.OFF,
    val traktAuthState: TraktAuthState = TraktAuthState.Disconnected,
    val isDeveloperPanelVisible: Boolean = false,
    val proOverride: DebugProOverride = DebugProOverride.AUTO,
    val isMockTraktEnabled: Boolean = false,
    val customTraktClientId: String = "",
    val isAdsDisabled: Boolean = false,
    val fourFavoritesSlots: List<FourFavoritesSlotItem> = FourFavoritesDefaults.emptySlots(),
    val favoriteCandidates: List<SavedMediaItem> = emptyList(),
    val activeFourFavoriteSlot: Int? = null,
    val paywallErrorMessage: UiText? = null,
    val message: UiText? = null
)

sealed interface ProfileContentState {
    data class Success(val profile: Profile) : ProfileContentState
    data object Loading : ProfileContentState
    data class Error(val failure: Failure.CoreFailure) : ProfileContentState
}