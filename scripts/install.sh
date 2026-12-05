#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
YES=false; PREBUILT=false
for arg in "$@"; do case "$arg" in --yes) YES=true;; --prebuilt) PREBUILT=true;; *) echo "Opção desconhecida: $arg"; exit 2;; esac; done
[[ $(id -u) != 0 ]] || { echo 'Execute como seu usuário, sem sudo. JavaFX nunca roda como root.'; exit 1; }
if ! $YES; then
 echo 'Instalação local: ~/.local/share/nightguard, menu KDE, ~/.config/systemd/user e autostart. Não habilita desligamento real.'
 read -r -p 'Digite INSTALAR para permitir essas alterações persistentes: ' reply
 [[ $reply == INSTALAR ]] || exit 1
fi
command -v python3 >/dev/null || { echo "Instale python3 para gerar as unidades."; exit 1; }
command -v java >/dev/null || { echo 'Java ausente. Autorize sudo dnf install java-25-openjdk-devel e execute novamente.'; exit 1; }
VERSION=$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -n1)
[[ ${VERSION:-0} -ge 21 ]] || { echo 'É necessário Java 21 ou superior.'; exit 1; }
if ! $PREBUILT; then "$ROOT/scripts/build.sh"; fi
[[ -f "$ROOT/target/nightguard-1.0.0.jar" && -d "$ROOT/target/lib" ]] || { echo 'Distribuição incompleta. Execute scripts/build.sh.'; exit 1; }
DATA=${XDG_DATA_HOME:-$HOME/.local/share}; CFG=${XDG_CONFIG_HOME:-$HOME/.config}; DEST="$DATA/nightguard"; UNITS="$HOME/.config/systemd/user"
# Os caminhos das unidades geradas são citados; rejeitar caracteres de expansão do systemd.
case "$DEST$CFG" in *'%'*|*'"'*|*$'\n'*|*'\\'*) echo 'Caminho não suportado para integração systemd.'; exit 1;; esac
mkdir -p "$DEST/bin" "$DEST/lib" "$UNITS" "$CFG/autostart" "$DATA/applications" "$DATA/icons/hicolor/scalable/apps"
if [[ -x "$DEST/bin/nightguard" ]]; then "$DEST/bin/nightguard" --disable; fi
cp "$ROOT/target/nightguard-1.0.0.jar" "$DEST/nightguard.jar"
cp "$ROOT/target/lib/"*.jar "$DEST/lib/"
cp "$ROOT/scripts/nightguard" "$DEST/bin/nightguard"
chmod +x "$DEST/bin/nightguard"
cp "$ROOT/src/main/resources/icons/nightguard.svg" "$DATA/icons/hicolor/scalable/apps/nightguard.svg"
export NIGHTGUARD_CONFIG="$CFG/nightguard"
"$DEST/bin/nightguard" --init
# Preserva horários e opções, mas sempre instala/atualiza com a proteção desativada.
"$DEST/bin/nightguard" --disable
python3 "$ROOT/scripts/generate-units.py" "$DEST" "$CFG/nightguard" "$UNITS"
cat > "$DEST/bin/nightguard-session" <<SESSION
#!/usr/bin/env bash
set -euo pipefail
systemctl --user import-environment DISPLAY WAYLAND_DISPLAY XAUTHORITY XDG_CURRENT_DESKTOP XDG_SESSION_TYPE
systemctl --user start nightguard-ui.service
SESSION
chmod +x "$DEST/bin/nightguard-session"
cat > "$DATA/applications/nightguard.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=NightGuard
Comment=Controle seu horário de descanso
Exec="$DEST/bin/nightguard" --ui
Icon=nightguard
Terminal=false
Categories=Utility;
DESKTOP
cat > "$CFG/autostart/nightguard.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=NightGuard
Exec="$DEST/bin/nightguard-session"
Icon=nightguard
Terminal=false
X-KDE-autostart-phase=2
DESKTOP
if [[ ${NIGHTGUARD_TEST_INSTALL:-0} != 1 ]]; then
 systemctl --user daemon-reload
 systemctl --user disable --now nightguard-watch.timer nightguard-shutdown.timer nightguard-warning-{1200,600,300,30}.timer
 systemctl --user import-environment DISPLAY WAYLAND_DISPLAY XAUTHORITY XDG_CURRENT_DESKTOP XDG_SESSION_TYPE
 systemctl --user start nightguard-ui.service
fi
printf '\nNightGuard instalado em %s\n' "$DEST"
echo 'Abra NightGuard no menu KDE. Configure e salve os horários. Ativar proteção pede autorização para desligamentos reais.'
echo 'Para desfazer: execute scripts/uninstall.sh. Para emergências: scripts/emergency-disable.sh.'
