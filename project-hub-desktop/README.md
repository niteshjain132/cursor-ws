# Project Hub Desktop

Standalone Swing app (Spring Boot + FlatLaf IntelliJ themes) for managing folders under `~/git`.

## Design

- **Narrow sidebar** — project name + branch badge only (no cramped buttons)
- **Hero actions** — **Open in VS Code** / **Reveal in Finder** in the main header
- **Double-click** a project in the sidebar to open it in VS Code
- **Overview + Git** panels for details
- **Light / Dark** toggle (FlatLaf IntelliJ Light / IntelliJ Dark)

## Requirements

- JDK **17+**
- VS Code CLI (`code`) on PATH

## Standalone run (recommended)

```bash
cd project-hub-desktop
mvn -q -DskipTests package
./scripts/run.sh
```

Or directly:

```bash
java -jar target/project-hub-desktop-1.0.0.jar
```

The jar is a fat executable — no Maven needed after the first build.

## Dev run

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home
mvn spring-boot:run
```

## Stop

Close the window, or `Ctrl+C` if launched from a terminal.

## Config

```bash
java -jar target/project-hub-desktop-1.0.0.jar --projecthub.root=/path/to/repos
```
