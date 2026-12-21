package com.ssverma.feature.tv.navigation

import android.net.Uri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ssverma.core.navigation.nav3.Navigator
import com.ssverma.core.navigation.nav3.adaptiveDetailPaneMetadata
import com.ssverma.core.navigation.nav3.adaptiveExtraPaneMetadata
import com.ssverma.core.navigation.nav3.adaptiveListPaneMetadata
import com.ssverma.core.navigation.nav3.showTimeEntry
import com.ssverma.shared.ui.component.illustration.DetailPaneEmptyState
import com.ssverma.feature.account.navigation.ProfileNavKey
import com.ssverma.feature.community.navigation.CommunityDiscussionsNavKey
import com.ssverma.feature.payment.navigation.ProPaywallNavKey
import com.ssverma.feature.person.navigation.PersonDetailNavKey
import com.ssverma.feature.search.navigation.SearchNavKey
import com.ssverma.feature.tv.navigation.args.TvShowListingRoute
import com.ssverma.feature.tv.ui.details.TvEpisodeDetailsScreen
import com.ssverma.feature.tv.ui.details.TvEpisodeDetailsViewModel
import com.ssverma.feature.tv.ui.details.TvSeasonDetailsScreen
import com.ssverma.feature.tv.ui.details.TvSeasonDetailsViewModel
import com.ssverma.feature.tv.ui.details.TvShowDetailsScreen
import com.ssverma.feature.tv.ui.details.TvShowDetailsViewModel
import com.ssverma.feature.tv.ui.details.TvShowImagePagerScreen
import com.ssverma.feature.tv.ui.details.TvShowImageShotsScreen
import com.ssverma.feature.tv.ui.details.TvShowReviewsScreen
import com.ssverma.feature.tv.ui.details.TvShowReviewsViewModel
import com.ssverma.feature.tv.ui.home.TvShowScreen
import com.ssverma.feature.tv.ui.list.TvShowListScreen
import com.ssverma.feature.tv.ui.list.TvShowListViewModel
import com.ssverma.showtime.feature.filter.navigation.WatchProviderHubNavKey

