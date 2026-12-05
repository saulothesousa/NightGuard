#!/usr/bin/env python3
"""Gera arquivos de serviço e temporizador do usuário, sem ativar nenhuma unidade.

Recebe como argumentos o diretório de instalação, o diretório de configuração e a pasta
de unidades do systemd. Cria as unidades de monitoramento, desligamento, avisos e interface.
"""
import pathlib,sys
root, config, units=map(pathlib.Path,sys.argv[1:])
units.mkdir(parents=True,exist_ok=True)
exe=str(root/'bin/nightguard')
base=f'[Unit]\nDescription=NightGuard\n[Service]\nType=oneshot\nEnvironment="NIGHTGUARD_CONFIG={config}"\nExecStart="{exe}" '
for name,args in [('watch','--tick'),('shutdown','--scheduled'),('sleep','--sleep')]+[(f'warning-{n}',f'--warn {n}') for n in (1200,600,300,30)]:
 (units/f'nightguard-{name}.service').write_text(base+args+'\nTimeoutStartSec=30\nUMask=0077\n')
 if name!='watch':
  (units/f'nightguard-{name}.timer').write_text(f'[Unit]\nDescription=NightGuard (inativo até configuração)\n[Timer]\nOnCalendar=*-*-* 03:00:00\nAccuracySec=1s\nPersistent=false\n[Install]\nWantedBy=timers.target\n')
(units/'nightguard-watch.timer').write_text('[Unit]\nDescription=NightGuard recovery and boot guard\n[Timer]\nOnStartupSec=3s\nOnUnitInactiveSec=5s\nAccuracySec=1s\n[Install]\nWantedBy=timers.target\n')
(units/'nightguard-ui.service').write_text(f'[Unit]\nDescription=NightGuard graphical notifications\nAfter=graphical-session.target\nPartOf=graphical-session.target\nStartLimitIntervalSec=60\nStartLimitBurst=5\n[Service]\nType=simple\nEnvironment="NIGHTGUARD_CONFIG={config}"\nExecStart="{exe}" --background\nRestart=on-failure\nRestartSec=5s\nUMask=0077\n')
