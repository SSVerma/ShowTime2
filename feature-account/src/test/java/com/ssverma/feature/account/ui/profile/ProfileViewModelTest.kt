package com.ssverma.feature.account.ui.profile

import android.app.Activity
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.ssverma.core.backup.model.BackupStatus
import com.ssverma.core.backup.model.GoogleSignInCancelledException
import com.ssverma.core.billing.BillingConstants
import com.ssverma.core.billing.model.DebugProOverride
import com.ssverma.core.billing.model.PurchaseResult
import com.ssverma.core.testing.dispatcher.MainDispatcherRule
import com.ssverma.core.testing.fakes.FakeAppConfigProvider
import com.ssverma.core.testing.fakes.FakeBillingRepository
import com.ssverma.core.ui.UiText
import com.ssverma.feature.account.R
import com.ssverma.feature.account.domain.repository.AccountRepository
import com.ssverma.feature.account.domain.seeder.DatabaseSeeder
import com.ssverma.shared.data.debug.DebugConfigManager
import com.ssverma.shared.domain.auth.TmdbAuthProvider
import com.ssverma.shared.domain.auth.TraktAuthProvider
import com.ssverma.shared.domain.model.AppTheme
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.auth.AuthState
import com.ssverma.shared.domain.model.auth.TraktAuthState
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.release.ReleaseRadarConfig
import com.ssverma.shared.domain.repository.LibraryRepository
import com.ssverma.shared.testing.fakes.FakeAppConfigRepository
import com.ssverma.shared.testing.fakes.FakeBackupRepository
import com.ssverma.shared.testing.fakes.FakeConfigurationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Optional

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fakeBillingRepository = FakeBillingRepository(initialProActive = false)
    private val fakeBackupRepository = FakeBackupRepository()
    private val fakeAppConfigRepository = FakeAppConfigRepository(initialTheme = AppTheme.System)
    private val fakeAppConfigProvider = FakeAppConfigProvider()
    private val fakeConfigurationRepository = FakeConfigurationRepository()

    private val mockAccountRepository: AccountRepository = mockk(relaxed = true)
    private val mockLibraryRepository: LibraryRepository = mockk(relaxed = true)
    private val mockTmdbAuthProvider: TmdbAuthProvider = mockk(relaxed = true)
    private val mockTraktAuthProvider: TraktAuthProvider = mockk(relaxed = true)
    private val mockDebugConfigManager: DebugConfigManager = mockk(relaxed = true)
    private val mockDatabaseSeeder: DatabaseSeeder = mockk(relaxed = true)

    private val authFlow = MutableSharedFlow<AuthState>(replay = 1)
    private val traktAuthFlow = MutableStateFlow<TraktAuthState>(TraktAuthState.Disconnected)
    private val favoritesFlow = MutableStateFlow<List<SavedMediaItem>>(emptyList())

    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setUp() {
        coEvery { mockTmdbAuthProvider.authFlow } returns authFlow
        authFlow.tryEmit(AuthState.Unauthorized)
        every { mockTraktAuthProvider.authState } returns traktAuthFlow
        every { mockDebugConfigManager.proOverride } returns MutableStateFlow(DebugProOverride.AUTO)
        every { mockDebugConfigManager.isMockTraktEnabled } returns MutableStateFlow(true)
        every { mockDebugConfigManager.customTraktClientId } returns MutableStateFlow("")
        every { mockDebugConfigManager.isAdsDisabled } returns MutableStateFlow(false)
        every { mockLibraryRepository.getAllFavorites() } returns favoritesFlow

        viewModel = ProfileViewModel(
            accountRepository = mockAccountRepository,
            tmdbAuthProvider = mockTmdbAuthProvider,
            billingRepository = fakeBillingRepository,
            backupRepository = fakeBackupRepository,
            appConfigRepository = fakeAppConfigRepository,
            configurationRepository = fakeConfigurationRepository,
            libraryRepository = mockLibraryRepository,
            appConfigProvider = fakeAppConfigProvider,
            traktAuthProvider = mockTraktAuthProvider,
            debugConfigManager = mockDebugConfigManager,
            optionalDatabaseSeeder = Optional.of(mockDatabaseSeeder)
        )
    }

    @Test
    fun `initial state reflects unauthenticated guest and free user`() = runTest {
        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isProActive).isFalse()
            assertThat(state.isPaywallVisible).isFalse()
            assertThat(state.isRestoringPurchases).isFalse()
            assertThat(state.currentTheme).isEqualTo(AppTheme.System)
            assertThat(state.googleUser).isNull()
            assertThat(state.backupStatus).isEqualTo(BackupStatus.Idle)
            assertThat(state.profileContent).isInstanceOf(ProfileContentState.Success::class.java)

            val profile = (state.profileContent as ProfileContentState.Success).profile
            assertThat(profile.userName).isEqualTo("guest")
        }
    }

    @Test
    fun `openPaywall sets paywall visibility to true`() = runTest {
        viewModel.openPaywall()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isPaywallVisible).isTrue()
        }
    }

    @Test
    fun `dismissPaywall sets paywall visibility to false`() = runTest {
        viewModel.openPaywall()
        viewModel.dismissPaywall()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isPaywallVisible).isFalse()
        }
    }

    @Test
    fun `restorePurchases sets message on success`() = runTest {
        fakeBillingRepository.restoreSuccessToReturn = true

        viewModel.restorePurchases()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isRestoringPurchases).isFalse()
            assertThat(state.message).isInstanceOf(UiText.StaticText::class.java)
            val staticText = state.message as UiText.StaticText
            assertThat(staticText.resId).isEqualTo(R.string.restore_success)
        }
    }

    @Test
    fun `restorePurchases sets paywallErrorMessage on failure`() = runTest {
        fakeBillingRepository.restoreSuccessToReturn = false

        viewModel.restorePurchases()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isRestoringPurchases).isFalse()
            assertThat(state.paywallErrorMessage).isInstanceOf(UiText.StaticText::class.java)
            val staticText = state.paywallErrorMessage as UiText.StaticText
            assertThat(staticText.resId).isEqualTo(R.string.restore_not_found)
        }
    }

    @Test
    fun `purchaseProduct sets error message when launch fails`() = runTest {
        fakeBillingRepository.purchaseSuccessToReturn = false
        val dummyProduct = fakeBillingRepository.getAvailableProducts().first()
        val mockActivity: Activity = mockk(relaxed = true)

        viewModel.purchaseProduct(activity = mockActivity, product = dummyProduct)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isPurchasingProduct).isFalse()
            assertThat(state.paywallErrorMessage).isInstanceOf(UiText.StaticText::class.java)
            val staticText = state.paywallErrorMessage as UiText.StaticText
            assertThat(staticText.resId).isEqualTo(R.string.purchase_failed)
        }
    }

    @Test
    fun `purchaseEvents Success dismisses paywall and sets success message`() = runTest {
        viewModel.openPaywall()
        viewModel.uiState.test {
            assertThat(awaitItem().isPaywallVisible).isTrue()
        }

        fakeBillingRepository.emitPurchaseResult(
            PurchaseResult.Success(
                productId = BillingConstants.SKU_PRO_YEARLY,
                purchaseToken = "token"
            )
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isPaywallVisible).isFalse()
            assertThat(state.isPurchasingProduct).isFalse()
            assertThat(state.message).isInstanceOf(UiText.StaticText::class.java)
            val staticText = state.message as UiText.StaticText
            assertThat(staticText.resId).isEqualTo(R.string.purchase_success)
        }
    }

    @Test
    fun `purchaseEvents Error sets error message and resets purchasing state`() = runTest {
        fakeBillingRepository.emitPurchaseResult(
            PurchaseResult.Error(
                responseCode = -1,
                message = "Billing test error"
            )
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isPurchasingProduct).isFalse()
            assertThat(state.paywallErrorMessage).isInstanceOf(UiText.DynamicText::class.java)
            val paywallErrorText = state.paywallErrorMessage as UiText.DynamicText
            assertThat(paywallErrorText.text).isEqualTo("Billing test error")
        }
    }

    @Test
    fun `updateTheme delegates to AppConfigRepository`() = runTest {
        viewModel.updateTheme(AppTheme.Dark)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.currentTheme).isEqualTo(AppTheme.Dark)
        }
    }

    @Test
    fun `logout delegates to authManager and accountRepository`() = runTest {
        viewModel.logout()

        coVerify {
            mockTmdbAuthProvider.logout()
            mockAccountRepository.removeUserAccount()
        }
    }

    @Test
    fun `populateDemoFavorites delegates to databaseSeeder`() = runTest {
        viewModel.populateDemoFavorites()

        coVerify {
            mockDatabaseSeeder.seedFavorites()
        }
    }

    @Test
    fun `populateDemoWatchlist delegates to databaseSeeder`() = runTest {
        viewModel.populateDemoWatchlist()

        coVerify {
            mockDatabaseSeeder.seedWatchlist()
        }
    }

    @Test
    fun `populateDemoHistory delegates to databaseSeeder`() = runTest {
        viewModel.populateDemoHistory()

        coVerify {
            mockDatabaseSeeder.seedHistory()
        }
    }

    @Test
    fun `clearLocalDatabase delegates to databaseSeeder`() = runTest {
        viewModel.clearLocalDatabase()

        coVerify {
            mockDatabaseSeeder.clearDatabase()
        }
    }

    @Test
    fun `resetCinemaGame delegates to databaseSeeder`() = runTest {
        viewModel.resetCinemaGame()

        coVerify {
            mockDatabaseSeeder.resetCinemaGame()
        }
    }

    @Test
    fun `signOutGoogle updates google user and message`() = runTest {
        viewModel.signOutGoogle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.googleUser).isNull()
            assertThat(state.guestPseudonym).startsWith("Cinephile #")
        }
    }

    @Test
    fun `signInWithGoogle on cancellation resets loading without error message`() = runTest {
        val mockActivity: Activity = mockk(relaxed = true)
        fakeBackupRepository.signInFailureException = GoogleSignInCancelledException()

        viewModel.signInWithGoogle(mockActivity)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isSigningIn).isFalse()
            assertThat(state.message).isNull()
        }
    }

    @Test
    fun `signInWithGoogle on unexpected error sets error message and resets loading`() = runTest {
        val mockActivity: Activity = mockk(relaxed = true)
        fakeBackupRepository.signInFailureException = RuntimeException("Network down")

        viewModel.signInWithGoogle(mockActivity)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isSigningIn).isFalse()
            assertThat(state.message).isInstanceOf(UiText.StaticText::class.java)
            val staticText = state.message as UiText.StaticText
            assertThat(staticText.resId).isEqualTo(R.string.google_sign_in_failed)
        }
    }

    @Test
    fun `updateReleaseRadarEnabled updates appConfigRepository and uiState`() = runTest {
        viewModel.updateReleaseRadarEnabled(false)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isReleaseRadarEnabled).isFalse()
        }

        viewModel.updateReleaseRadarEnabled(true)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isReleaseRadarEnabled).isTrue()
        }
    }

    @Test
    fun `isReleaseRadarRemoteEnabled reacts to remote config updates`() = runTest {
        viewModel.uiState.test {
            val initialState = awaitItem()
            assertThat(initialState.isReleaseRadarRemoteEnabled).isTrue()

            fakeAppConfigProvider.setBoolean(
                ReleaseRadarConfig.REMOTE_KEY_RELEASE_RADAR_ENABLED,
                false
            )

            val disabledState = awaitItem()
            assertThat(disabledState.isReleaseRadarRemoteEnabled).isFalse()

            fakeAppConfigProvider.setBoolean(
                ReleaseRadarConfig.REMOTE_KEY_RELEASE_RADAR_ENABLED,
                true
            )

            val reEnabledState = awaitItem()
            assertThat(reEnabledState.isReleaseRadarRemoteEnabled).isTrue()
        }
    }

    @Test
    fun `openPreferredGenresSheet and closePreferredGenresSheet update visibility correctly`() =
        runTest {
            viewModel.openPreferredGenresSheet()
            assertThat(viewModel.uiState.value.isPreferredGenresSheetVisible).isTrue()

            viewModel.closePreferredGenresSheet()
            assertThat(viewModel.uiState.value.isPreferredGenresSheetVisible).isFalse()
        }

    @Test
    fun `userSeededGenres reflects repository updates`() = runTest {
        fakeAppConfigRepository.updateSeededGenres(setOf(28, 12, 878))
        assertThat(viewModel.uiState.value.userSeededGenres).containsExactly(28, 12, 878)
    }

    @Test
    fun `fourFavorites pins replaces deduplicates and clears slots reactively`() = runTest {
        val inception = SavedMediaItem(
            mediaId = 27205,
            mediaType = MediaType.Movie,
            title = "Inception",
            posterImageUrl = "https://image.tmdb.org/t/p/w500/custom_inception.jpg",
            backdropImageUrl = "",
            voteAvg = 8.4f,
            releaseDate = "2010-07-16",
            addedAt = 100L
        )
        val breakingBad = SavedMediaItem(
            mediaId = 1396,
            mediaType = MediaType.Tv,
            title = "Breaking Bad",
            posterImageUrl = "https://image.tmdb.org/t/p/w500/bb.jpg",
            backdropImageUrl = "",
            voteAvg = 8.9f,
            releaseDate = "2008-01-20",
            addedAt = 200L
        )
        favoritesFlow.value = listOf(inception, breakingBad)

        viewModel.openFourFavoritePicker(slotIndex = 0)
        viewModel.pinFourFavorite(inception)

        assertThat(viewModel.uiState.value.activeFourFavoriteSlot).isNull()
        val pinnedState = viewModel.uiState.first { state ->
            state.fourFavoritesSlots[0].media == inception
        }
        assertThat(pinnedState.fourFavoritesSlots[0].media).isEqualTo(inception)

        // Pinning Inception to slot 2 moves it out of slot 0 (no duplicate pins)
        viewModel.openFourFavoritePicker(slotIndex = 2)
        viewModel.pinFourFavorite(inception)

        val movedState = viewModel.uiState.first { state ->
            state.fourFavoritesSlots[0].media == null &&
                    state.fourFavoritesSlots[2].media == inception
        }
        assertThat(movedState.fourFavoritesSlots[0].media).isNull()
        assertThat(movedState.fourFavoritesSlots[2].media).isEqualTo(inception)

        // Clear slot 2
        viewModel.clearFourFavoriteSlot(slotIndex = 2)
        val clearedState = viewModel.uiState.first { state ->
            state.fourFavoritesSlots[2].media == null
        }
        assertThat(clearedState.fourFavoritesSlots[2].media).isNull()
    }
}
