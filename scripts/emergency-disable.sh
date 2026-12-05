#!/usr/bin/env bash
set -euo pipefail
APP=${XDG_DATA_HOME:-$HOME/.local/share}/nightguard/bin/nightguard
if [[ -x "$APP" ]]; then "$APP" --disable; else "$(dirname -- "$0")/run.sh" --disable; fi
echo 'Proteção desativada e timers cancelados. Nenhum arquivo pessoal foi removido.'
