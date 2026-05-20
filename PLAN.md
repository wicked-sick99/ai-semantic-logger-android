# AI Semantic Log — Architecture Plan

---

## 0. Confirmed Decisions

| Decision                | Choice                                                                    |
|-------------------------|---------------------------------------------------------------------------|
| Fetch strategy          | Single GET — all 5,000 entries in one response                            |
| Severity filter         | Multi-select (empty set = "show all")                                     |
| Tag filter              | Multi-select (empty set = "show all")                                     |
| `isAiGenerated` toggle  | Tri-state: ALL / AI_ONLY / NON_AI                                         |
| Donut ring distribution | Reflects currently filtered/searched result set                           |
| Default sort            | Newest-first (by `timestamp` descending)                                  |
| Refresh                 | Pull-to-refresh supported (re-fetches from API, replaces in-memory state) |

---

## 1. Repo & Gradle Layout

```
root/
├── settings.gradle.kts
├── gradle/libs.versions.toml          ← version catalog
├── build.gradle.kts                   ← root conventions
├── app/
│   └── src/main/
│       ├── AppModule.kt               ← Hilt bindings (ties impl → interface)
│       ├── AiSemanticLogApp.kt        ← @HiltAndroidApp
│       └── MainActivity.kt            ← @AndroidEntryPoint, setContent
├── core/
│   ├── domain/                        ← pure Kotlin, zero Android deps
│   └── network/                       ← Retrofit + OkHttp + Hilt module
└── feature/
    └── logs/                          ← repo impl, ViewModel, all Compose UI
```

### Module dependency graph

```
:app  ──────────────────────────────────────────────────────────────┐
  └── :feature:logs ──────────────────────────────────────────────┐ │
        └── :core:network ──────────────────────────────────────┐ │ │
              └── :core:domain ◄──────────────────────────────┘ │ │
                                 ◄──────────────────────────────┘ │
                                 ◄──────────────────────────────────┘
```

`:core:domain` has **no dependencies** outside the Kotlin stdlib.
`:core:network` depends on `:core:domain` (for DTOs → domain mappers).
`:feature:logs` depends on both core modules.
`:app` depends on all three (solely for Hilt wiring and `MainActivity`).

### libs.versions.toml (key entries)

```toml
[versions]
kotlin = "2.0.21"
agp = "8.7.3"
hilt = "2.52"
retrofit = "2.11.0"
okhttp = "4.12.0"
kotlinx-serial = "1.7.3"
kotlinx-datetime = "0.6.1"
kotlinx-coroutines = "1.9.0"
compose-bom = "2024.12.01"
lifecycle = "2.8.7"

[libraries]
hilt-android = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler = { module = "com.google.dagger:hilt-android-compiler", version.ref = "hilt" }
hilt-navigation = { module = "androidx.hilt:hilt-navigation-compose", version = "1.2.0" }
retrofit-core = { module = "com.squareup.retrofit2:retrofit", version.ref = "retrofit" }
retrofit-serial = { module = "com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter", version = "1.0.0" }
okhttp-core = { module = "com.squareup.okhttp3:okhttp", version.ref = "okhttp" }
okhttp-logging = { module = "com.squareup.okhttp3:logging-interceptor", version.ref = "okhttp" }
kotlinx-serialization = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "kotlinx-serial" }
kotlinx-datetime = { module = "org.jetbrains.kotlinx:kotlinx-datetime", version.ref = "kotlinx-datetime" }
kotlinx-coroutines = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "kotlinx-coroutines" }
compose-bom = { module = "androidx.compose:compose-bom", version.ref = "compose-bom" }
lifecycle-viewmodel = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
lifecycle-runtime = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
```

`minSdk = 26` — required for `kotlinx-datetime` without desugaring and for `java.time` alignment.

---

## 2. `:core:domain`

**No Android imports. No coroutine imports. No Hilt. Pure Kotlin.**

### 2.1 Domain Models

