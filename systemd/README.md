# Unidades systemd

As unidades são geradas pelo instalador com caminhos absolutos citados para o usuário selecionado. O gerador está em `scripts/generate-units.py`; exemplos validados estão nesta pasta em `example/`.

- nightguard-shutdown.timer/service: horário diário; revalida configuração antes de solicitar desligamento.
- nightguard-warning-{1200,600,300,30}.timer/service: quatro avisos.
- nightguard-watch.timer/service: checagem curta a cada cinco segundos para início no descanso, retomada e recuperação.
- nightguard-ui.service: interface oculta e receptor gráfico de avisos, integrado ao autostart KDE, sem root e com reinício em caso de falha.
- nightguard-system.timer/service (opcional, administrativo): proteção anterior à sessão, processo com UID do usuário, permissão Polkit específica de desligamento.

Os timers gerados inicialmente estão desativados. A interface grava os horários reais e habilita os timers somente após ativação explícita. Não copie os exemplos para o sistema: execute o instalador.
