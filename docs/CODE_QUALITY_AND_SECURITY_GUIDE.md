# ShowTime: Code Quality, Design System & Security Guide

## 1. Objective & Scope

This document defines the **Mandatory Code Quality, Design System, Architecture, and Security
Standards** for ShowTime. Every pull request, feature commit, and refactor must be validated against
the checklist in this guide before being merged into development or release branches.

---

## 2. Design System & Token Purity

### A. Colors (Zero Hardcoded Hex Codes)

* **Rule**: Never use `Color(0xFF...)` or `android.graphics.Color` directly in UI composables or
  custom modifiers.
* **Standard**: Strictly reference the semantic palette from `MaterialTheme.colorScheme`:
  ```kotlin
  // ❌ FORBIDDEN
  Modifier.background(Color(0xFF1E1E1E))
  Text(text = title, color = Color.White)

  // ✅ CORRECT
  Modifier.background(MaterialTheme.colorScheme.surface)
  Text(text = title, color = MaterialTheme.colorScheme.onSurface)
  ```
* **Tokens Reference**:
    - Backgrounds: `surface`, `surfaceVariant`, `background`, `surfaceContainer`
    - Content / Text: `onSurface`, `onSurfaceVariant`, `onPrimary`, `onBackground`
    - Accents & Highlights: `primary`, `secondary`, `tertiary`, `primaryContainer`
    - Dividers & Outlines: `outline`, `outlineVariant`

---

### B. Spacing & Padding (Zero Arbitrary Magic Numbers)

* **Rule**: Do not use ad-hoc raw numbers (e.g. `7.dp`, `13.dp`, `23.dp`) for standard component
  layouts.
* **Standard**: Use `MaterialTheme.spacing.*` tokens or standardized section spacing constants:
  ```kotlin
  // ❌ FORBIDDEN
  Modifier.padding(horizontal = 14.dp, vertical = 22.dp)

  // ✅ CORRECT
  Modifier.padding(
      horizontal = MaterialTheme.spacing.medium, // 16.dp
      vertical = MaterialTheme.spacing.large      // 24.dp
  )
  ```
* **Spacing Scale Reference (`core-ui/theme/Spacing.kt`)**:
    - `spacing.extraSmall`: `4.dp`
    - `spacing.small`: `8.dp`
    - `spacing.medium`: `16.dp`
    - `spacing.large`: `24.dp`
    - `spacing.extraLarge`: `32.dp`
    - Section Spacing: `SectionDefaults.SectionVerticalSpacing` (`24.dp`)

---

### C. Typography (Zero Ad-Hoc TextStyles)

* **Rule**: Do not declare manual `TextStyle(fontSize = 17.sp, ...)` in individual screens.
* **Standard**: Use `MaterialTheme.typography` hierarchy with `.copy()` only for small modifiers (
  e.g. `fontWeight = FontWeight.Bold`):
  ```kotlin
  // ❌ FORBIDDEN
  Text(text = "Overview", fontSize = 19.sp, fontWeight = FontWeight.W600)

  // ✅ CORRECT
  Text(
      text = stringResource(R.string.overview),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold
  )
  ```

---

### D. Ripple & Click Handling (Surface / Card `onClick` vs `Modifier.clickable`)

* **Rule**: Never use `Modifier.clickable { ... }` on container components like `Surface`, `Card`,
  `ElevatedCard`, or `OutlinedCard`.
* **Standard**: Always use the container's first-class `onClick = { ... }` parameter.
  ```kotlin
  // ❌ FORBIDDEN: Modifier.clickable suppresses or misclips container ripples and breaks M3 elevation/tint interaction
  Surface(
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().clickable { onItemClick() }
  ) { ... }

  Card(
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.clickable { onOpen() }
  ) { ... }

  // ✅ CORRECT: Surface/Card onClick guarantees bounded ripple animation, correct Role.Button semantics, and stateful interaction
  Surface(
      onClick = { onItemClick() },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth()
  ) { ... }

  Card(
      onClick = { onOpen() },
      shape = RoundedCornerShape(16.dp)
  ) { ... }
  ```
* **Rationale**: `Surface(onClick = ...)` and `Card(onClick = ...)` automatically attach the
  Material 3 `LocalIndication` / ripple cleanly bounded inside the container's `Shape`, provide
  accessible button semantics, and properly propagate interaction states without touch conflicts.

---

## 3. Localization & Accessibility

### A. Zero Hardcoded English Strings

