# PROMPTS.md

A record of the prompts used during the planning and development of **AI Semantic Log**. Each prompt
was written to execute the technical blueprints established in [PLAN.md](./PLAN.md), constraining
the model to a specific scope, layer, or contract, avoiding vague open-ended generation in favour of
output that could be reviewed and integrated with minimal rework.

---

## 1. Architecture Planning

**Prompt:**
> Come up with a plan for an Android app called "AI Semantic Log", which is a log viewer that
> fetches 5,000 entries from a REST API and displays them in a searchable, filterable list. The API
> returns a wrapped JSON object (attached json file). Use a 4-module structure: `:core:domain` (pure
> Kotlin models, repository interface, use cases), `:core:network` (Retrofit + OkHttp + DTOs + Hilt
> module), `:feature:logs` (repository impl, ViewModel, Compose UI), and `:app` (Hilt entry point,
> MainActivity). There is no database, fetched data lives in a `MutableStateFlow` inside the
> repository for the process lifetime. Search is in-memory using a debounced `StateFlow` pipeline on
`Dispatchers.Default`, filtering across message, tag, severity, and an `isAiGenerated` toggle. The
> ViewModel follows MVVM with MVI-style sealed `UiState` and `Intent` classes. The UI is a dark
> terminal aesthetic using JetBrains Mono, with severity-specific colors, a Compose Canvas donut
> ring
> showing live severity distribution, severity/tag filter chips, and a `ModalBottomSheet` for log
> details. Ask me any clarifying questions you have before building the plan. We are not coding yet,
> just coming up with a plan.

**Intent:** Establish the full architectural contract (detailed in [PLAN.md](./PLAN.md)) before
writing a single line of code. Asking the model to surface clarifying questions first prevented the
plan from making silent assumptions on multi-select behaviour, donut ring scope, sort order, and
refresh semantics, all of which meaningfully affect the `UiState` shape and the filter pipeline
design.

---

## 2. Foundational Domain & Network Classes

