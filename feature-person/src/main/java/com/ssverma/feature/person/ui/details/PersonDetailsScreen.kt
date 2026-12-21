package com.ssverma.feature.person.ui.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ssverma.core.analytics.ui.TrackScreenView
import com.ssverma.core.ui.layout.ShowTimeBottomSheet
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.person.R
import com.ssverma.feature.person.analytics.PersonAnalyticsScreenName
import com.ssverma.feature.person.ui.details.component.ConfirmBatchAddWatchlistDialog
import com.ssverma.feature.person.ui.details.component.ConfirmBatchRemoveWatchlistDialog
import com.ssverma.feature.person.ui.details.content.PersonDetailsContent
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.ui.bottomsheet.ImagePagerContent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonDetailsScreen(
    personId: Int,
    initialName: String? = null,
    initialImageUrl: String? = null,
    onBackPress: () -> Unit,
    openMovieDetails: (movieId: Int) -> Unit,
    openTvShowDetails: (tvShowId: Int) -> Unit,
    openPersonAllImages: (personId: Int) -> Unit,
    viewModel: PersonDetailsViewModel,
    source: String = "default",
    isSideBySideRootDetail: Boolean = false
) {
    TrackScreenView(screenName = PersonAnalyticsScreenName.PERSON_DETAILS)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val filmographyCompletionState by viewModel.filmographyCompletionUiState.collectAsStateWithLifecycle()

    var profileImagePageIndex by remember { mutableIntStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    var pendingBatchAddMediaType by remember { mutableStateOf<MediaType?>(null) }
    var pendingBatchRemoveMediaType by remember { mutableStateOf<MediaType?>(null) }

    val batchFeedbackEvent = filmographyCompletionState.batchFeedbackEvent
    LaunchedEffect(batchFeedbackEvent?.eventId) {
        when (batchFeedbackEvent) {
            is BatchWatchlistFeedbackEvent.Added -> {
                if (batchFeedbackEvent.addedCount > 0) {
                    val message = context.resources.getQuantityString(
                        R.plurals.filmography_watchlist_added_message,
                        batchFeedbackEvent.addedCount,
                        batchFeedbackEvent.addedCount
                    )
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = context.getString(R.string.filmography_action_undo),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoBatchWatchlistAdd(
                            mediaType = batchFeedbackEvent.mediaType,
                            mediaIds = batchFeedbackEvent.addedMediaIds
                        )
                    }
                } else {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.filmography_watchlist_already_added)
                    )
                }
                viewModel.onBatchFeedbackEventConsumed(batchFeedbackEvent.eventId)
            }

            is BatchWatchlistFeedbackEvent.Removed -> {
                val message = context.resources.getQuantityString(
                    R.plurals.filmography_watchlist_removed_message,
                    batchFeedbackEvent.removedCount,
                    batchFeedbackEvent.removedCount
                )
                snackbarHostState.showSnackbar(message = message)
                viewModel.onBatchFeedbackEventConsumed(batchFeedbackEvent.eventId)
            }

            null -> Unit
        }
    }

    pendingBatchAddMediaType?.let { targetMediaType ->
        val pendingCount = filmographyCompletionState.statsFor(targetMediaType)
            ?.remainingToQueueCount ?: 0
        if (pendingCount > 0) {
            ConfirmBatchAddWatchlistDialog(
                count = pendingCount,
                onConfirm = {
                    pendingBatchAddMediaType = null
                    viewModel.addRemainingToWatchlist(targetMediaType)
                },
                onDismiss = { pendingBatchAddMediaType = null }
            )
        } else {
            pendingBatchAddMediaType = null
        }
    }

    pendingBatchRemoveMediaType?.let { targetMediaType ->
        val queuedCount = filmographyCompletionState.statsFor(targetMediaType)
            ?.inWatchlistCount ?: 0
        if (queuedCount > 0) {
            ConfirmBatchRemoveWatchlistDialog(
                count = queuedCount,
                onConfirm = {
                    pendingBatchRemoveMediaType = null
                    viewModel.removeQueuedFromWatchlist(targetMediaType)
                },
                onDismiss = { pendingBatchRemoveMediaType = null }
            )
        } else {
            pendingBatchRemoveMediaType = null
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PersonDetailsContent(
                personId = personId,
                initialName = initialName,
                initialImageUrl = initialImageUrl,
                personState = viewModel.personDetailUiState,
                filmographyCompletionState = filmographyCompletionState,
                onAddRemainingToWatchlist = { mediaType ->
                    val count = filmographyCompletionState.statsFor(mediaType)
                        ?.remainingToQueueCount ?: 0
                    if (count > LargeBatchConfirmThreshold) {
                        pendingBatchAddMediaType = mediaType
                    } else {
                        viewModel.addRemainingToWatchlist(mediaType)
                    }
                },
                onRemoveQueuedFromWatchlist = { mediaType ->
                    pendingBatchRemoveMediaType = mediaType
                },
                onRetry = { viewModel.fetchPersonDetails() },
                onBackPress = onBackPress,
                openImagePage = { pageIndex ->
                    profileImagePageIndex = pageIndex
                    showSheet = true
                },
                openMovieDetails = openMovieDetails,
                openTvShowDetails = openTvShowDetails,
                openPersonAllImages = openPersonAllImages,
                source = source,
                isSideBySideRootDetail = isSideBySideRootDetail,
                modifier = Modifier.fillMaxSize()
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(MaterialTheme.spacing.medium)
            )
        }

        if (showSheet) {
            ShowTimeBottomSheet(
                onDismissRequest = { showSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.background,
                dragHandle = null,
                allowAdaptiveDialog = false,
                modifier = Modifier.fillMaxSize()
            ) {
                ImagePagerContent(
                    imageShots = viewModel.imageShots,
                    defaultPageIndex = profileImagePageIndex,
                    onBackPressed = {
                        coroutineScope.launch {
                            sheetState.hide()
                        }.invokeOnCompletion {
                            if (!sheetState.isVisible) {
                                showSheet = false
                            }
                        }
                    }
                )
            }
        }
    }
}

private const val LargeBatchConfirmThreshold = 20