* **Rule**: Every user-facing label, button title, dialog text, error message, and placeholder must
  reside in `res/values/strings.xml`.
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN
  Text(text = "Watch Trailer")
  Button(onClick = { ... }) { Text("Add to Watchlist") }

  // ✅ CORRECT
  Text(text = stringResource(R.string.watch_trailer))
  Button(onClick = { ... }) { Text(stringResource(R.string.add_to_watchlist)) }
  ```

### B. Accessibility & Touch Targets

* **Content Descriptions**: Every icon, clickable graphic, and poster MUST have a descriptive
  `contentDescription` (or `null` if purely decorative):
  ```kotlin
  Icon(
      imageVector = Icons.Rounded.Favorite,
      contentDescription = stringResource(R.string.cd_favorite_button)
  )
  ```
* **Minimum Touch Target**: Interactive components (buttons, chips, icons) must satisfy minimum
  touch target bounds of **at least 48dp x 48dp** (or use
  `Modifier.minimumInteractiveComponentSize()`).

---

### C. Zero Raw Emojis / ASCII Symbols in Production UI

* **Rule**: Raw unicode emojis (e.g. 🎉, 🔥, 📅, 🏷️, 👥) and ASCII symbols (e.g. ★, ✓, →) must NEVER
  be hardcoded into UI composables, text labels, or `res/values/strings.xml`.
* **Rationale**: Raw emojis render inconsistently across Android OEMs (Samsung, Google, Xiaomi) and
  OS versions, clash with Material 3 typography and dynamic contrast, lack theme color reactivity
  (`LocalContentColor`), and harm accessibility screen readers.
* **Standard**: Always use official semantic vector icons from Material Icons (`Icons.Rounded.*`)
  or Compose Canvas/Vector assets for visual cues:
  ```kotlin
  // ❌ FORBIDDEN
  Text(text = "🔥 12-Day Streak")
  Text(text = "Rating: 8.7 ★")
  Text(text = "✓ Synced")

  // ✅ CORRECT
  Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
          imageVector = Icons.Rounded.LocalFireDepartment,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error
      )
      Text(text = streakDaysText)
  }
  ```

---

## 4. Code Hygiene & Linting Standards

### A. Import Hygiene (Zero Wildcards & Zero Inline Classes)

* **No Wildcard Imports**: Never use `import foo.bar.*`.
* **No Inline Fully Qualified Names**:
  ```kotlin
  // ❌ FORBIDDEN
  val shape = androidx.compose.foundation.shape.CircleShape
  val alignment = androidx.compose.ui.Alignment.Center

  // ✅ CORRECT
  import androidx.compose.foundation.shape.CircleShape
  import androidx.compose.ui.Alignment

  val shape = CircleShape
  val alignment = Alignment.Center
  ```
* **Zero Dead Imports**: Unused imports must be stripped before committing.

### B. Named Arguments Standard

* **Strict Rule**: Wherever possible, always use named arguments when invoking composables, domain
  use-cases,
  repository methods, data class constructors, and functions (especially those with more than 1
  argument,
  or with boolean/numeric/nullable parameters).
* **Rationale**: Named arguments make call sites self-documenting, eliminate parameter transposition
  bugs
  (such as accidentally swapping flags, dimensions, or IDs), and guarantee resilience against
  signature changes.
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN / DISCOURAGED
  PlanOptionCard(product, true, false, { onSelect() })
  Modifier.padding(16.dp, 8.dp)

  // ✅ CORRECT
  PlanOptionCard(
      product = product,
      isSelected = true,
      isBestValue = false,
      onClick = { onSelect() }
  )
  Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
  ```

### C. Parameter Encapsulation (`*Args` Standard)

* **Rule**: When function signatures, navigation callbacks, or lambdas require large parameter
  lists (typically 3 or more related parameters), encapsulate them into a strongly-typed data
  class (e.g. `*Args` pattern).
* **Rationale**: Prevents unwieldy callback types (such as
  `((mediaType, id, title, poster, backdrop) -> Unit)`), eliminates positional parameter
  transposition errors, improves binary and API compatibility when adding optional parameters, and
  simplifies call site readability.
