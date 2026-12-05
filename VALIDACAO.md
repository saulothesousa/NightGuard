# Validação da entrega — 24/10/2026

## Executado

- `mvn verify` com OpenJDK 27-ea: compilação Java 21, empacotamento e **22 testes JUnit aprovados**, sem falhas ou testes ignorados.
- Interface JavaFX iniciada neste Fedora, em sessão com Wayland/XWayland; renderização inspecionada em `interface.png`. Não houve erro de inicialização. Foram emitidos avisos ambientais de cache/dconf somente leitura e do OpenJDK EA; a renderização por software funcionou.
- Modo de simulação iniciado na interface; interrupção manual exercitada. A sequência completa foi também executada com o relógio de animação acelerado para QA: quatro avisos e tela final, encerramento sem comando real de desligamento. O botão normal conserva duração de dois minutos.
- Instalação, atualização e desinstalação em HOME isolado dentro do projeto, com `systemctl` substituído por um executor que rejeita poweroff/reboot. Configurações preservadas, proteção e autorização real desativadas, atalhos e unidades removidos na desinstalação.
- `systemd-analyze --user verify`: todas as unidades geradas passaram sem mensagens de erro.
- Sintaxe dos scripts Bash validada.

## Cobertura automatizada

Intervalos diurnos e noturnos; limites inclusivo/exclusivo; horários inválidos; persistência e arquivo inválido; espera de inicialização; espera zero; desligamento agendado; passagem pela meia-noite sem renovar indevidamente a espera; reinicialização; liberação durante a contagem; avanço/recuo do relógio; desativação; simulação sem execução real; comando de poweroff sem `--force`; quatro timers de aviso; cancelamento de todos os timers; erro de recarregamento deixando a proteção desativada; lock concorrente; horário de verão; transição normal detectada pelo watchdog; retomada no descanso.

Os testes usam dependências falsas para os comandos externos. Não foram instaladas regras Polkit nem habilitados serviços reais neste computador.

## Precisa de validação real após autorização

- Instalação no perfil verdadeiro e inicialização automática em uma nova sessão KDE.
- Permissões efetivas do logind para desligar, inclusive múltiplas sessões e processos que inibem o encerramento.
- Reinicialização física durante um intervalo bloqueado, suspensão/retomada real e relógio/fuso alterado no sistema.
- Instalação administrativa opcional, timer antes do login e regra Polkit.
- Comportamento do compositor sobre jogos em tela cheia e notificações nativas com Não Perturbe.
- Um desligamento real, somente depois de salvar o trabalho e autorizar esse teste.

A validação sintática das unidades não substitui execução no gerenciador de serviços real. A proteção depende de instalação e ativação explícitas; código compilado não significa que o sistema já esteja protegido.
