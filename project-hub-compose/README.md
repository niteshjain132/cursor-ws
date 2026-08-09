# Project Hub (Compose Desktop)

A desktop **project manager** for folders under `~/git`. Built with **JetBrains Compose for Desktop**, **Kotlin**, and **Spring Boot**.

It lists local (and git) projects, shows overview + git status, and can open a project in a **new VS Code window** (`code -n`) or reveal it in Finder.

---

## Related apps in this workspace

| Folder | Stack | Notes |
|--------|--------|--------|
| [`project-hub-compose`](./) | Compose + Kotlin + Spring | **This app** — recommended UI |
| [`../project-hub`](../project-hub) | Vite + React + Express | Browser UI on `localhost:3333` |
| [`../project-hub-desktop`](../project-hub-desktop) | Swing + FlatLaf + Spring | Earlier Java desktop attempt |

---

## Features

- Scan and list projects under `~/git` (configurable)
- Narrow sidebar: project name + branch badge (no cramped action buttons)
- Hero actions: **Open in VS Code** / **Reveal in Finder**
- Double-click a project in the sidebar to open VS Code
- Overview: path, git meta, README, top-level files
- Git panel: branches, checkout (clean tree only), status, fetch
- Light / Dark Material 3 themes (preference persisted)
- Runs as a real desktop window (not a browser tab)

---

## Architecture

### High-level

```text
┌─────────────────────────────────────────────────────────────┐
│                     Compose Desktop Window                  │
│  HubApp.kt (Material 3 UI)  ←→  HubViewModel (StateFlow)    │
└────────────────────────────┬────────────────────────────────┘
                             │ coroutines (IO)
                             ▼
┌─────────────────────────────────────────────────────────────┐
│              Spring Boot (non-web, headless=false)          │
│                   ProjectService (@Service)                 │
└───────────────┬──────────────────────────┬──────────────────┘
                │                          │
                ▼                          ▼
         ~/git filesystem              git CLI / code / open
```

### Startup flow

1. `main()` in `Main.kt` starts a **Spring Boot** context (`WebApplicationType.NONE`).
2. Spring creates `ProjectService` (injects `projecthub.root`).
3. `HubViewModel` wraps the service and owns UI state (`StateFlow`).
4. Compose `Window` renders `ProjectHubApp` and reacts to state updates.
5. On close: Spring context is closed and the app exits.

### Layers

| Layer | Responsibility | Key types |
|-------|----------------|-----------|
| **UI** | Layout, theme, user events | `HubApp.kt`, `Theme.kt` |
| **ViewModel** | State, async work, error/status | `HubViewModel.kt`, `HubUiState` |
| **Service** | Filesystem + git + OS open | `ProjectService.kt` |
| **Model** | Immutable data | `Models.kt` (`ProjectInfo`, `ProjectDetail`, `GitStatus`) |

### UI layout

```text
┌──────────────────────────────────────────────────────────────┐
│ TopBar: brand · status · theme toggle · refresh              │
├────────────┬─────────────────────────────────────────────────┤
│ Sidebar    │ Hero: title, path, Open VS Code, Reveal, Branch │
│ filter     ├──────────────────────┬──────────────────────────┤
│ project    │ Overview             │ Git                      │
│ list       │ meta / README / files│ branches / status / fetch│
├────────────┴──────────────────────┴──────────────────────────┤
│ Footer: root path · project count · theme                    │
└──────────────────────────────────────────────────────────────┘
```

- **Sidebar** — selection only (name + branch). Actions live in the hero.
- **ViewModel** — all `git` / filesystem work runs on `Dispatchers.IO`.
- **Theme** — Material 3 dark/light schemes in `Theme.kt`; saved under Java Preferences (`com.nitesh.projecthub` / `darkTheme`).

### Tech stack

| Piece | Choice |
|-------|--------|
| Language | Kotlin 2.1 |
| UI | Compose Multiplatform Desktop 1.7 + Material 3 |
| DI / bootstrap | Spring Boot 3.4 (non-web) |
| Async | Kotlin Coroutines (`kotlinx-coroutines-swing`) |
| Build | Gradle 8.11 (wrapper) |
| JVM | 17+ |

---

## Project structure

```text
project-hub-compose/
├── build.gradle.kts              # Compose + Spring + packaging
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
├── scripts/run.sh                # Convenience launcher
├── README.md
└── src/main/
    ├── kotlin/com/nitesh/projecthub/
    │   ├── Main.kt               # Spring + Compose entrypoint
    │   ├── model/Models.kt
    │   ├── service/ProjectService.kt
    │   └── ui/
    │       ├── HubApp.kt         # Composables
    │       ├── HubViewModel.kt
    │       └── theme/Theme.kt
    └── resources/
        └── application.properties
```

---

## Requirements

- **JDK 17+** (project uses `jvmToolchain(17)`)
- **Git** on `PATH`
- **VS Code CLI** on `PATH` (`code`) — VS Code → *Shell Command: Install 'code' in PATH*
- macOS `open` for Finder (Reveal)

On this machine a typical JDK path is:

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
```

---

## Build

From `project-hub-compose`:

```bash
# Compile
./gradlew compileKotlin

# Full build (jars under build/libs)
./gradlew build -x test
```

Useful artifacts:

| Artifact | Task / path | Purpose |
|----------|-------------|---------|
| App run (Gradle) | `./gradlew run` | Dev / daily use |
| Plain jar | `build/libs/project-hub-compose-1.0.0-plain.jar` | Classes only (not fat) |
| Spring Boot jar | `./gradlew bootJar` → `*-boot.jar` | Fat jar with Spring |
| Native package | `./gradlew packageDmg` | macOS `.dmg` installer |

---

## Run

### Recommended (dev window)

```bash
cd project-hub-compose
./scripts/run.sh
```

Or:

```bash
./gradlew run
```

### Stop

- Close the application window, or  
- `Ctrl+C` in the terminal that launched Gradle

### Custom project root

Default root is `${user.home}/git` (`application.properties`).

Override at runtime:

```bash
./gradlew run --args='--projecthub.root=/path/to/repos'
```

Or edit:

```properties
# src/main/resources/application.properties
projecthub.root=${user.home}/git
```

### Package a macOS app (optional)

```bash
./gradlew packageDmg
```

Output is under `build/compose/binaries/`.

---

## Usage

1. App scans `~/git` and lists folders in the sidebar.
2. Click a project → Overview + Git load.
3. **Open in VS Code** (or double-click) → `code -n <path>` (new window).
4. **Reveal in Finder** → `open <path>`.
5. Switch branch from the hero dropdown or Git panel (blocked if working tree is dirty).
6. Toggle light/dark from the top bar (sun/moon icon).

---

## Configuration reference

| Property | Default | Meaning |
|----------|---------|---------|
| `projecthub.root` | `${user.home}/git` | Directory whose children are projects |

Git operations shell out to the `git` binary. Open/Reveal use `code` and `open`.

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `code: command not found` | Install VS Code shell command; restart terminal |
| Empty project list | Ensure `~/git` exists and contains folders; or set `projecthub.root` |
| Branch switch fails | Commit or stash; checkout requires a clean tree |
| Wrong Java version | Set `JAVA_HOME` to JDK 17+ |
| First `./gradlew` is slow | Normal — downloads Gradle + dependencies once |

---

## License

Private / local tooling — use and modify as needed for your machine.
