#!/usr/bin/env bash
set -euo pipefail
if [[ -f /etc/systemd/system/nightguard-system.service ]]; then echo 'Remova primeiro a proteção pré-login com scripts/uninstall-system-guard.sh.'; exit 1; fi
DATA=${XDG_DATA_HOME:-$HOME/.local/share}; CFG=${XDG_CONFIG_HOME:-$HOME/.config}
if [[ ${1:-} != --yes ]]; then read -r -p 'Remover NightGuard, serviços e atalhos, preservando suas configurações? Digite REMOVER: ' reply; [[ $reply == REMOVER ]] || exit 1; fi
if [[ -x "$DATA/nightguard/bin/nightguard" ]]; then "$DATA/nightguard/bin/nightguard" --disable; fi
if [[ ${NIGHTGUARD_TEST_INSTALL:-0} != 1 ]]; then
 systemctl --user stop nightguard-ui.service
 systemctl --user disable --now nightguard-watch.timer nightguard-shutdown.timer nightguard-warning-{1200,600,300,30}.timer
fi
python3 - "$HOME" "$DATA" "$CFG" <<'PY'
import pathlib,shutil,sys
home,data,cfg=map(pathlib.Path,sys.argv[1:])
units=home/'.config/systemd/user'
names=['watch','shutdown','warning-1200','warning-600','warning-300','warning-30']
for name in names:
 for ext in ['service','timer']:(units/f'nightguard-{name}.{ext}').unlink(missing_ok=True)
(units/'nightguard-ui.service').unlink(missing_ok=True)
for path in [data/'applications/nightguard.desktop',cfg/'autostart/nightguard.desktop',data/'icons/hicolor/scalable/apps/nightguard.svg']:path.unlink(missing_ok=True)
if (data/'nightguard').exists():shutil.rmtree(data/'nightguard')
PY
if [[ ${NIGHTGUARD_TEST_INSTALL:-0} != 1 ]]; then systemctl --user daemon-reload; fi
echo "NightGuard removido. Configurações preservadas em $CFG/nightguard."