* **Standard**:
  ```kotlin
  // ❌ DISCOURAGED: Unwieldy callback signatures
  openDiscussions: ((mediaType: MediaType, id: Int, title: String, posterImageUrl: String?, backdropImageUrl: String?) -> Unit)? = null

  // ✅ CORRECT: Encapsulate into a dedicated Args data class
  data class DiscussionNavArgs(
      val mediaType: MediaType,
      val mediaId: Int,
      val title: String,
      val posterImageUrl: String? = null,
      val backdropImageUrl: String? = null,
      val seasonNumber: Int? = null,
      val episodeNumber: Int? = null
  )

### D. Descriptive Variable Naming (Zero Single-Character or Cryptic Variables)

* **Strict Prohibition**: Single-letter and cryptic abbreviations (e.g. `g: Graphics2D`, `x`, `y`, `w`, `h`, `i`, `c`, `fw`, `cx`, `cy`) are strictly forbidden across production code, rendering engines, generators, math calculations, and tests.
* **Mandatory Standard**: Always use expressive, self-describing identifiers that make the logic instantly understandable without reverse-engineering:
  ```kotlin
  // ❌ FORBIDDEN
  fun render(g: Graphics2D, x: Int, y: Int, w: Int, h: Int) {
      for (i in 0..10) { ... }
  }

  // ✅ CORRECT
  fun render(
      graphics: Graphics2D,
      originX: Int,
      originY: Int,
      width: Int,
      height: Int
  ) {
      for (layerIndex in 0..10) { ... }
  }
  ```
* **Common Replacements**:
  - `g` / `g2d` $\rightarrow$ `graphics`
  - `x` / `y` $\rightarrow$ `originX`, `originY`, `offsetX`, `offsetY`, `startX`, `startY`
  - `w` / `h` $\rightarrow$ `width`, `height`, `contentWidth`, `contentHeight`
  - `i` / `idx` $\rightarrow$ `index`, `layerIndex`, `itemIndex`
  - `c` $\rightarrow$ `char`, `color`, `count`

### E. Automated Code Reformatting (`Cmd + Option + L` / `format.sh`)

* **Rule**: All Kotlin, Java, and XML source files must be reformatted according to the official
  Android Studio style guide before committing.
* **Automated Enforcement**:
  - The `.githooks/pre-commit` hook automatically detects staged code files and reformats them using
    Android Studio's native CLI formatter (`/Applications/Android Studio.app/Contents/bin/format.sh`).
  - Developers and AI agents can format on-demand at any time using:
    ```bash
    # Reformat all staged code files (Cmd + Option + L equivalent)
    ./scripts/format-code.sh staged

    # Reformat all modified files in the working directory
    ./scripts/format-code.sh all

    # Reformat a specific file or directory
    ./scripts/format-code.sh path/to/file.kt
    ```

### F. Strongly Typed Data Classes Over `Pair` / `Triple` / Nested Generic Maps

* **Strict Prohibition**: Never expose `Pair<A, B>`, `Triple<A, B, C>`, or nested generic maps
  (e.g. `Map<Pair<Int, MediaType>, String>`, `Flow<Map<Pair<Int, String>, String>>`) in public APIs,
  repository interfaces, domain contracts, `Flow`/`StateFlow` properties, or helper signatures.
* **Why**: Tuple types erase field semantics (`.first` / `.second` give zero context), make future
  extensions breaking, and hurt readability for open-source contributors.
* **Mandatory Standard**: Define focused, self-documenting data classes (`*Key`, `*Entry`,
  `*Overrides`, `*Summary`) with expressive property names and helper methods where appropriate:
  ```kotlin
  // ❌ FORBIDDEN: Cryptic tuple key and nested generic return type
  interface CustomPosterRepository {
      fun observeAllCustomPosters(): Flow<Map<Pair<Int, MediaType>, String>>
  }

  // ✅ CORRECT: Explicit, self-documenting domain data classes
  data class CustomPosterKey(
      val mediaId: Int,
      val mediaType: MediaType
  )

  data class CustomPosterOverrides(
      val postersByKey: Map<CustomPosterKey, String> = emptyMap()
  ) {
      fun resolvePosterUrl(
          mediaId: Int,
          mediaType: MediaType,
          fallbackPosterUrl: String
      ): String {
          val overrideUrl = postersByKey[CustomPosterKey(mediaId = mediaId, mediaType = mediaType)]
          return overrideUrl?.takeIf { url -> url.isNotBlank() } ?: fallbackPosterUrl
      }
  }

  interface CustomPosterRepository {
      fun observeAllCustomPosters(): Flow<CustomPosterOverrides>
  }
  ```

### G. Class Member Ordering (Properties Before Functions)

* **Rule**: Keep class declarations predictable and scannable across every layer (`ViewModel`,
  `Repository`, `UseCase`, `BackupContributor`, etc.) by declaring **all properties/variables at
  the top of the class before any methods**:
  1. Nested types / `@AssistedFactory` interfaces
  2. Properties & state declarations (`val`, `var`, `private val _state` paired with exposed
     `val state`, and derived `Flow` / `StateFlow` properties)
  3. `init { ... }` block
  4. Public & `override` methods
  5. `private` helper methods & mappers
  6. `companion object` (at the bottom of the class)
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN: Properties scattered between methods
  class LibraryRepositoryImpl(...) : LibraryRepository {
      override fun isFavoriteFlow(mediaId: Int): Flow<Boolean> = ...

      private val customPosterOverridesFlow: Flow<CustomPosterOverrides> = ...

      override fun getAllFavorites(): Flow<List<SavedMediaItem>> = ...
  }

  // ✅ CORRECT: All properties declared at the top before methods
  class LibraryRepositoryImpl(...) : LibraryRepository {
      private val customPosterOverridesFlow: Flow<CustomPosterOverrides> = ...

      override fun isFavoriteFlow(mediaId: Int): Flow<Boolean> = ...

      override fun getAllFavorites(): Flow<List<SavedMediaItem>> = ...
  }
  ```

---

## 5. Jetpack Compose Performance & Stability Guidelines

> 🔗 **Authoritative Reference**: For deep architectural details on Compose compiler metrics, phased state reads, and skippable recomposition, refer to the [Jetpack Compose Performance & Stability Guide](COMPOSE_PERFORMANCE_AND_STABILITY_GUIDE.md).

### A. Compiler Stability & `@Immutable` UI State Models

* **Rule**: All UI state data classes, domain view models passed to composables, and state wrappers
  MUST be annotated with `@Immutable` (or `@Stable` for observable state holders).
