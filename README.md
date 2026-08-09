# cursor-ws

Personal workspace monorepo for experiments and tools. Each top-level folder is a module.

## Modules

| Module | Description |
|--------|-------------|
| [`auto-rikshaw`](auto-rikshaw/) | Rickshaw Run — Vite browser game |
| [`cmod-replacement`](cmod-replacement/) | IBM CMOD replacement — streaming POS591 parser, metadata API, Navigator UI (plan) |
| [`project-hub-compose`](project-hub-compose/) | Project Hub — Compose Desktop + Kotlin + Spring (recommended) |
| [`project-hub-desktop`](project-hub-desktop/) | Project Hub — earlier Swing + FlatLaf version |
| [`project-hub`](project-hub/) | Project Hub — Vite + Express browser version |

## Quick start (Project Hub Compose)

```bash
cd project-hub-compose
./scripts/run.sh
# or: ./gradlew run
```

See each module’s `README.md` for build and run details.

## Requirements

- JDK 17+ (Compose / desktop modules)
- Node 18+ (Vite modules)
- Git, and VS Code CLI (`code`) for Project Hub “Open” actions
