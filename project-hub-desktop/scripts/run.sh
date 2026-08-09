#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$DIR/.." && pwd)"

# Prefer JDK 17+
if [[ -z "${JAVA_HOME:-}" ]]; then
  if [[ -d /Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home ]]; then
    export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home
  elif command -v /usr/libexec/java_home >/dev/null 2>&1; then
    export JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null || /usr/libexec/java_home)"
  fi
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"

JAR="$ROOT/target/project-hub-desktop-1.0.0.jar"
if [[ ! -f "$JAR" ]]; then
  echo "Building standalone jar…"
  (cd "$ROOT" && mvn -q -DskipTests package)
fi

exec java -jar "$JAR" "$@"