**Prompt:**
> Using the [Domain Layer specifications in PLAN.md](./PLAN.md#2-coredomain) as the source of truth,
> generate the complete `:core:domain` module:
> all data classes, enums, the `FilterCriteria` model, the `LogRepository` interface,
`FilterLogsUseCase`, and `GetSeverityDistributionUseCase`. Then generate the `:core:network` module:
> all DTOs annotated with `kotlinx.serialization`, the mapper extensions (`toDomain()`), the
> Retrofit
> service interface, and the Hilt `NetworkModule`. Do not add anything not described in the plan.
> Flag
> any place where you had to make a decision the plan left open.

**Intent:** Keeping domain and network generation in one prompt ensured the mapper layer, where
DTOs cross into domain models, was generated with both sides in scope simultaneously. The
instruction to flag open decisions was a guard against the model silently inventing behaviour (e.g.
the fallback for unrecognised `severity` strings).

---

## 3. Repository Implementation & Hilt Wiring

**Prompt:**
> Generate `LogRepositoryImpl` in `:feature:logs`, and the `AppModule` in `:app` that binds it to
> the `LogRepository` interface via `@Binds`. The repository holds a
`MutableStateFlow<LogSession?>`,
> replaces its value atomically on each fetch, and exposes it as an immutable `StateFlow`. No mutex
> is
> needed, explain in a comment why. The `AppModule` must be `abstract` and use
`@InstallIn(SingletonComponent::class)`.

**Intent:** Scoping this to the repository and its binding in isolation kept the generated code
reviewable in a single pass. The explicit note about the mutex prompted the model to leave an
explanatory comment, which doubles as documentation for the next engineer reading the code.

---

## 4. ViewModel : MVI Contracts & StateFlow Pipeline

**Prompt:**
> Generate the `LogsViewModel` for `:feature:logs`. It must define `LogsIntent` and `LogsUiState` as
> specified in the [MVI Contracts section of PLAN.md](./PLAN.md#42-mvi-contracts). The filter
> pipeline
> must use `combine()` over four upstream flows: `repository.session`, a debounced query flow,
> `_filterCriteria`, and `_isRefreshing`. Only the query flow is debounced (300ms); chip/toggle
> changes
> must be applied immediately. The selected log for the bottom sheet lives in a separate
`StateFlow<LogEntry?>`
> outside of `UiState`. Use `stateIn` with `WhileSubscribed(5_000)`. Include inline comments
> explaining the threading model.

**Intent:** Specifying the exact `combine` sources, the debounce split, and the `selectedLog`
placement forced the model to match the data flow diagram in the plan exactly. The inline-comment
requirement ensured the threading rationale (why `flowOn(Dispatchers.Default)` on the query flow
propagates into the combine block) was captured in the code rather than lost in a chat response.

---

## 5. Configuration : Gradle Version Catalog & Module Setup

**Prompt:**
> Generate the `libs.versions.toml` version catalog and the `build.gradle.kts` files for all four
> modules using the versions listed in [PLAN.md Section 1](./PLAN.md#1-repo--gradle-layout).
`:core:domain`
> must have no Android or Hilt dependencies, only Kotlin stdlib, `kotlinx-coroutines-core`, and
> `kotlinx-datetime`. `:core:network` adds Retrofit, OkHttp, `kotlinx-serialization-json`, and the
> Hilt compiler. `:feature:logs` adds the Compose BOM, `lifecycle-viewmodel-compose`,
`lifecycle-runtime-compose`, and `hilt-navigation-compose`. The `minSdk` is 26. All inter-module
> dependencies must be `implementation`, not `api`, except where an interface from `:core:domain`
> must
> be visible to `:app` for the `@Binds` module.

**Intent:** Version catalog generation is mechanical but error-prone when done manually. Spelling
out the dependency visibility rules (`implementation` vs `api`) and the `minSdk` rationale gave the
model enough context to produce a catalog that wouldn't require a follow-up fix for a missing
transitive dep.

---

## 6. Unit Tests : Use Cases & ViewModel

**Prompt:**
> Write unit tests for `FilterLogsUseCase`, `GetSeverityDistributionUseCase`, and `LogsViewModel`.
> For the use cases, cover: empty query returns all entries, query matching on message/tag/severity,
> multi-select severity with empty set (pass-all), multi-select with specific selections, all three
`AiFilter` states, and combinations of multiple active filters. For the ViewModel, use
`kotlinx-coroutines-test` with `UnconfinedTestDispatcher`, test that `LoadLogs` on init transitions
> from `Loading` to `Success`, that `Refresh` sets and clears `isRefreshing`, and that
`ToggleSeverity` called twice on the same value is idempotent (toggle off). Mock `LogRepository`
> using a fake implementation with a backing `MutableStateFlow`, not a Mockito mock. Do not test the
> Compose UI layer here.

**Intent:** Calling out the specific cases to cover (especially the idempotency test and the
empty-set pass-all semantic) prevented the model from generating only the happy path. Using a
`MutableStateFlow`-backed fake over a Mockito mock was a deliberate constraint, it means tests
exercise the actual reactive pipeline rather than a stub that bypasses it.

---

## 7. Compose Screen Previews

**Prompt:**
> Generate `@Preview` composables for the following states in `:feature:logs`: (1) `LogsScreen` in
`Loading` state, (2) `LogsScreen` in `Error` state with a realistic error message, (3) `LogsScreen`
> in `Success` state with 12 hardcoded `LogEntry` items spanning all five severity levels and
> multiple
> tags, two severity filters active, a non-empty search query, and `isRefreshing = false`, (4) a
> standalone `DonutRingCard` preview with a realistic distribution, and (5) `LogDetailBottomSheet`
> with a single `LogEntry` that has `isAiGenerated = true` and a high `latency_ms`. All previews use
`showBackground = true`, `uiMode = UI_MODE_NIGHT_YES`, and the app's `AiSemanticLogTheme` wrapper.
> Do not use `hiltViewModel()` inside any preview, pass state directly.

**Intent:** Previews are often left as an afterthought. Specifying the exact `UiState`
configurations as requirements, including the active-filter `Success` state, meant the preview set
covered the non-trivial rendered states that are hardest to reach by running the app manually. The
explicit ban on `hiltViewModel()` in previews enforced the correct pattern of passing hoisted state
directly, which also validates that the composables are properly state-hoisted.

---

*Prompts were written iteratively. Where a generated output deviated from the plan, the follow-up
prompt cited the specific plan section and diff rather than re-generating from scratch.*