* **The `List<T>` Unstable Trap**: In Kotlin, standard collection interfaces (`List<T>`, `Set<T>`,
  `Map<T>`) are treated as **unstable** by the Compose compiler by default because they could be
  mutable `ArrayList` instances under the hood. Any composable receiving an unannotated UI state with
  a `List<T>` **cannot skip recomposition**, dropping frames during list updates.
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN: Unannotated data class with List<T> forces recomposition on every parent tick
  data class MovieDetailsUiState(
      val movie: Movie? = null,
      val cast: List<CastMember> = emptyList(),
      val isLoading: Boolean = false
  )

  // ✅ CORRECT: @Immutable guarantees compiler stability and skippable recomposition
  import androidx.compose.runtime.Immutable

  @Immutable
  data class MovieDetailsUiState(
      val movie: Movie? = null,
      val cast: List<CastMember> = emptyList(),
      val isLoading: Boolean = false
  )
  ```

### B. Stable Keys & Content Types in Lazy Layouts

* **Rule**: Every `items(...)` block in `LazyColumn`, `LazyRow`, or `LazyVerticalGrid` must supply
  an explicit `key` and `contentType`:
  ```kotlin
  LazyColumn {
      items(
          items = movies,
          key = { it.id },
          contentType = { "movie_card" }
      ) { movie ->
          MovieCard(movie = movie)
      }
  }
  ```

### C. Modifier Convention & Parameter Ordering

* **Rule**: In reusable composables, `modifier: Modifier = Modifier` must be the **first optional
  parameter**:
  ```kotlin
  @Composable
  fun MoviePosterCard(
      movie: MoviePreview,
      onMovieClick: (MoviePreview) -> Unit,
      modifier: Modifier = Modifier,
      enableAnimation: Boolean = true
  ) { ... }
  ```

### D. Image Memory Optimization (Coil)

* **Rule**: Always downsample images to the target container size to avoid loading full-resolution
  4K bitmaps into RAM:
  ```kotlin
  SubcomposeAsyncImage(
      model = ImageRequest.Builder(LocalContext.current)
          .data(posterUrl)
          .size(width = 300, height = 450) // Downsample to viewport size
          .crossfade(true)
          .build(),
      contentDescription = movie.title
  )
  ```

### E. Separation of Concerns: Zero Calculations in UI / Composables (Dumb UI Principle)

* **Strict Invariant**: Composables and UI-layer functions must **never** perform data
  transformations, business logic, date arithmetic, string slicing (`.take(...)`), regex parsing,
  mathematical operations, list filtering (`.filter`), or list sorting (`.sortedBy`, `.sortedWith`).
* **Rule**: All state displayed in the UI must be pre-calculated, formatted, sorted, filtered, and
  exposed by upper layers (Domain UseCases, Data Mappers, or ViewModels) using background
  dispatchers (e.g. `Dispatchers.Default`).
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN IN COMPOSABLES
  val year = item.releaseDate.take(4)
  val parsedDate = SimpleDateFormat(...).parse(...)
  val formattedRating = "${(item.voteAvg * 10).toInt()}%"
  val sortedComments = remember(comments, filter) {
      comments.filter { !it.isSpoiler }.sortedByDescending { it.createdAt }
  }

  // ✅ CORRECT
  // Formatted in Mapper / ViewModel / Domain Model:
  Text(text = item.displayYear)
  Text(text = item.displayRating)

  // Handled in ViewModel / UseCase on Dispatchers.Default:
  val uiComments: StateFlow<List<CommentUiModel>> = combine(commentsFlow, filterFlow) { comments, filter ->
      filterAndSortCommentsUseCase(comments, filter).map { it.toUiModel(...) }
  }.flowOn(Dispatchers.Default).stateIn(...)
  ```

### F. ViewModel Scoping: Zero ViewModel Propagation Below Screen/Content Layer

* **Strict Invariant**: `ViewModel` instances must **never** be passed as parameters to composables
  below the `*Screen` or its immediate `*Content` layer. All child composables must receive
  pre-collected state values and lambda callbacks — not the ViewModel itself.
* **Why**:
    - **Testability**: Composables receiving raw state and lambdas are trivially previewable and
      testable without ViewModel mocking.
    - **Reusability**: Components become decoupled from specific ViewModel types, enabling reuse
      across features.
    - **Principle of Least Privilege**: Child composables should only know about the data they
      render and the actions they can trigger — not the entire ViewModel surface.
* **Standard**:
  ```kotlin
  // ❌ FORBIDDEN — ViewModel leaked into child composable
  @Composable
  fun DetailsOverlays(viewModel: DetailsViewModel) {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      ChildComponent(state = state, onClick = viewModel::onAction)
  }

  // ✅ CORRECT — Screen collects state and passes primitives/lambdas
  @Composable
  fun DetailsScreen(viewModel: DetailsViewModel = hiltViewModel()) {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      DetailsOverlays(
          uiState = state,
          onAction = viewModel::onAction
      )
  }

  @Composable
  fun DetailsOverlays(uiState: DetailsUiState, onAction: () -> Unit) {
      ChildComponent(state = uiState, onClick = onAction)
  }
  ```

### G. Lambda Parameter Encapsulation (`*Args` Data Classes)

* **Rule**: Kotlin lambdas **do not support named arguments** at call sites. Whenever a callback or
  lambda parameter accepts more than 1 argument (or has an expanding parameter set), wrap the
  parameters into a dedicated `*Args` data class (e.g. `PostCommentArgs`, `EditCommentArgs`,
  `ReportCommentArgs`).
* **Why**:
    - **Zero Transposition Bugs**: Positional lambdas allow callers to accidentally swap same-typed
      arguments without compiler warnings.
    - **Refactor Resilient**: Adding or modifying arguments does not break callback signatures across trees.
    - **Idiomatic Method References**: Enables clean method references (e.g., `onClick = viewModel::onAction`).

### H. Phased State Reads & `derivedStateOf`

* **Rule**: Defer reading rapidly changing state (scroll offsets, animated values) to Layout or Draw
  phases using lambda modifiers (`Modifier.offset { ... }` or `Modifier.graphicsLayer { ... }`) to
  prevent re-triggering the Composition phase at 60/120 FPS.
