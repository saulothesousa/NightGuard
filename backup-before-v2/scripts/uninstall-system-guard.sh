#!/usr/bin/env bash
set -euo pipefail
read -r -p 'Remover serviço pré-login e permissão de desligamento? Digite REMOVER: ' reply
[[ $reply == REMOVER ]] || exit 1
sudo systemctl disable --now nightguard-system.timer
sudo systemctl stop nightguard-system.service
# Lista fixa: não aceita caminhos ou comandos fornecidos pelo usuário.
sudo python3 - <<'PY'
from pathlib import Path
for p in ['/etc/systemd/system/nightguard-system.service','/etc/systemd/system/nightguard-system.timer','/etc/polkit-1/rules.d/49-nightguard.rules']:Path(p).unlink(missing_ok=True)
PY
sudo systemctl daemon-reload
echo 'Proteção pré-login removida. Configurações pessoais preservadas.'
