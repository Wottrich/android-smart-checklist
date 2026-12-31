# AGENTS.md — Smart Checklist

Offline-first Android checklist app: Kotlin, 100% Jetpack Compose, Room, Koin DI, MVVM + unidirectional data flow, ~19 Gradle modules with convention plugins. Fully localized (English + pt-BR). No networking, no permissions, no Firebase.

Full documentation: [`docs/README.md`](docs/README.md) — [Architecture](docs/architecture.md) · [Libraries](docs/libraries.md) · [Tooling & Build](docs/tooling.md) · [Conventions](docs/conventions.md) · [Testing](docs/testing.md) · [Glossary](docs/glossary.md)

## Shared agent configuration

Read applicable rules in [`.agents/rules/`](.agents/rules/) before making changes. Rules without `globs` apply to every task. For rules with `globs`, match the repository-relative paths of files being changed and recheck when the scope expands. Codex does not automatically load these Markdown rules or interpret their frontmatter. The `paths` field repeats the same patterns for Claude Code.

- Always read [Git workflow](.agents/rules/git-workflow.md) and [product guardrails](.agents/rules/offline-guardrails.md).
- Read [architecture](.agents/rules/architecture.md) for Kotlin in `features/`, `app/src/main/`, and `infrastructure/`.
- For Kotlin, read [dependency injection](.agents/rules/dependency-injection.md), [design system](.agents/rules/design-system.md), [naming](.agents/rules/naming.md), and [resources](.agents/rules/resources.md).
- For Gradle files and convention plugins, read [build tooling](.agents/rules/build-tooling.md).
- For Kotlin tests, read [testing](.agents/rules/testing.md). For XML resources, read [resources](.agents/rules/resources.md).

Project skills live in [`.agents/skills/`](.agents/skills/) and are discoverable by Codex. See [agent setup](docs/agent-setup.md) for Claude links and local setup.

## Commands

```bash
./gradlew test            # run all unit tests (what CI runs on PRs)
./gradlew assembleDebug   # debug APK → app/build/outputs/apk/debug/app-debug.apk
```

Always use the wrapper. JDK 17 required (CI uses Zulu 17).

## Hard rules

- **Versions live only in `gradle/libs.versions.toml`**; SDK levels/toolchain live **only in the convention plugins** (`gradle-conventions/conventions`). Never configure versions per-module.
- **New modules must apply a convention plugin** — `feature.public` (pure Kotlin contracts) or `feature.impl` (Android impl) — and be included in `settings.gradle`.
- **New Koin modules must be registered in `AppModule.appModule`** (`:app`) or they won't load.
- **Localize every user-facing string** in both `values/` and `values-pt-rBR/`.
- **Inject `DispatchersProviders`, never raw `Dispatchers`** — tests depend on this.
- **No new permissions, network calls, or analytics** — the app is offline by design; `allowBackup=false` is intentional. Sole exception: the Google Drive backup (issue #94) lives in `:features:backup:drive:impl` and uses the `INTERNET` permission.
- **Colors via `SmartChecklistTheme.colors`** (see [Conventions](docs/conventions.md)), not raw `MaterialTheme.colors`.

## Key patterns

- Data flow: Screen → `*UiActions.sendAction` → ViewModel (`StateFlow` + `SingleShotEventBus` effects) → UseCase → Repository → Datasource → Room DAO.
- Contracts in `public` modules, implementations in `impl` modules (`*Repository`/`*RepositoryImpl`, `*UseCase`/`*UseCaseImpl`).
- Navigation: implement `SmartChecklistNavigation`; `AppNavigator` collects all navigators from Koin via `getAll`.
- Tests: extend `BaseUnitTest` (`:test-tools`), backtick `GIVEN … WHEN … THEN` method names, MockK + `sut`.
- Naming reference: [Conventions → Naming](docs/conventions.md#naming); domain terms: [Glossary](docs/glossary.md).

## Git

Branches from `develop`: `feature/<topic>`, `fix/<topic>`, `improvements-<topic>`. PRs target `develop` and follow `.github/pull_request_template.md`.