```kotlin
// Severity.kt
enum class Severity {
    DEBUG, INFO, WARN, ERROR, FATAL;
    // Ordinal already gives DEBUG=0 … FATAL=4, used for donut arc ordering
}

// LogTag.kt
enum class LogTag(val raw: String) {
    NETWORK("network"),
    SYNC("sync"),
    CACHE("cache"),
    UI("ui"),
    DB("db"),
    NEURAL_ENGINE("neural_engine"),
    AUTH("auth"),
    UNKNOWN("unknown");          // ← forward-compat fallback

    companion object {
        fun fromRaw(value: String): LogTag =
            entries.firstOrNull { it.raw == value } ?: UNKNOWN
    }
}

// AiFilter.kt
enum class AiFilter { ALL, AI_ONLY, NON_AI }

// LogMetadata.kt
data class LogMetadata(
    val latencyMs: Int,
    val isAiGenerated: Boolean,
)

// LogEntry.kt
data class LogEntry(
    val id: String,
    val timestamp: Instant,       // kotlinx-datetime Instant
    val severity: Severity,
    val tag: LogTag,
    val message: String,
    val metadata: LogMetadata,
)

// LogSession.kt
data class LogSession(
    val totalCount: Int,          // from top-level "total_count"
    val sessionId: String,        // from top-level "session_id"
    val entries: List<LogEntry>,
)
```

### 2.2 Filter Criteria

```kotlin
// FilterCriteria.kt
data class FilterCriteria(
    val query: String = "",
    val selectedSeverities: Set<Severity> = emptySet(),   // empty = all
    val selectedTags: Set<LogTag> = emptySet(),           // empty = all
    val aiFilter: AiFilter = AiFilter.ALL,
)
```

### 2.3 Repository Interface

```kotlin
// LogRepository.kt
interface LogRepository {
    /** The in-memory store. Null = not yet fetched. */
    val session: StateFlow<LogSession?>

    /** Triggers a fresh network fetch and overwrites the StateFlow. */
    suspend fun fetchLogs()
}
```

`StateFlow` is from `kotlinx.coroutines` — the one deliberate coroutines import allowed in domain
since the interface contract requires it. Alternatively, push the `StateFlow` declaration to
`:feature:logs` and keep domain 100% free — a valid trade-off, noted below.

> **Trade-off note**: Keeping `StateFlow` in the interface gives `:feature:logs` a clean reactive
> contract without an extra adapter layer. The alternative (callback/suspend only) adds boilerplate
> for minimal gain here since this app has no database layer. The chosen approach is kept.

### 2.4 Use Cases

```kotlin
// FilterLogsUseCase.kt
class FilterLogsUseCase {
    operator fun invoke(entries: List<LogEntry>, criteria: FilterCriteria): List<LogEntry> {
        val q = criteria.query.trim().lowercase()
        return entries
            .filter { entry ->
                // severity: empty set = pass all
                criteria.selectedSeverities.isEmpty() || entry.severity in criteria.selectedSeverities
            }
            .filter { entry ->
                criteria.selectedTags.isEmpty() || entry.tag in criteria.selectedTags
            }
            .filter { entry ->
                when (criteria.aiFilter) {
                    AiFilter.ALL -> true
                    AiFilter.AI_ONLY -> entry.metadata.isAiGenerated
                    AiFilter.NON_AI -> !entry.metadata.isAiGenerated
                }
            }
            .filter { entry ->
                if (q.isEmpty()) true
                else entry.message.lowercase().contains(q)
                        || entry.tag.raw.contains(q)
                        || entry.severity.name.lowercase().contains(q)
            }
    }
}

// GetSeverityDistributionUseCase.kt
class GetSeverityDistributionUseCase {
    /** Returns counts for each severity in canonical order. Zero-counts included
     *  so the donut always has a stable set of segments. */
    operator fun invoke(entries: List<LogEntry>): Map<Severity, Int> {
        val base = Severity.entries.associateWith { 0 }.toMutableMap()
        entries.forEach { base[it.severity] = base.getValue(it.severity) + 1 }
        return base
    }
}
```

Both use cases are stateless, operator-fun classes — easily unit-tested with no mocking.

---

## 3. `:core:network`

### 3.1 DTOs (kotlinx.serialization)

```kotlin
// LogResponseDto.kt
@Serializable
data class LogResponseDto(
    @SerialName("total_count") val totalCount: Int,
    @SerialName("session_id") val sessionId: String,
    @SerialName("data") val data: List<LogEntryDto>,
)

// LogEntryDto.kt
@Serializable
data class LogEntryDto(
    val id: String,
    val timestamp: String,        // kept as String; parsed to Instant in mapper
    val severity: String,
    val tag: String,
    val message: String,
    val metadata: LogMetadataDto,
)

// LogMetadataDto.kt
@Serializable
data class LogMetadataDto(
    @SerialName("latency_ms") val latencyMs: Int,
    @SerialName("is_ai_generated") val isAiGenerated: Boolean,
)
```