fun EntryProviderScope<NavKey>.tvEntries(
    navigator: Navigator,
    openLibraryPage: (NavKey) -> Unit
) {
    showTimeEntry<TvShowListingRoute>(
        metadata = {
            adaptiveListPaneMetadata(
                detailPlaceholder = { DetailPaneEmptyState() }
            )
        }
    ) { key ->
        TvShowListScreen(
            viewModel = hiltViewModel<TvShowListViewModel, TvShowListViewModel.Factory> { factory ->
                factory.create(key.args)
            },
            onBackPressed = { navigator.navigateUpFromListPane() },
            openTvShowDetails = { tvShowId ->
                navigator.navigateFromListToDetail(TvShowDetailNavKey(tvShowId))
            },
            openWatchHub = { provider ->
                navigator.navigate(
                    WatchProviderHubNavKey(
                        providerId = provider.providerId,
                        providerName = provider.providerName,
                        logoPath = Uri.encode(provider.logoPath),
                        isMovie = false,
                        source = "tv_list"
                    )
                )
            },
            openLibraryPage = openLibraryPage
        )
    }

    showTimeEntry<TvShowHomeNavKey> {
        TvShowScreen(
            openTvShowDetails = { tvShowId ->
                navigator.navigate(TvShowDetailNavKey(tvShowId))
            },
            openTvShowList = { listingRoute ->
                navigator.navigate(listingRoute)
            },
            openSearchPage = {
                navigator.navigate(SearchNavKey)
            },
            openAccountPage = {
                navigator.navigate(ProfileNavKey)
            },
            openWatchProviderHub = { provider ->
                navigator.navigate(
                    WatchProviderHubNavKey(
                        providerId = provider.providerId,
                        providerName = provider.providerName,
                        logoPath = Uri.encode(provider.logoPath),
                        isMovie = false,
                        source = "tv_home"
                    )
                )
            },
            openLibraryPage = openLibraryPage,
            openTvSeasonDetails = { seasonArgs ->
                navigator.navigate(
                    TvSeasonDetailNavKey(
                        tvShowId = seasonArgs.tvShowId,
                        seasonNumber = seasonArgs.seasonNumber,
                        tvShowTitle = seasonArgs.tvShowTitle,
                        tvShowPosterPath = seasonArgs.tvShowPosterPath,
                        tvShowBackdropPath = seasonArgs.tvShowBackdropPath
                    )
                )
            }
        )
    }

    showTimeEntry<TvShowDetailNavKey>(
        metadata = { adaptiveDetailPaneMetadata() }
    ) { key ->
        TvShowDetailsScreen(
            viewModel = hiltViewModel<TvShowDetailsViewModel, TvShowDetailsViewModel.Factory> { factory ->
                factory.create(key.tvShowId)
            },
            onBackPressed = { navigator.goBack() },
            openTvShowDetails = { tvShowId ->
                navigator.navigate(TvShowDetailNavKey(tvShowId))
            },
            openImageShotsList = {
                navigator.navigate(TvShowImageShotsNavKey(key.tvShowId))
            },
            openImageShot = { index ->
                navigator.navigate(TvShowImagePagerNavKey(key.tvShowId, index))
            },
            openReviewsList = { tvShowId ->
                navigator.navigate(TvShowReviewsNavKey(tvShowId))
            },
            openDiscussionsList = { args ->
                navigator.navigate(
                    CommunityDiscussionsNavKey.tvShow(
                        tvShowId = args.mediaId,
                        tvShowTitle = args.title,
                        posterImageUrl = args.posterImageUrl,
                        backdropImageUrl = args.backdropImageUrl
                    )
                )
            },
            openPersonDetails = { cast ->
                navigator.navigate(
                    PersonDetailNavKey(
                        personId = cast.id,
                        personName = cast.name,
                        personImageUrl = cast.avatarImageUrl,
                        source = "tv_show_credit"
                    )
                )
            },
            openTvShowList = { listingRoute ->
                navigator.navigate(listingRoute)
            },
            openTvSeasonDetails = { seasonLaunchable ->
                navigator.navigate(
                    TvSeasonDetailNavKey(
                        tvShowId = seasonLaunchable.tvShowId,
                        seasonNumber = seasonLaunchable.seasonNumber,
                        tvShowTitle = seasonLaunchable.tvShowTitle,
                        tvShowPosterPath = seasonLaunchable.tvShowPosterPath,
                        tvShowBackdropPath = seasonLaunchable.tvShowBackdropPath
                    )
                )
            },
            openTvEpisodeDetails = { episodeArgs ->
                navigator.navigate(
                    TvEpisodeDetailNavKey(
                        tvShowId = episodeArgs.tvShowId,
                        seasonNumber = episodeArgs.seasonNumber,
                        episodeNumber = episodeArgs.episodeNumber,
                        tvShowTitle = episodeArgs.tvShowTitle,
                        tvShowPosterPath = episodeArgs.tvShowPosterPath,
                        tvShowBackdropPath = episodeArgs.tvShowBackdropPath
                    )
                )
            },
            openWatchHub = { provider ->
                navigator.navigate(
                    WatchProviderHubNavKey(
                        providerId = provider.providerId,
                        providerName = provider.providerName,
                        logoPath = Uri.encode(provider.logoPath),
                        isMovie = false,
                        source = "tv_details"
                    )
                )
            },
            openLibraryPage = openLibraryPage,
            openProPaywall = { navigator.navigate(ProPaywallNavKey) },
            isSideBySideRootDetail = navigator.isSideBySideDetailRoot(key)
        )
    }

    showTimeEntry<TvShowReviewsNavKey>(
        metadata = { adaptiveExtraPaneMetadata() }
    ) { key ->
        TvShowReviewsScreen(
            viewModel = hiltViewModel<TvShowReviewsViewModel, TvShowReviewsViewModel.Factory> { factory ->
                factory.create(key.tvShowId)
            },
            onBackPress = { navigator.goBack() }
        )
    }

    showTimeEntry<TvShowImageShotsNavKey> { key ->
        TvShowImageShotsScreen(
            onBackPressed = { navigator.goBack() },
            openImagePager = { index ->
                navigator.navigate(TvShowImagePagerNavKey(key.tvShowId, index))
            },
            viewModel = hiltViewModel<TvShowDetailsViewModel, TvShowDetailsViewModel.Factory> { factory ->
                factory.create(key.tvShowId)
            }
        )
    }

    showTimeEntry<TvShowImagePagerNavKey> { key ->
        TvShowImagePagerScreen(
            defaultPageIndex = key.initialPageIndex,
            onBackPressed = { navigator.goBack() },
            viewModel = hiltViewModel<TvShowDetailsViewModel, TvShowDetailsViewModel.Factory> { factory ->
                factory.create(key.tvShowId)
            }
        )
    }

    showTimeEntry<TvSeasonDetailNavKey>(
        metadata = { adaptiveExtraPaneMetadata() }
    ) { key ->
        TvSeasonDetailsScreen(
            viewModel = hiltViewModel<TvSeasonDetailsViewModel, TvSeasonDetailsViewModel.Factory> { factory ->
                factory.create(
                    tvShowId = key.tvShowId,
                    seasonNumber = key.seasonNumber,
                    tvShowTitle = key.tvShowTitle,
                    tvShowPosterPath = key.tvShowPosterPath,
                    tvShowBackdropPath = key.tvShowBackdropPath
                )
            },
            onBackPress = { navigator.goBack() },
            openEpisodeDetails = { episodeLaunchable ->
                navigator.navigate(
                    TvEpisodeDetailNavKey(
                        tvShowId = episodeLaunchable.tvShowId,
                        seasonNumber = episodeLaunchable.seasonNumber,
                        episodeNumber = episodeLaunchable.episodeNumber,
                        tvShowTitle = episodeLaunchable.tvShowTitle,
                        tvShowPosterPath = episodeLaunchable.tvShowPosterPath,
                        tvShowBackdropPath = episodeLaunchable.tvShowBackdropPath
                            ?: key.tvShowBackdropPath
                    )
                )
            },
            openPersonDetails = { cast ->
                navigator.navigate(
                    PersonDetailNavKey(
                        personId = cast.id,
                        personName = cast.name,
                        personImageUrl = cast.avatarImageUrl,
                        source = "tv_season_credit"
                    )
                )
            }
        )
    }

    showTimeEntry<TvEpisodeDetailNavKey>(
        metadata = { adaptiveExtraPaneMetadata() }
    ) { key ->
        TvEpisodeDetailsScreen(
            viewModel = hiltViewModel<TvEpisodeDetailsViewModel, TvEpisodeDetailsViewModel.Factory> { factory ->
                factory.create(
                    tvShowId = key.tvShowId,
                    seasonNumber = key.seasonNumber,
                    episodeNumber = key.episodeNumber,
                    tvShowTitle = key.tvShowTitle,
                    tvShowPosterPath = key.tvShowPosterPath,
                    tvShowBackdropPath = key.tvShowBackdropPath
                )
            },
            onPreviousEpisodeClick = { episodeLaunchable ->
                navigator.popOr(
                    predicate = { prevKey ->
                        prevKey is TvEpisodeDetailNavKey &&
                                prevKey.tvShowId == episodeLaunchable.tvShowId &&
                                prevKey.seasonNumber == episodeLaunchable.seasonNumber &&
                                prevKey.episodeNumber == episodeLaunchable.episodeNumber
                    },
                    onFallback = {
                        navigator.navigateReplace(
                            TvEpisodeDetailNavKey(
                                tvShowId = episodeLaunchable.tvShowId,
                                seasonNumber = episodeLaunchable.seasonNumber,
                                episodeNumber = episodeLaunchable.episodeNumber,
                                tvShowTitle = episodeLaunchable.tvShowTitle,
                                tvShowPosterPath = episodeLaunchable.tvShowPosterPath,
                                tvShowBackdropPath = episodeLaunchable.tvShowBackdropPath
                                    ?: key.tvShowBackdropPath
                            )
                        )
                    }
                )
            },
            onNextEpisodeClick = { episodeLaunchable ->
                navigator.navigate(
                    TvEpisodeDetailNavKey(
                        tvShowId = episodeLaunchable.tvShowId,
                        seasonNumber = episodeLaunchable.seasonNumber,
                        episodeNumber = episodeLaunchable.episodeNumber,
                        tvShowTitle = episodeLaunchable.tvShowTitle,
                        tvShowPosterPath = episodeLaunchable.tvShowPosterPath,
                        tvShowBackdropPath = episodeLaunchable.tvShowBackdropPath
                            ?: key.tvShowBackdropPath
                    )
                )
            },
            openDiscussionsList = { args ->
                navigator.navigate(
                    CommunityDiscussionsNavKey.tvEpisode(
                        tvShowId = args.mediaId,
                        seasonNumber = args.seasonNumber ?: 0,
                        episodeNumber = args.episodeNumber ?: 0,
                        episodeTitle = args.title,
                        posterImageUrl = args.posterImageUrl,
                        backdropImageUrl = args.backdropImageUrl
                    )
                )
            },
            onBackPress = { navigator.goBack() },
            openPersonDetails = { cast ->
                navigator.navigate(
                    PersonDetailNavKey(
                        personId = cast.id,
                        personName = cast.name,
                        personImageUrl = cast.avatarImageUrl,
                        source = "tv_episode_credit"
                    )
                )
            }
        )
    }
}
