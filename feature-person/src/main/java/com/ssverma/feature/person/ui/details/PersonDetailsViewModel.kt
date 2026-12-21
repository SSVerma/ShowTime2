package com.ssverma.feature.person.ui.details

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ssverma.core.ui.UiState
import com.ssverma.feature.person.domain.model.PersonDetailsConfig
import com.ssverma.feature.person.domain.usecase.PersonDetailsUseCase
import com.ssverma.feature.person.ui.common.PersonDetailUiState
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.model.ImageShot
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.person.FilmographyCompletionSummary
import com.ssverma.shared.domain.model.person.PersonMedia
import com.ssverma.shared.domain.repository.LibraryRepository
import com.ssverma.shared.domain.usecase.person.ComputeFilmographyCompletionUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

@HiltViewModel(assistedFactory = PersonDetailsViewModel.Factory::class)
class PersonDetailsViewModel @AssistedInject constructor(
    @Assisted val personId: Int,
    private val personDetailsUseCase: PersonDetailsUseCase,
    private val libraryRepository: LibraryRepository,
    private val computeFilmographyCompletionUseCase: ComputeFilmographyCompletionUseCase
) : ViewModel() {

    private val loadedMediaByType = MutableStateFlow<Map<MediaType, List<PersonMedia>>>(emptyMap())
    private val activeBatchMediaType = MutableStateFlow<MediaType?>(null)
    private val batchFeedbackEvent = MutableStateFlow<BatchWatchlistFeedbackEvent?>(null)
    private val eventSequence = AtomicLong(0L)

    private val completionSummary: StateFlow<FilmographyCompletionSummary> = combine(
        loadedMediaByType,
        libraryRepository.getAllWatchHistory(),
        libraryRepository.getAllWatchlist()
    ) { mediaByType, watchedItems, watchlistItems ->
        computeFilmographyCompletionUseCase(
            mediaByType = mediaByType,
            watchedItems = watchedItems,
            watchlistItems = watchlistItems
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FilmographyCompletionSummary.Empty
        )

    val filmographyCompletionUiState: StateFlow<FilmographyCompletionUiState> = combine(
        completionSummary,
        activeBatchMediaType,
        batchFeedbackEvent
    ) { summary, activeType, event ->
        summary.toUiState(
            activeBatchMediaType = activeType,
            batchFeedbackEvent = event
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FilmographyCompletionUiState.Empty
        )

    var imageShots by mutableStateOf<List<ImageShot>>(emptyList())

    var personDetailUiState by mutableStateOf<PersonDetailUiState>(UiState.Idle)
        private set

    init {
        fetchPersonDetails()
    }

    fun fetchPersonDetails(coroutineScope: CoroutineScope = viewModelScope) {
        personDetailUiState = UiState.Loading

        coroutineScope.launch {
            val personDetailsConfig = PersonDetailsConfig(personId = personId)
            val result = personDetailsUseCase(personDetailsConfig)

            personDetailUiState = when (result) {
                is Result.Error -> {
                    loadedMediaByType.value = emptyMap()
                    UiState.Error(result.error)
                }

                is Result.Success -> {
                    imageShots = result.data.imageShots
                    loadedMediaByType.value = result.data.mediaByType
                    UiState.Success(result.data)
                }
            }
        }
    }

    fun addRemainingToWatchlist(mediaType: MediaType) {
        if (activeBatchMediaType.value != null) return

        val remainingCredits = completionSummary.value
            .statsFor(mediaType)
            ?.remainingToQueueItems
            .orEmpty()

        if (remainingCredits.isEmpty()) return

        activeBatchMediaType.value = mediaType

        viewModelScope.launch {
            val addedMediaIds = try {
                withContext(Dispatchers.Default) {
                    val savedItems = remainingCredits.map { credit ->
                        credit.toWatchlistSavedItem()
                    }
                    withContext(Dispatchers.IO) {
                        libraryRepository.addAllToWatchlist(savedItems)
                    }
                }
            } finally {
                activeBatchMediaType.value = null
            }

            batchFeedbackEvent.value = BatchWatchlistFeedbackEvent.Added(
                eventId = eventSequence.incrementAndGet(),
                addedMediaIds = addedMediaIds,
                mediaType = mediaType
            )
        }
    }

    fun removeQueuedFromWatchlist(mediaType: MediaType) {
        if (activeBatchMediaType.value != null) return

        val queuedMediaIds = completionSummary.value
            .statsFor(mediaType)
            ?.queuedMediaIds
            .orEmpty()

        if (queuedMediaIds.isEmpty()) return

        executeBatchRemove(mediaType = mediaType, mediaIds = queuedMediaIds)
    }

    fun undoBatchWatchlistAdd(mediaType: MediaType, mediaIds: List<Int>) {
        if (activeBatchMediaType.value != null || mediaIds.isEmpty()) return

        executeBatchRemove(mediaType = mediaType, mediaIds = mediaIds)
    }

    fun onBatchFeedbackEventConsumed(eventId: Long) {
        if (batchFeedbackEvent.value?.eventId == eventId) {
            batchFeedbackEvent.value = null
        }
    }

    private fun executeBatchRemove(mediaType: MediaType, mediaIds: List<Int>) {
        activeBatchMediaType.value = mediaType

        viewModelScope.launch {
            val removedCount = try {
                withContext(Dispatchers.IO) {
                    libraryRepository.removeAllFromWatchlist(mediaIds)
                }
            } finally {
                activeBatchMediaType.value = null
            }

            if (removedCount > 0) {
                batchFeedbackEvent.value = BatchWatchlistFeedbackEvent.Removed(
                    eventId = eventSequence.incrementAndGet(),
                    removedCount = removedCount,
                    mediaType = mediaType
                )
            }
        }
    }

    private fun PersonMedia.toWatchlistSavedItem(): SavedMediaItem {
        return SavedMediaItem(
            mediaId = id,
            mediaType = mediaType,
            title = title,
            posterImageUrl = posterImageUrl,
            backdropImageUrl = backdropImageUrl,
            voteAvg = voteAverage,
            releaseDate = releaseDate?.toString().orEmpty(),
            addedAt = 0L
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(personId: Int): PersonDetailsViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