### 3.2 Mappers

```kotlin
// LogEntryDto.kt (extension on DTO, lives in :core:network)
fun LogEntryDto.toDomain(): LogEntry = LogEntry(
    id = id,
    timestamp = Instant.parse(timestamp),           // kotlinx-datetime
    severity = runCatching { Severity.valueOf(severity.uppercase()) }
        .getOrDefault(Severity.DEBUG),   // graceful unknown fallback
    tag = LogTag.fromRaw(tag),
    message = message,
    metadata = LogMetadata(
        latencyMs = metadata.latencyMs,
        isAiGenerated = metadata.isAiGenerated,
    ),
)

fun LogResponseDto.toDomain(): LogSession = LogSession(
    totalCount = totalCount,
    sessionId = sessionId,
    entries = data.map { it.toDomain() }
        .sortedByDescending { it.timestamp },  // newest-first on ingest
)
```

Sorting on ingest (once) rather than on every filter pass is intentional — avoids re-sorting 5,000
entries on each keystroke.

### 3.3 Retrofit Service

```kotlin
// LogApiService.kt
interface LogApiService {
    @GET("logs")                           // path relative to base URL
    suspend fun getLogs(): LogResponseDto
}
```

The base URL and any required API key header are injected via `BuildConfig` fields defined in`:app`'
s `build.gradle.kts` (or a `local.properties`-sourced secret). The Hilt module receives the base URL
as a `@Named("baseUrl") String`.

### 3.4 Hilt Network Module

```kotlin
// NetworkModule.kt
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)   // 5k entries can be large
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.BODY
                else
                    HttpLoggingInterceptor.Level.NONE
            })
            .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(
                Json { ignoreUnknownKeys = true }
                    .asConverterFactory("application/json".toMediaType())
            )
            .build()

    @Provides
    @Singleton
    fun provideLogApiService(retrofit: Retrofit): LogApiService =
        retrofit.create(LogApiService::class.java)
}
```

`ignoreUnknownKeys = true` in the Json config means new fields the API adds will not crash the app.

---

## 4. `:feature:logs`

### 4.1 Repository Implementation

```kotlin
// LogRepositoryImpl.kt
@Singleton
class LogRepositoryImpl @Inject constructor(
    private val api: LogApiService,
) : LogRepository {

    private val _session = MutableStateFlow<LogSession?>(null)
    override val session: StateFlow<LogSession?> = _session.asStateFlow()

    override suspend fun fetchLogs() {
        val dto = api.getLogs()               // throws on network error
        _session.value = dto.toDomain()       // replaces entire in-memory state
    }
}
```

No mutex needed — `MutableStateFlow.value` setter is thread-safe. The `.toDomain()` call (including
sort) happens on whatever dispatcher the caller provides; the ViewModel will call this on
`Dispatchers.IO`.

### 4.2 MVI Contracts

```kotlin
// UiState + Intent live in the same file or side-by-side in a contracts/ package

// --- Intent ---
sealed interface LogsIntent {
    data object LoadLogs : LogsIntent
    data object Refresh : LogsIntent
    data class UpdateQuery(val query: String) : LogsIntent
    data class ToggleSeverity(val s: Severity) : LogsIntent
    data class ToggleTag(val t: LogTag) : LogsIntent
    data class SetAiFilter(val f: AiFilter) : LogsIntent
    data class SelectLog(val entry: LogEntry) : LogsIntent
    data object DismissDetail : LogsIntent
}

// --- UiState ---
sealed interface LogsUiState {
    data object Loading : LogsUiState

    data class Error(val message: String) : LogsUiState

    data class Success(
        val displayedLogs: List<LogEntry>,      // post-filter, shown in LazyColumn
        val filteredCount: Int,                 // displayedLogs.size (convenience)
        val totalFetchedCount: Int,             // LogSession.totalCount (always 5000)
        val sessionId: String,
        val severityDistribution: Map<Severity, Int>,  // of displayedLogs, for donut
        val availableTags: List<LogTag>,        // derived from full fetched set
        val filterState: FilterCriteria,        // drives chip selected-state in UI
        val isRefreshing: Boolean,              // true during pull-to-refresh re-fetch
    ) : LogsUiState
}
```

