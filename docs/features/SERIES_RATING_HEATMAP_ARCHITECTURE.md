# Episode Ratings ("Series Graph") Architecture

> Feature specification and performance/API-budget reference for the Episode Ratings section on `TvShowDetailsScreen` (`:feature-tv`).

---

## 1. Module & Layer Boundaries

All code resides inside `:feature-tv` following ShowTime's Clean Architecture and Dumb UI directives:

| Layer | File | Responsibility |
| :--- | :--- | :--- |
| **Domain Model & Builder** | `domain/model/SeriesRatingHeatmap.kt` | Defines `@Immutable` state models (`SeriesRatingHeatmap`, `HeatmapSeasonRow`, `HeatmapEpisodeCell`), rating tiers (`EpisodeRatingTier`), and `buildSeriesRatingHeatmap(...)` computation (averages, formatting, best episode, top season, episode counts). |
| **In-Memory Cache** | `domain/cache/SeriesHeatmapCache.kt` | Thread-safe `@Singleton` LRU cache (30 shows max, 6-hour TTL) keyed by `(tvShowId, includesAllSeasons)`. |
| **UseCase** | `domain/usecase/FetchSeriesRatingHeatmapUseCase.kt` | Runs on `@DefaultDispatcher` (`Dispatchers.Default`). Filters Season 0, checks cache, fetches lightweight season payloads with `Semaphore(3)` throttling, handles partial failures, and populates the cache. |
| **ViewModel** | `ui/details/TvShowDetailsViewModel.kt` | Exposes `heatmapState` and `isLoadingAllHeatmapSeasons`. Keeps loading lazy (`loadSeriesHeatmapIfNeeded()`), supports `retrySeriesHeatmap()` (`forceRefresh = true`), and `loadAllHeatmapSeasons()`. |
| **UI Components** | `ui/details/component/TvSeriesHeatmapSection.kt`<br>`ui/details/component/SeriesHeatmapChartComponents.kt`<br>`ui/details/component/SeriesHeatmapPalette.kt` | Purely declarative section chrome, `drawWithCache` sparkline, GPU-accelerated `Canvas` + `TextMeasurer` matrix, color palette, and flat interactive episode detail row. |

---

## 2. Lazy Viewport Loading & Scroll Idempotency

TMDB's `/tv/{id}` details endpoint returns season summaries only — individual episode ratings require `GET /tv/{id}/season/{n}`. To avoid unnecessary third-party API calls:

1. Opening `TvShowDetailsScreen` leaves `heatmapState` at `UiState.Idle` (**0** season requests).
2. `tvSeriesHeatmapSection` only emits its `LazyColumn` item when the show has regular seasons (`seasonNumber > 0 && episodeCount > 0`).
3. `LaunchedEffect(tvShowId)` invokes `viewModel.loadSeriesHeatmapIfNeeded()` once the item enters the viewport.
4. `loadSeriesHeatmapIfNeeded()` immediately returns if `_heatmapState.value !is UiState.Idle` or `heatmapJob?.isActive == true`.
   - **Result**: Scrolling up/down repeatedly past the section triggers **0 additional API calls** for the lifetime of that screen (and revisiting the show within 6 hours hits `SeriesHeatmapCache` with **0 calls**).

---

## 3. Caching & Throttling Safeguards

- **Cache Policy (`SeriesHeatmapCache`)**:
  - Capacity: **30 shows** (LRU eviction via access-ordered `LinkedHashMap` synchronized under a private lock).
  - TTL: **6 hours** (auto-evicted on stale lookup).
  - Full-series entries (`includesAllSeasons = true`) satisfy both partial and full requests and remove stale partial entries for the same `tvShowId`.
  - `retrySeriesHeatmap()` passes `forceRefresh = true` to bypass cache intentionally.
- **Request Safeguards (`FetchSeriesRatingHeatmapUseCase`)**:
  - `appendable = emptyList()` (omits credits, images, and videos).
  - Excludes Season 0 (Specials).
  - `DEFAULT_INITIAL_SEASON_LIMIT = 8` (longer shows expose a *"Load all N seasons"* button).
  - `MAX_CONCURRENT_REQUESTS = 3` via `Semaphore(3)` to prevent rate-limit bursts.
  - Partial failure tolerance: returns available seasons if at least one succeeds; surfaces `Result.Error` only if all fail.

---

## 4. TMDB API Call Budget

| Scenario | Extra Season Calls | Notes |
| :--- | :--- | :--- |
| **Best Case** (bounce before scrolling, no regular seasons, or cache hit within 6h) | **0 calls** | Zero extra load on TMDB; cached visits render in 0ms. |
| **Average Case** (scroll to section on a typical 1–5 season show) | **1–5 calls** | One lightweight call per regular season, max 3 concurrent, cached for 6h. |
| **Worst Case — Initial** (long-running 9+ season show, first visit) | **8 calls** (capped) | Throttled to 3 at a time via `Semaphore(3)`; never bursts all seasons on scroll. |
| **Worst Case — Expanded** (user explicitly taps *"Load all N seasons"* on an N-season show) | **N calls** (one-time) | Currently refetches all regular seasons to build the full heatmap, then caches as `includesAllSeasons = true` for 6h. |

> **Future optimization note**: If needed later, `loadAllHeatmapSeasons()` can reuse already-fetched seasons from the partial cache entry so expanding an N-season show only requests the missing `N - 8` seasons.

---

## 5. High-FPS Rendering Strategy

To maintain smooth 120 FPS vertical scrolling inside `LazyColumn`:

- **Single-Canvas Grid**: Both the pinned season column (`S1..Sn`) and scrollable episode matrix (`E1..En` + cells) render via `Modifier.drawWithCache` + `rememberTextMeasurer()` instead of per-cell Compose `Surface`/`Text` hierarchies.
- **Deduplicated Text Layouts**: Rating labels are cached in a `HashMap<Pair<String, Color>, TextLayoutResult>` per dataset/theme update.
- **Draw-Phase Viewport Culling**: `horizontalScrollState.value` is read inside `onDrawBehind` to skip off-screen columns without recomposing.
- **Phased Selection Read & Inset Borders**: Selection state is read via `selectedEpisodeProvider: () -> HeatmapEpisodeCell?` inside `onDrawBehind`, and borders are inset by `strokeWidth * 0.5f` so outer edges never clip.
- **Cached Sparkline & Flat Metrics Strip**: `SeasonTrendSparkline` caches `Path`, `Offset`s, `Brush`, and `Stroke` inside `drawWithCache`; `SeriesMetricsStrip` avoids `IntrinsicSize.Min` to eliminate extra layout passes.