* **Rule**: Wrap calculations that filter high-frequency updates into boolean/threshold state with
  `derivedStateOf`:
  ```kotlin
  val showBackToTop by remember {
      derivedStateOf { listState.firstVisibleItemIndex > 0 }
  }
### I. Memory Performance & Leak Prevention

* **Coil Viewport Downsampling**: Never load raw 4K posters or backdrops directly into RAM. Always
  constrain image dimensions to viewport bounds (`.size(width, height)`).
* **Zero Context Leaks**:
    - Never pass an `Activity` context into long-lived singletons, companion objects, or coroutine
      scopes. Use `@ApplicationContext` exclusively for singleton lifecycle bindings.
    - ViewModels must never store references to `Context`, `View`, or `Activity`.
* **Zero Object Allocations in Hot Paths**:
    - Never allocate new objects (e.g. `Paint()`, `Path()`, `Regex()`) inside `DrawScope` (e.g.
      `Modifier.drawBehind { ... }` or `Canvas { ... }`) or within fast-scrolling list loops. Allocate
      once using `remember` or at the class level.
* **Large Dataset Virtualization**:
    - Use Android Paging 3 (`core-paging`, `core-ui-paging`) for infinite scrolling feeds instead of
      loading thousands of items into a single in-memory `List<T>`.

### J. CPU & Coroutine Dispatcher Governance

* **Strict Thread Offloading**:
    - **`Dispatchers.Main`**: Strictly reserved for UI rendering and light state orchestration.
      **Zero disk I/O, network calls, or heavy loops on Main.**
    - **`Dispatchers.IO`**: Mandatory for all Room SQLite database queries, DataStore operations,
      file reads/writes, and network calls.
    - **`Dispatchers.Default`**: Mandatory for all CPU-bound computations (JSON serialization/deserialization,
      image cryptographic hashing, list sorting/filtering across large datasets).
* **Flow Resource Optimization (`WhileSubscribed(5000)`)**:
    - In ViewModels, convert cold repository flows to state flows using
      `.stateIn(scope, SharingStarted.WhileSubscribed(5000), initialValue)`. The 5-second stop timeout
      cancels upstream database/network observers when the app enters the background or between screen
      transitions, saving substantial CPU cycles.
* **Debouncing High-Frequency Inputs**:
    - Debounce user-driven search queries and text inputs (`.debounce(300)`) before triggering
      downstream network or database lookups.

### J. Battery Performance & Background Work Governance

* **Jetpack WorkManager for Deferrable Background Work**:
    - All background synchronization (Airing Notifications sync, Trakt sync, Cloud Backup) MUST use
      Android Jetpack `WorkManager`. Never launch unbounded background services or raw coroutine loops.
    - Always attach battery and network constraints (`Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true)`).
* **Radio Optimization via HTTP Caching**:
    - Configure OkHttp disk cache with `Cache-Control: max-age=...` headers to serve cached responses
      without waking up the device's cellular/Wi-Fi radio.
* **Exponential Backoff on Rate Limits**:
    - Rate limit interceptors must implement exponential backoff on HTTP 429 to avoid CPU spin and
      battery drain during transient server throttles.

---

## 6. Modular Architecture & Platform Decoupling Standards

### A. Feature-Agnostic Core Modules (Zero Domain Bloat)

* **Rule**: Infrastructure and platform modules (`core-*`) must remain strictly feature-agnostic.
  They must **never** reference domain entities, feature models, or feature-specific enum/string
  keys.
* **Standard**:
    - `core-backup` must not define individual feature counts (`favoritesCount`, `challengesCount`,
      etc.) in its primary constructors or drive clients. It uses generic
      `featureCounts: Map<String, Int>`.
    - `core-notifications`, `core-storage`, `core-analytics`, and `core-networking` must never
      import from `shared-domain`, `shared-data`, or `feature-*`.

### B. Contributor Plugin Pattern for Cross-Cutting Platform Services

* **Rule**: Services orchestrating cross-cutting application capabilities (such as Cloud Backup &
  Restore, Push Notification Dispatchers, Analytics Dispatchers) must **never** become monolithic "
  god classes" that directly inject every DAO or repository in the app.
* **Standard**:
    - Platform services define a pluggable Contributor interface (e.g., `BackupContributor`) in
      `core-*`.
    - Domain features in `shared-data` or `feature-*` provide their own isolated contributor
      implementations and bind them via Dagger Multibindings (`@IntoSet` / `@Multibinds`).
    - The orchestrator injects `Set<@JvmSuppressWildcards BackupContributor>`, allowing new features
      to be added with zero changes to existing repository or orchestrator classes.
    - Snapshot serialization must support isolated feature payloads (`"features": { ... }`) while
      maintaining backward compatibility for legacy snapshots via `fullSnapshot: JsonObject`.

### C. Module Taxonomy & Responsibility Boundaries

* **Strict Invariant**: Every module in the project belongs to a well-defined tier in the
  architectural hierarchy. Refer to the comprehensive [Modular Architecture & Capability Taxonomy Guide](MODULAR_ARCHITECTURE_AND_CAPABILITY_TAXONOMY.md) for the capability decision tree:
    1. **`core-*` (Platform Infrastructure Tier)**:
        - Pure platform-level, infrastructure-only, and **100% feature-agnostic**.
        - Examples: `core-networking`, `core-storage`, `core-billing`, `core-backup`,
          `core-navigation`, `core-ads`, `core-analytics`, `core-notifications`.
        - Rule: Must NEVER know about feature concepts, feature models, or feature pass enums.
    2. **`shared-*` (Specialized Application Capability & Domain Tier)**:
        - Contains **app-wide ambient capabilities, engines, and domain models** shared across features.
        - Examples:
          - `shared-domain`: Pure Kotlin entities (`Movie`, `TvShow`) and repository interfaces.
          - `shared-ui`: Pure, stateless presentation widgets (`MediaCard`, `Carousel`, design tokens).
          - `shared-ads`: Full-stack ads engine (Banners, Native ads, `RewardManager`, and unified `ShowTimeFeatureGate`).
          - `shared-analytics`: Domain event keys, error trackers, and telemetry conventions.
        - Rule: **MUST NOT BE POLLUTED**. Never dump full feature data layers, Firestore
          repositories, DAOs, or domain business rules into `shared-*`. Specialized capabilities
          (like Ads and Analytics) must be isolated in dedicated modules (`shared-ads`, `shared-analytics`)
          so `shared-ui` and `shared-domain` stay 100% clean.
    3. **`common-ui` (Stateful Plug-and-Play UI Tier)**:
        - Contains **stateful, plug-and-play UI components** that can be injected and rendered
          anywhere across the app.
        - Examples: `LanguageSelectionBottomSheet`, `ThemeSelectionBottomSheet`,
          `RegionSelectionBottomSheet`, `AppInfoBottomSheet`, `ProPaywallBottomSheet`.
        - Rule: Self-contained interactive UI blocks with their own internal state/viewmodel
          coordination.
    4. **`feature-*` (Vertical Feature Slice Tier)**:
        - Self-contained feature slices owning their own presentation, domain, and data layers (e.g.
          `feature-movie`, `feature-tv`, `feature-library`, `feature-community`, `feature-match`,
          `feature-account`, `feature-auth`, `feature-search`, `feature-person`, `feature-payment`,
          `feature-filter`).
        - Rule: **Zero cross-feature implementation dependencies**. `feature-A` must NEVER depend on
          `feature-B`. Cross-feature navigation is achieved exclusively through
          `feature-*-navigation` contracts.
    5. **`feature-*-navigation` (Navigation Contract Tier)**:
        - Pure, lightweight API contracts exposing only `NavKey` and destination arguments so
          feature modules never depend directly on each other.
        - Rule: Must contain ONLY `NavKey` data classes and serialization for destinations on the
          Compose navigation backstack. No screens, ViewModels, repositories, or business logic.

### D. Strict Dependency Inversion (Zero UI-to-Data Coupling)

* **Rule**: Presentation and UI modules (`shared-ui`, `common-ui`, `feature-*-ui`) must **NEVER
  declare dependencies on `shared-data` or any data module**.
* **Standard**:
    - UI depends strictly on Domain (`shared-domain`) and Navigation contracts (
      `feature-*-navigation`).
    - Data implements Domain interfaces (Dependency Inversion: `Presentation -> Domain <- Data`).
    - Direct UI-to-Data dependencies pull database, SQLite, and network runtimes transitively into
      the UI classpath, corrupting incremental build cache and destroying architectural boundaries.

---

### E. Feature UI Modularity, File Line Caps & `component/` Subpackage

* **Strict File Size Hard Cap**: No source file should exceed **~300–400 lines of code**. Monolithic
  "god-composables" and 1000+ line files are strictly forbidden in code review.
* **Component Subpackage Convention**:
    - Screen and sheet composables (`*Screen.kt`, `*BottomSheet.kt`) must remain clean, declarative,
      high-level orchestrators (~150–250 lines).
    - Single-responsibility UI parts (dialogs, custom cards, action bars, selector carousels/chips,
      empty/error state layouts, header banners) MUST be extracted into dedicated component files
      inside a `component/` subpackage (e.g. `feature-library/.../ui/share/component/`).
* **Reuse Discovery Protocol (Search Before Authoring)**:
    - Before authoring any new custom button, card, bottom sheet, or dialog, developers and AI
      agents **MUST search `shared-ui` and `common-ui` first**.
    - If a matching reusable component exists (e.g., `UniversalMediaCard`, `ShowTimeBottomSheet`),
      use it directly.
    - If authoring a new component with cross-feature reusability, evaluate placement against the
      [Modular Architecture Taxonomy](MODULAR_ARCHITECTURE_AND_CAPABILITY_TAXONOMY.md).

---

### F. Lean ViewModels, UseCases & Repositories (SRP & Subpackaging)

To ensure business logic layers remain maintainable, testable, and unbloated:

1. **Lean ViewModels (Target: ~200–300 lines)**:
    - **Separate State & Events**: UI State (`*UiState.kt`) and UI Events/Actions (`*UiAction.kt`)
      must reside in dedicated files, not buried at the bottom of the ViewModel.
    - **Logic Offloading**: Offload complex filtering, sorting, or data transformation engines into
      dedicated helper/processor classes in a `processor/` or `mapper/` subpackage (e.g.,
      `FilterExtractionEngine.kt`, `ReceiptMappers.kt`).
    - The ViewModel acts purely as an orchestrator: collects domain use-cases, manages coroutine
      scopes, and combines reactive flows into a single `@Immutable` `StateFlow<UiState>`.
2. **Single-Responsibility UseCases**:
    - One UseCase = **One business action**.
    - Expose a single `operator fun invoke(...)`.
    - Pure Kotlin only: zero Android UI framework imports.
3. **Decoupled Repositories**:
    - Repository interfaces reside in `:shared-domain`.
    - Implementations in `:shared-data` strictly delegate persistence to Room DAOs, DataStore, and
      network clients. Repositories must never contain UI formatting or business calculation logic.

---

## 7. Open-Source Security, Secrets & Privacy Standards

ShowTime is a public, open-source repository on GitHub. The security architecture must ensure that
forks, public clones, and third parties cannot compromise credentials, abuse API quotas, or inject
malicious intents.

```mermaid
graph TD
    subgraph Git Security
        A[Public Git Source] -->|Protected by .gitignore| B[core.properties / local.properties]
        A -->|Zero Hardcoded Keys| C[BYOK Pattern: core.properties.example]
        A -->|Pre-Commit Secret Scanner| D[Automated Regex Gate]
    end

    subgraph Runtime Security
        E[User OAuth Tokens] -->|AES-256 GCM| F[EncryptedDataStore]
        G[Outbound Links] -->|Sanitized Scheme & Host| H[Safe Browser Intent]
        I[Android Components] -->|android:exported=false| J[Protected Activities & Services]
        K[Google Cloud APIs] -->|SHA-1 Fingerprint Locked| L[com.ssverma.showtime]
    end