The `selectedLog` for the bottom sheet is kept **outside** `LogsUiState` as a separate
`StateFlow<LogEntry?>` in the ViewModel, because the sheet can overlay any state (including during a
refresh) and is conceptually orthogonal to the list state.

### 4.3 ViewModel — StateFlow Pipeline

```kotlin
@HiltViewModel
class LogsViewModel @Inject constructor(
    private val repository: LogRepository,
    private val filterLogsUseCase: FilterLogsUseCase,
    private val getSeverityDistributionUseCase: GetSeverityDistributionUseCase,
) : ViewModel() {

    // ── Filter state (non-query parts update immediately) ──────────────────
    private val _filterCriteria = MutableStateFlow(FilterCriteria())

    // ── Query gets its own flow so only it is debounced ────────────────────
    private val _rawQuery = MutableStateFlow("")
    private val debouncedQuery: Flow<String> = _rawQuery
        .debounce(300L)
        .flowOn(Dispatchers.Default)

    // ── Refresh indicator ──────────────────────────────────────────────────
    private val _isRefreshing = MutableStateFlow(false)

    // ── Bottom sheet ───────────────────────────────────────────────────────
    val selectedLog: StateFlow<LogEntry?> = MutableStateFlow(null)
    private val _selectedLog = selectedLog as MutableStateFlow

    // ── Main pipeline ──────────────────────────────────────────────────────
    val uiState: StateFlow<LogsUiState> = combine(
        repository.session,           // StateFlow<LogSession?>
        debouncedQuery,
        _filterCriteria,
        _isRefreshing,
    ) { session, query, criteria, refreshing ->

        if (session == null) return@combine LogsUiState.Loading

        val effectiveCriteria = criteria.copy(query = query)
        val filtered = filterLogsUseCase(session.entries, effectiveCriteria)

        LogsUiState.Success(
            displayedLogs = filtered,
            filteredCount = filtered.size,
            totalFetchedCount = session.totalCount,
            sessionId = session.sessionId,
            severityDistribution = getSeverityDistributionUseCase(filtered),
            availableTags = session.entries
                .map { it.tag }
                .distinct()
                .sortedBy { it.raw },
            filterState = effectiveCriteria,
            isRefreshing = refreshing,
        )
    }
        .catch { e -> emit(LogsUiState.Error(e.message ?: "Unknown error")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LogsUiState.Loading,
        )

    // ── Intent handler ─────────────────────────────────────────────────────
    fun onIntent(intent: LogsIntent) {
        when (intent) {
            is LoadLogs -> loadLogs()
            is Refresh -> refresh()
            is UpdateQuery -> _rawQuery.value = intent.query
            is ToggleSeverity -> toggleSeverity(intent.s)
            is ToggleTag -> toggleTag(intent.t)
            is SetAiFilter -> _filterCriteria.update { it.copy(aiFilter = intent.f) }
            is SelectLog -> _selectedLog.value = intent.entry
            is DismissDetail -> _selectedLog.value = null
        }
    }

    private fun loadLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.fetchLogs() }
                .onFailure { /* session stays null → UiState.Error via catch */ }
        }
    }

    private fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            runCatching { repository.fetchLogs() }
                .onFailure { /* surface error without clearing existing list */ }
            _isRefreshing.value = false
        }
    }

    private fun toggleSeverity(s: Severity) {
        _filterCriteria.update { c ->
            val next = if (s in c.selectedSeverities)
                c.selectedSeverities - s
            else
                c.selectedSeverities + s
            c.copy(selectedSeverities = next)
        }
    }

    private fun toggleTag(t: LogTag) {
        _filterCriteria.update { c ->
            val next = if (t in c.selectedTags)
                c.selectedTags - t
            else
                c.selectedTags + t
            c.copy(selectedTags = next)
        }
    }

    init {
        onIntent(LoadLogs)
    }
}
```

