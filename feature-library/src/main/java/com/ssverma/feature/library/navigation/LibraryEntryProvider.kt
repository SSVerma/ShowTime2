package com.ssverma.feature.library.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ssverma.core.navigation.nav3.Navigator
import com.ssverma.core.navigation.nav3.adaptiveListPaneMetadata
import com.ssverma.core.navigation.nav3.showTimeEntry
import com.ssverma.shared.ui.component.illustration.DetailPaneEmptyState
import com.ssverma.feature.account.navigation.BackupSyncNavKey
import com.ssverma.feature.library.ui.backlog.BacklogChallengeScreen
import com.ssverma.feature.library.ui.backlog.detail.ChallengeDetailScreen
import com.ssverma.feature.library.ui.calendar.ReleaseCalendarScreen
import com.ssverma.feature.library.ui.diary.CinemaDiaryScreen
import com.ssverma.feature.library.ui.home.LibraryScreen
import com.ssverma.feature.library.ui.receipt.CinemaReceiptScreen
import com.ssverma.feature.library.ui.share.SecretSharedListScreen
import com.ssverma.feature.library.ui.taste.TasteProfileScreen
import com.ssverma.feature.library.ui.wrapped.CinephileWrappedScreen
import com.ssverma.feature.movie.navigation.MovieDetailNavKey
import com.ssverma.feature.payment.navigation.ProPaywallNavKey
import com.ssverma.feature.search.navigation.SearchNavKey
import com.ssverma.feature.tv.navigation.TvShowDetailNavKey

fun EntryProviderScope<NavKey>.libraryEntries(
    navigator: Navigator
) {
    showTimeEntry<LibraryHomeNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) { navKey ->
        LibraryNavScreen(
            args = navKey,
            onBackPressed = null,
            isTopLevel = true,
            navigator = navigator
        )
    }

    showTimeEntry<StandaloneLibraryNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) { navKey ->
        LibraryNavScreen(
            args = navKey,
            onBackPressed = {
                navigator.navigateUpFromListPane()
            },
            isTopLevel = false,
            navigator = navigator
        )
    }

    showTimeEntry<CinemaReceiptNavKey> {
        CinemaReceiptScreen(
            onBackPressed = {
                navigator.goBack()
            },
            onOpenProPaywall = {
                navigator.navigate(ProPaywallNavKey)
            }
        )
    }

    showTimeEntry<ReleaseCalendarNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) {
        ReleaseCalendarScreen(
            onBackClick = {
                navigator.navigateUpFromListPane()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            },
            onExploreClick = {
                navigator.navigate(SearchNavKey)
            }
        )
    }

    showTimeEntry<CinemaDiaryNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) {
        CinemaDiaryScreen(
            onBackClick = {
                navigator.navigateUpFromListPane()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            },
            onOpenTasteProfile = {
                navigator.navigate(TasteProfileNavKey)
            },
            onOpenWrapped = {
                navigator.navigate(CinephileWrappedNavKey)
            },
            onOpenChallenges = {
                navigator.navigate(BacklogChallengeNavKey)
            }
        )
    }

    showTimeEntry<TasteProfileNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) {
        TasteProfileScreen(
            onBackClick = {
                navigator.navigateUpFromListPane()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            },
            onOpenProPaywall = {
                navigator.navigate(ProPaywallNavKey)
            }
        )
    }

    showTimeEntry<CinephileWrappedNavKey> {
        CinephileWrappedScreen(
            onBackPressed = {
                navigator.goBack()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigate(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigate(TvShowDetailNavKey(tvShowId))
            },
            onNavigateToDiary = {
                navigator.navigate(CinemaDiaryNavKey)
            },
            onNavigateToDiscover = {
                navigator.navigate(SearchNavKey)
            },
            onNavigateToTasteProfile = {
                navigator.navigate(TasteProfileNavKey)
            },
            onOpenProPaywall = {
                navigator.navigate(ProPaywallNavKey)
            }
        )
    }

    showTimeEntry<BacklogChallengeNavKey> {
        BacklogChallengeScreen(
            onBackPressed = {
                navigator.goBack()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigate(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigate(TvShowDetailNavKey(tvShowId))
            },
            onOpenChallengeDetail = { challengeId ->
                navigator.navigate(ChallengeDetailNavKey(challengeId))
            },
            onNavigateToProPaywall = {
                navigator.navigate(ProPaywallNavKey)
            }
        )
    }

    showTimeEntry<ChallengeDetailNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) { navKey ->
        ChallengeDetailScreen(
            challengeId = navKey.challengeId,
            onBackClick = {
                navigator.navigateUpFromListPane()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            }
        )
    }

    showTimeEntry<SecretSharedListNavKey>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) { navKey ->
        SecretSharedListScreen(
            shareCode = navKey.shareCode,
            onBackClick = {
                navigator.navigateUpFromListPane()
            },
            onOpenMovieDetails = { movieId ->
                navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
            },
            onOpenTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            }
        )
    }
}

@Composable
private fun LibraryNavScreen(
    args: LibraryNavArgs,
    onBackPressed: (() -> Unit)?,
    isTopLevel: Boolean,
    navigator: Navigator
) {
    LibraryScreen(
        onBackPressed = onBackPressed,
        isTopLevel = isTopLevel,
        onMovieClicked = { movieId ->
            navigator.navigateFromListToDetail(MovieDetailNavKey(movieId))
        },
        onTvShowClicked = { tvShowId ->
            navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
        },
        openSearchPage = {
            navigator.navigate(SearchNavKey)
        },
        onNavigateToProPaywall = {
            navigator.navigate(ProPaywallNavKey)
        },
        onOpenBackup = {
            navigator.navigate(BackupSyncNavKey)
        },
        onOpenDiary = {
            navigator.navigate(CinemaDiaryNavKey)
        },
        onOpenCalendar = {
            navigator.navigate(ReleaseCalendarNavKey)
        },
        onOpenTasteProfile = {
            navigator.navigate(TasteProfileNavKey)
        },
        onOpenWrapped = {
            navigator.navigate(CinephileWrappedNavKey)
        },
        onOpenChallenges = {
            navigator.navigate(BacklogChallengeNavKey)
        },
        onOpenSecretSharedList = { code ->
            navigator.navigate(SecretSharedListNavKey(code))
        },
        initialTab = args.initialTab,
        initialMediaType = args.initialMediaType,
        targetCustomListId = args.targetCustomListId,
        openCreateCustomList = args.openCreateCustomList,
        attachMediaId = args.attachMediaId,
        attachMediaType = args.attachMediaType,
        attachMediaTitle = args.attachMediaTitle,
        attachMediaPosterUrl = args.attachMediaPosterUrl
    )
}