```

1. **Zero Hardcoded Secrets in Source Code & BYOK (Bring Your Own Key)**:
    - API keys, OAuth client secrets, and dynamic partner tags must never be committed to Git.
    - Inject secrets via `core.properties` (gitignored). Provide a sanitized `core.properties.example`
      template so open-source contributors can build the app with their own keys.
    - Debug builds must provide mock fallbacks and in-app developer settings to test without live keys.
2. **Google Cloud SHA-1 Fingerprint Restriction**:
    - Public client identifiers (like `google-services.json`) are committed publicly.
    - All Google APIs (AdMob, Google Sign-In, Firebase) are strictly locked to ShowTime’s **Release
      SHA-1 certificate fingerprint** and package name (`com.ssverma.showtime`). Unauthorized forks
      cannot abuse backend quotas.
3. **Device Code OAuth Flow (Zero Client Secrets)**:
    - Third-party integrations (like Trakt.tv) use the **Device Code Flow** (`trakt.tv/activate`)
      which requires only a public `client_id`. Client secrets are never embedded in the APK.
4. **Encrypted Storage for Auth & Tokens**:
    - Store OAuth access/refresh tokens using `EncryptedDataStore` backed by Android Keystore.
5. **Android Component Export & Intent Protection**:
    - All Activities, Services, and BroadcastReceivers must explicitly declare
      `android:exported="false"` unless they are designated entry points (launcher activity or
      verified App Links).
    - Validate and sanitize all outbound URLs before launching `ACTION_VIEW` intents.

---

## 8. Zero Hardcoded Data for Production Builds & End Users

* **Strict Invariant**: No synthetic, mock, or hardcoded dummy data may ever be served to end-users
  or included in production code paths.
* **Core Principles**:
    1. **Real-Data Exclusivity**: Production and release builds must exclusively fetch, display, and
       persist authentic live data from TMDB APIs, Trakt.tv sync, and local Room user databases.
    2. **Debug Sandbox Quarantine**: All mock data generators, synthetic lists, fake network delays,
       and sandbox testing utilities must reside exclusively in debug tooling (e.g.
       `DebugConfigManager`, developer settings panel) and be strictly disabled by default.
    3. **Zero Fallback Stubs in Release UI**: Composables and ViewModels must never hardcode sample
       titles, fake season numbers, dummy episode lists, or mock images as fallbacks in user-facing
       flows. Use proper loading skeletons, empty state illustrations, or error states instead.
    4. **Clean Reset & Sync Guarantee**: Local database wiping tools (e.g. in Dev Sandbox) must
       perform complete, synchronized resets across all tables (`show_watch_progress`,
       `episode_watch_history`, `library_item`, etc.) without leaving orphaned mock entries.
    5. **Build Variant Quarantine (`src/debug` vs `src/release`)**: When external vendor services
       (such as Google Play Billing, payment gateways, or ad providers) require fallback catalogs or
       simulated completion logic for offline local emulator testing, all synthetic mock catalogs
       and simulated purchase handlers MUST reside exclusively in the `src/debug` source set behind
       a variant-isolated provider interface (e.g. `BillingSandboxProvider`). The `src/release`
       implementation MUST be a no-op returning `emptyList()` / null, guaranteeing that synthetic
       prices, mock tokens, and fake purchases physically do not exist in the production compilation unit
       or release DEX.

---

## 9. Pre-Commit / Post-Change Verification Checklist

Before pushing any commit or opening a PR, run through this validation gate:

```bash
# 1. Run Unit Tests across all modules
./gradlew testDebugUnitTest

