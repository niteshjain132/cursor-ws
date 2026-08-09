# Project Hub

Local 3-panel manager for everything under `~/git`.

- **Left:** project list — **Open** (new VS Code window) · **Reveal** (Finder)
- **Center:** overview, README, top-level files
- **Right:** branches, status, fetch
- **Toolbar:** switch project / branch, refresh, open VS Code

Runs on **localhost only** (not public).

## Start

```bash
cd project-hub
npm install
npm run dev
```

Open [http://127.0.0.1:3333](http://127.0.0.1:3333).

- UI: port `3333`
- API: port `3334` (proxied via Vite)

## Stop

In the terminal running `npm run dev`:

```text
Ctrl+C
```

## Requirements

- Node.js 18+
- VS Code CLI on PATH (`code`) — in VS Code: **Shell Command: Install 'code' in PATH**
- Projects live under `~/git` (override with `PROJECT_HUB_ROOT`)

## Notes

- Branch switch is blocked if the working tree is dirty (commit/stash first).
- **Open** runs `code -n <project>` so each project gets a new VS Code window.