**Why `filterLogsUseCase` is called inside `combine` rather than in a separate `flatMapLatest`:**
`combine` already runs on `Dispatchers.Default` (via `debouncedQuery`'s `flowOn`), and the filtering
of 5,000 entries is CPU-bound, not IO-bound. The `flowOn` on `debouncedQuery` propagates upstream
context into the combine block for free.

### 4.4 Hilt Binding (in `:app`)

```kotlin
// AppModule.kt  (lives in :app — the only module that sees both interface and impl)
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindLogRepository(impl: LogRepositoryImpl): LogRepository
}

// Use case bindings (if @Inject constructors aren't used):
// FilterLogsUseCase and GetSeverityDistributionUseCase have no dependencies,
// so they can simply carry @Inject constructor() and Hilt finds them automatically.
```

---

## 5. Compose UI — `:feature:logs`

### 5.1 Design Tokens

```kotlin
object AiLogTheme {
    // Background palette
    val BgBase = Color(0xFF0D0D0D)   // terminal black
    val BgSurface = Color(0xFF151515)   // card / sheet background
    val BgElevated = Color(0xFF1E1E1E)   // chips, search bar

    // Severity colors
    val ColorDebug = Color(0xFF6B7280)   // muted gray
    val ColorInfo = Color(0xFF34D399)   // emerald green
    val ColorWarn = Color(0xFFFBBF24)   // amber
    val ColorError = Color(0xFFF87171)   // soft red
    val ColorFatal = Color(0xFFFF2D55)   // vivid pink-red

    // Text
    val TextPrimary = Color(0xFFE5E7EB)
    val TextSecondary = Color(0xFF6B7280)
    val TextMono = Color(0xFFD1D5DB)

    // AI badge
    val AiBadge = Color(0xFF6366F1)   // indigo

    val MonoFont = FontFamily(Font(R.font.jetbrains_mono_regular))
    val MonoBoldFont = FontFamily(Font(R.font.jetbrains_mono_bold))
}

fun Severity.color(): Color = when (this) {
    Severity.DEBUG -> AiLogTheme.ColorDebug
    Severity.INFO -> AiLogTheme.ColorInfo
    Severity.WARN -> AiLogTheme.ColorWarn
    Severity.ERROR -> AiLogTheme.ColorError
    Severity.FATAL -> AiLogTheme.ColorFatal
}
```

Bundle `JetBrainsMono-Regular.ttf` and `JetBrainsMono-Bold.ttf` in `res/font/`.

### 5.2 Screen Hierarchy

```
LogsScreen(viewModel)
│
├── collectAsStateWithLifecycle() → uiState, selectedLog
│
├── when (uiState) {
│     Loading → FullScreenLoadingIndicator
│     Error   → FullScreenError + Retry button
│     Success →
│       PullToRefreshBox(isRefreshing, onRefresh = Refresh intent)
│         Scaffold(
│           topBar  = LogsTopBar(sessionId, filteredCount, totalCount)
│           content =
│             Column {
│               SearchBar
│               AiFilterSegmentedRow
│               SeverityFilterChipsRow
│               TagFilterChipsRow (LazyRow)
│               DonutRingCard(severityDistribution, filteredCount)
│               LogList(displayedLogs)         ← fills remaining height
│             }
│         )
│   }
│
└── if (selectedLog != null)
      LogDetailBottomSheet(selectedLog, onDismiss = DismissDetail intent)
```

### 5.3 Component Specs

#### `LogsTopBar`

- `CenterAlignedTopAppBar`
- Title: "AI SEMANTIC LOG" in JetBrains Mono Bold
- Subtitle / badge row: `[SESSION: session-666]` in small monospace — styled as a terminal prompt
  tag
- Trailing icon: refresh `IconButton` (not shown during pull-to-refresh to avoid double-trigger)

#### `SearchBar`

- `OutlinedTextField` with `RoundedCornerShape(4.dp)` (terminal aesthetic = sharp-ish)
- Placeholder: `"> search logs..."` in `TextSecondary`
- Leading icon: `Icons.Default.Terminal` or a `>_` custom drawn icon
- `onValueChange` → `UpdateQuery` intent (raw, no debounce here — debounce is in the VM)
- Clear icon appears when query is non-empty

#### `AiFilterSegmentedRow`

- `SingleChoiceSegmentedButtonRow` (Material 3)
- Three buttons: `ALL` / `AI ✦` / `NON-AI`
- `AI ✦` button gets a small sparkle icon to hint at the isAiGenerated semantic
- Selection → `SetAiFilter` intent

#### Severity Filter Chips

- `LazyRow` of `FilterChip` composables
- Each chip: background tinted with `severity.color().copy(alpha = 0.15f)` when unselected, full
  `severity.color()` border + stronger tint when selected
- Label: severity name + live count in parens e.g. `ERROR (342)` — count pulled from the *
  *pre-filter** `severityDistribution` of the full session so chips always show global counts,
  giving the user context before they tap
    - **Note**: This means the chip counts come from `session.entries` totals, not `displayedLogs`.
      Add a second `GetSeverityDistributionUseCase` call on the full list in the ViewModel and
      expose it as `fullSeverityDistribution` in `UiState.Success`.
- `ToggleSeverity` intent on click

#### Tag Filter Chips

- `LazyRow` with `horizontalArrangement = Arrangement.spacedBy(6.dp)` and
  `contentPadding = PaddingValues(horizontal = 16.dp)`
- Chip style: outlined, monospace label, color accent from a fixed-but-arbitrary tag→color map (e.g.
  `neural_engine` → indigo, `network` → cyan, etc.) — purely decorative
- `ToggleTag` intent on click

#### `DonutRingCard`

- `Card` with `BgSurface` background, slight `1.dp` border in `BgElevated`
- Inside: `Row { DonutCanvas(Modifier.size(120.dp)), Spacer, SeverityLegend }`
- **`DonutCanvas` spec**:
    - `Canvas` composable, `onDraw` block
    - Draw one `drawArc` per severity in `Severity.entries` order (DEBUG → FATAL)
    - Arc color = `severity.color()`, stroke width = `18.dp`, `useCenter = false`,
      `style = Stroke(...)`
    - Gaps between segments: subtract `2.dp` equivalent in degrees from each arc's sweep
    - Center text: filtered count in JetBrains Mono Bold (white), "entries" below in small secondary
    - Animate arc sweeps with
      `animateFloatAsState(targetValue = sweepDegrees, animationSpec = tween(600))` — one
      `animateFloatAsState` per severity
    - Edge case: if all sweeps are 0 (empty filter result), draw a single full-circle arc in
      `BgElevated` (placeholder ring)
- **`SeverityLegend`**:
    - `Column` of rows: `[●] FATAL 42` — dot colored, name in mono, count right-aligned
    - Only show severities with count > 0 to avoid clutter

#### `LogList`

- `LazyColumn` with `key = { it.id }` — stable keys prevent unnecessary recompositions when filter
  changes remove/reorder items
- Each `LogEntryRow`:
    - `Row(height = 56.dp)`
    - Left edge: `Box(width = 3.dp, height = full, color = severity.color())`
    - Timestamp: `HH:mm:ss.SSS` formatted, `TextSecondary`, small mono
    - Tag pill: `Surface(shape = RoundedCorner(2.dp), color = BgElevated)` — tag raw string
    - Message: truncated to 1 line, `TextPrimary`, mono
    - AI badge: if `isAiGenerated`, small `✦ AI` badge in `AiBadge` color, trailing
    - `clickable { SelectLog(entry) }`
    - `HorizontalDivider` at `BgElevated` between rows

#### `LogDetailBottomSheet`

- `ModalBottomSheet(onDismissRequest = DismissDetail)`
- `sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)` — opens full
- Content rows (monospace, label + value pairs):
  ```
  ID          33dbf6fc-d031-4dea-a7ce-1a8e96b19f14
  TIMESTAMP   2026-01-22  15:48:17.892  UTC
  SEVERITY    ██ ERROR          ← colored block + name
  TAG         network
  MESSAGE     Connection timed out
  LATENCY     2040 ms           ← with a subtle bar chart showing relative latency
  AI SOURCE   ✦ Yes / — No
  ```
- Latency bar: a thin `LinearProgressIndicator` or a manual `Canvas` line, normalised against the
  session's max `latency_ms` (expose `maxLatencyMs` in `UiState.Success`)
- Close handle at top (default sheet drag handle)
- Dismiss via swipe-down or `DismissDetail` intent

---

## 6. `:app` Module

```kotlin
// AiSemanticLogApp.kt
@HiltAndroidApp
class AiSemanticLogApp : Application()

// MainActivity.kt
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AiSemanticLogTheme {   // MaterialTheme wrapper with dark color scheme
                val viewModel: LogsViewModel = hiltViewModel()
                LogsScreen(viewModel)
            }
        }
    }
}
```

`LogsScreen` is the single entry point. No `NavHost` is needed — the bottom sheet is state-driven,
not navigation-driven.

---

## 7. End-to-End Data Flow

```
User opens app
  │
  └── LogsViewModel.init → LoadLogs intent
        └── viewModelScope.launch(IO)
              └── repository.fetchLogs()
                    └── LogApiService.getLogs()   [network, ~1 HTTP call]
                          └── LogResponseDto
                                └── .toDomain()   [map + sort newest-first]
                                      └── _session.value = LogSession(...)
                                            └── triggers combine(...)
                                                  └── filterLogsUseCase(all, emptyCriteria)
                                                        └── uiState emits Success(5000 entries)

User types "timeout" in search bar
  └── UpdateQuery("timeout") → _rawQuery.value = "timeout"
        └── debounce(300ms) kicks in
              └── debouncedQuery emits "timeout"
                    └── combine re-runs on Dispatchers.Default
                          └── filterLogsUseCase(entries, criteria.copy(query="timeout"))
                                └── uiState emits Success(filtered list + new donut distribution)

User taps ERROR chip (already has FATAL selected)
  └── ToggleSeverity(ERROR) → selectedSeverities = {FATAL, ERROR}
        └── _filterCriteria.update { copy(...) }
              └── combine re-runs immediately (no debounce — chip taps feel instant)
                    └── uiState emits Success(FATAL+ERROR entries matching "timeout")

User pull-to-refreshes
  └── Refresh intent → _isRefreshing = true
        └── repository.fetchLogs()   [new HTTP call]
              └── _session.value = new LogSession (replaces old)
                    └── combine re-runs, existing FilterCriteria preserved
                          └── isRefreshing = false → Success re-emitted
```

---

## 8. Performance Notes for 5,000 Entries

| Concern         | Mitigation                                                                                                                                                                                     |
|-----------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Filtering speed | `filterLogsUseCase` is a linear O(n) pass — ~5k items filters in <5ms on `Dispatchers.Default`. No index needed.                                                                               |
| Search debounce | 300ms debounce prevents per-keystroke filter runs. Only `debouncedQuery` is debounced; chip/toggle changes are instant.                                                                        |
| Recomposition   | `LazyColumn` with `key = { it.id }` — only rows that appear/disappear are composed.                                                                                                            |
| Donut animation | Each of 5 `animateFloatAsState` calls is cheap; they run on the main thread but are trivially small.                                                                                           |
| Ingest sort     | Sorting once on `toDomain()` (inside `Dispatchers.IO`) rather than on every filter pass.                                                                                                       |
| Memory          | 5,000 `LogEntry` objects ≈ ~1–2 MB heap. `LogSession` holds one list; no duplication. Filtered list is a new `List<LogEntry>` of references (not copies) so overhead is just the list wrapper. |
| `stateIn`       | `WhileSubscribed(5_000)` stops the upstream combine when the UI is backgrounded, saving CPU. Re-subscribing re-filters from the in-memory `_session` with no network call.                     |

---

## 9. Open Questions / Future Decisions

These are non-blocking but should be resolved before coding:

1. **Base URL source**: Hardcoded `BuildConfig` field, `local.properties`, or a settings screen?
   Recommend `local.properties` → `BuildConfig` for development, with a prod URL baked in for
   release.

2. **Chip counts — global vs filtered**: Plan above shows severity chip counts from the **global**
   session (so users can see what's available before filtering). Confirm this is the desired UX,
   since it means the chip label counts won't match the list size when other filters are active.

3. **`UNKNOWN` tag chip**: Should the tag chip row show `UNKNOWN` if the API ever returns an
   unrecognized tag? Recommend yes for transparency, but it's a product call.

4. **Timestamp display format in list row**: `HH:mm:ss` (time only — sensible since all entries are
   same-session) vs full ISO date. Plan assumes time-only for brevity.

5. **Error recovery during refresh**: If the re-fetch fails mid-session, the current plan preserves
   the existing `_session` and re-emits `Success` with `isRefreshing = false`. An error `Snackbar`
   should appear. Confirm vs. transitioning to `Error` state (which would clear the list).

6. **Min SDK**: Plan assumes `minSdk = 26`. If lower is needed, add core library desugaring (
   `coreLibraryDesugaringEnabled = true`) for `java.time` compatibility, or pin to`kotlinx-datetime`
   only.