# 2. Verify Kotlin Compilation across all modules
./gradlew compileDebugKotlin

# 3. Verify Android Lint and static analysis
./gradlew lintDebug

# 4. Assemble and build the full debug APK
./gradlew :app:assembleDebug

# 5. Run the automated pre-commit quality gate (auto-reformat + code quality checklist)
git add -A && ./.githooks/pre-commit

# 6. (If firestore.rules modified) Validate Firestore security rules compilation
npx firebase-tools deploy --only firestore:rules --dry-run
```

> **Note**: The `.githooks/pre-commit` hook automatically runs on every `git commit`. It performs:
> 1. **Auto-reformatting** of staged files (Android Studio Cmd+Option+L equivalent).
> 2. **Code Quality Checklist** validation (zero wildcard imports, zero inline FQCNs, zero hardcoded
     hex colors outside `*Color.kt`, zero debug logs).

### Manual Review Checklist:

- [ ] **Firestore Security Rules**: If changes touch `firestore.rules`, were they tested with
  `npx firebase-tools deploy --only firestore:rules --dry-run` before release, and are dev and prod
  collections strictly isolated?

- [ ] **Architecture Boundaries & Module Taxonomy**:
    - Does every new or refactored capability comply with the [Modular Architecture & Capability Taxonomy Guide](MODULAR_ARCHITECTURE_AND_CAPABILITY_TAXONOMY.md)?
    - Are `core-*` modules 100% feature-agnostic and free of domain concepts or feature pass enums?
    - Does any UI module (`shared-ui`, `common-ui`, `feature-*-ui`) declare a dependency on
      `shared-data`? (Strictly forbidden: UI must never depend on Data).
    - Does any component in `common-ui` satisfy the **4-Gate Admission Test**, remaining free of
      `shared-data`, `feature-*`, and direct ad SDK dependencies?
    - Are `shared-*` modules specialized, thin, and unpolluted by feature-specific DAOs, repositories,
      or Firestore implementations?
    - Are all ads, rewarded ad prompts, and quota dialogs/sheets unified under `ShowTimeFeatureGate` in
      `shared-ads` rather than scattering ad loading or duplicate dialog composables across feature modules?
    - Are there zero cross-feature implementation dependencies (`feature-A` → `feature-B`)?
      Cross-feature wiring must go through `feature-*-navigation` contracts only.
    - Do `feature-*-navigation` modules contain ONLY `NavKey` data classes for backstack routing with
      zero screens, ViewModels, or business logic?
- [ ] **Feature-Agnostic Core Modules & Contributor Plugin Pattern**: Are `core-*` and `shared-*`
  modules completely free of feature-specific domain bloat? Do platform services (backup,
  notifications, analytics) use decoupled Dagger multibinding contributors (`@IntoSet`) rather than
  injecting domain DAOs/repositories into a god-class?
- [ ] **Compiler Stability & Skippable Recomposition**: Are all UI state data classes and models
  annotated with `@Immutable` (referencing the [Compose Performance & Stability Guide](COMPOSE_PERFORMANCE_AND_STABILITY_GUIDE.md))?
  Are rapidly changing states deferred to layout/draw phases with lambda modifiers?
- [ ] **File Size Hard Cap (~300–400 Lines Max)**: Are all source files under ~300–400 lines of code with
  zero 1000+ line monoliths? Are complex screen/sheet components extracted into a dedicated `component/` subpackage?
- [ ] **Reuse Discovery Protocol**: Did you search `shared-ui` and `common-ui` first before authoring
  new custom UI components?
- [ ] **Lean ViewModels & Single-Responsibility UseCases**: Are ViewModels kept lean (~200–300 lines) with
  `*UiState.kt` in separate files, and complex logic offloaded into `processor/` or `mapper/` subpackages?
  Do UseCases have a single `operator fun invoke(...)` with zero Android framework imports?
- [ ] **ViewModel Scoping**: Are ViewModel instances confined to `*Screen` or the first `*Content`
  composable layer? Are child composables receiving only pre-collected state values and lambda
  callbacks — never the ViewModel itself?
- [ ] **Open-Source Security & Android Component Protection**: Are secrets quarantined to gitignored
  `core.properties` with a sanitized `core.properties.example` template? Are all non-launcher Android
  components set to `android:exported="false"`?
- [ ] **Zero UI Calculations**: Are all dates, strings, numbers, and business logic pre-calculated
  in upper layers (Domain/ViewModel/Mapper) with zero parsing, regex, or slicing in Composables?
- [ ] **Dumb UI & Passive Presentation**: Are all list filterings, sortings, and domain-to-UI data
  mappings performed in the ViewModel/Domain layer on background dispatchers (e.g.
  `Dispatchers.Default`) rather than via `remember { ... }` in composables?
- [ ] **Memory & Context Leak Prevention**: Are remote images downsampled with Coil (`.size(...)`)?
  Are context references restricted to `@ApplicationContext` with zero Activity references in ViewModels?
- [ ] **CPU, Battery & Threading Governance**: Are all database/disk/network calls on `Dispatchers.IO` and
  heavy computations on `Dispatchers.Default`? Are background sync tasks managed via Jetpack `WorkManager`
  with battery/network constraints? Are ViewModels using `SharingStarted.WhileSubscribed(5000)`?
- [ ] **Automated Code Reformatting**: Were all modified code files reformatted using Android Studio's
  formatter via `./scripts/format-code.sh staged` or the pre-commit hook?
- [ ] **No Hardcoded Data**: Are all mock data, stubs, and sandbox tools strictly quarantined to
  debug-only modes with zero mock data leakage to production/end users?
- [ ] **Strings**: Are all new user-facing texts extracted to `strings.xml`?
- [ ] **Colors & Spacing**: Are there zero hardcoded `Color(0x...)` or raw un-tokenized `dp` values?
- [ ] **Imports**: Are there zero wildcard imports (`*`) and zero unused imports?
- [ ] **Lazy Lists**: Do all Lazy lists have explicit `key = { ... }` and `contentType = { ... }` defined?
- [ ] **Named Arguments**: Are named arguments used wherever possible across composable calls,
  function invocations, and constructor instantiations to maximize readability and eliminate
  parameter transposition bugs?
- [ ] **Parameter Encapsulation (`*Args`)**: Are callback and lambda signatures with more than 1
  parameter encapsulated into dedicated `*Args` data classes (e.g. `PostCommentArgs`,
  `EditCommentArgs`, `ReportCommentArgs`) to prevent transposition bugs since Kotlin lambdas lack named arguments?
- [ ] **Typed Data Classes (No `Pair`/`Triple` APIs)**: Are public/repository/domain return types
  and `Flow`/`StateFlow` signatures free of `Pair`, `Triple`, and nested generic maps (using
  explicit data classes like `CustomPosterKey` / `CustomPosterOverrides` instead)?
- [ ] **Class Member Ordering**: Are all class properties/variables (`val`, `var`, backing
  `MutableStateFlow`, exposed `StateFlow`/`Flow`) declared at the top of the class before `init`
  and all methods?
- [ ] **Secrets**: Did any sensitive key or token leak into the commit diff?
- [ ] **Device Test**: Did the APK install and run smoothly without UI jank or crash on device?
