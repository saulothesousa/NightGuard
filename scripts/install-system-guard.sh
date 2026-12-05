#!/usr/bin/env bash
# Opcional: proteção antes do login. Requer autorização administrativa explícita.
set -euo pipefail
[[ $(id -u) != 0 ]] || { echo 'Execute como usuário comum; o script solicitará sudo nas etapas necessárias.'; exit 1; }
APP=${XDG_DATA_HOME:-$HOME/.local/share}/nightguard/bin/nightguard
CONFIG=${XDG_CONFIG_HOME:-$HOME/.config}/nightguard
[[ -x "$APP" ]] || { echo 'Execute install.sh primeiro.'; exit 1; }
echo 'Esta opção instala um timer de sistema e concede APENAS permissão de desligamento do logind ao seu UID, inclusive sem sessão ativa.'
echo 'O serviço Java roda com seu UID, nunca como root. Nenhum desligamento real será ativado agora.'
read -r -p 'Autorizar alterações em /etc/systemd/system e /etc/polkit-1/rules.d? Digite SISTEMA: ' reply
[[ $reply == SISTEMA ]] || exit 1
"$APP" --disable
UID_VALUE=$(id -u)
TASK_TMP=$(mktemp -d)
trap 'python3 -c "import shutil,sys; shutil.rmtree(sys.argv[1])" "$TASK_TMP"' EXIT
python3 - "$APP" "$CONFIG" "$UID_VALUE" "$TASK_TMP" <<'PY'
import pathlib,sys,pwd,json
app,config,uid,dest=sys.argv[1:];dest=pathlib.Path(dest)
if any(c in app+config for c in ['%','"','\n','\\']):raise SystemExit('Caminho não suportado')
(dest/'nightguard-system.service').write_text(f'[Unit]\nDescription=NightGuard pre-login guard\nAfter=systemd-logind.service\n[Service]\nType=oneshot\nUser={uid}\nEnvironment="NIGHTGUARD_CONFIG={config}"\nExecStart="{app}" --tick\nTimeoutStartSec=30\nUMask=0077\nNoNewPrivileges=true\n')
(dest/'nightguard-system.timer').write_text('[Unit]\nDescription=NightGuard pre-login recovery timer\n[Timer]\nOnBootSec=5s\nOnUnitInactiveSec=5s\nAccuracySec=1s\n[Install]\nWantedBy=timers.target\n')
(dest/'49-nightguard.rules').write_text('polkit.addRule(function(action, subject) {\n  var allowed = ["org.freedesktop.login1.power-off", "org.freedesktop.login1.power-off-multiple-sessions", "org.freedesktop.login1.power-off-ignore-inhibit"];\n  if (subject.user === '+json.dumps(pwd.getpwuid(int(uid)).pw_name)+' && allowed.indexOf(action.id) >= 0) { return polkit.Result.YES; }\n});\n')
PY
sudo install -m 0644 "$TASK_TMP/nightguard-system.service" /etc/systemd/system/nightguard-system.service
sudo install -m 0644 "$TASK_TMP/nightguard-system.timer" /etc/systemd/system/nightguard-system.timer
sudo install -m 0644 "$TASK_TMP/49-nightguard.rules" /etc/polkit-1/rules.d/49-nightguard.rules
sudo systemctl daemon-reload
sudo systemctl enable --now nightguard-system.timer
echo 'Proteção pré-login instalada, mas desligamento desativado. Ative pela interface quando estiver pronto.'
echo 'Desinstalação administrativa: scripts/uninstall-system-guard.sh.'
