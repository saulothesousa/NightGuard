#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
if [[ ! -f "$ROOT/target/nightguard-1.0.0.jar" ]]; then "$ROOT/scripts/build.sh"; fi
exec "${NIGHTGUARD_JAVA:-java}" -Dnightguard.units="${NIGHTGUARD_UNITS:-$HOME/.config/systemd/user}" -Dnightguard.config="${NIGHTGUARD_CONFIG:-${XDG_CONFIG_HOME:-$HOME/.config}/nightguard}" ${NIGHTGUARD_JAVA_OPTS:-} --module-path "$ROOT/target/lib" --add-modules javafx.controls --enable-native-access=javafx.graphics -cp "$ROOT/target/nightguard-1.0.0.jar" nightguard.Main "$@"
