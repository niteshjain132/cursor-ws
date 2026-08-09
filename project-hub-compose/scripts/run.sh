#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$DIR/.." && pwd)"

if [[ -z "${JAVA_HOME:-}" ]]; then
  if [[ -d /Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home ]]; then
    export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home
  fi
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"

cd "$ROOT"
if [[ ! -f ./gradlew ]]; then
  echo "Gradle wrapper missing — generating…"
  gradle wrapper --gradle-version 8.11.1
fi

exec ./gradlew run "$@"
