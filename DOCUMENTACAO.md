# Documentação de manutenção do NightGuard

## Como as peças conversam

```text
Main (--ui) -> MainWindow -> ConfigurationService -> SettingsManager + ScheduleManager
Main (--tick/--scheduled) -> GuardService -> GuardEngine -> ShutdownManager -> systemd/logind
Main (--sleep) -> GuardService -> SleepPlanManager -> ShutdownManager -> systemd/logind
systemd timers -> scripts/nightguard -> Main
```

O processo JavaFX só desenha a tela e edita configurações. O processo chamado pelos timers é curto e não carrega JavaFX. Portanto fechar a janela não cancela um desligamento já agendado.

## Pacote `nightguard`

`Main` é o ponto de entrada. Ele converte argumentos em uma das rotas: `--ui` abre a interface; `--tick` faz a checagem periódica; `--scheduled` trata o horário diário; `--warn N` gera aviso; `--sleep` executa o plano único; `--status`, `--init`, `--authorize`, `--disable` e `--sync` são comandos administrativos. Ele cria as dependências concretas uma vez e entrega a responsabilidade às classes abaixo.

## Pacote `config`

`Settings` é um `record` imutável da rotina diária. O construtor valida horários e a regra de que o desligamento real precisa de autorização. `defaults()` fornece 03:00–07:00 com desligamento normal; `withEnabled()` altera somente o estado da rotina; `withAuthorization()` registra autorização explícita.

`SettingsManager` é a única classe que lê/escreve `settings.properties`. `load()` interpreta e valida o arquivo; instalações antigas que tinham `force=true` sem `shutdownModeVersion=2` são migradas para desligamento normal. `save()` persiste todos os valores. `store()` grava em arquivo temporário e move de modo atômico. `lock()` impede que interface e timer atualizem o mesmo estado ao mesmo tempo. O `record Lock` fecha o lock e o canal automaticamente no `try-with-resources`.

## Pacote `core`

`TimeMonitor` contém a matemática de horários. `contains()` aceita tanto períodos no mesmo dia quanto intervalos que passam da meia-noite. `nextShutdown()` e `releaseAt()` calculam a próxima transição; `intervalKey()` cria uma chave estável para não repetir a espera no mesmo período.

`GuardEngine` não executa comandos nem acessa arquivos. `evaluate()` recebe a rotina, o instante atual, estado anterior e identificação da inicialização; devolve `Decision`, que diz se deve desligar, quanto falta e qual estado salvar. Essa separação permite testar data, reinicialização e horário de verão sem desligar o computador.

`CommandRunner` é uma interface de uma única função para executar comandos. `system()` é a implementação real. Nos testes ela é substituída por uma lista em memória.

`ShutdownManager` cria a solicitação final ao systemd. `shutdown()` é usado pela rotina diária; `shutdownTemporary()` pelo modo único. No modo **normal**, usa `systemctl --check-inhibitors=yes poweroff`: KDE e apps recebem o pedido para fechar, systemd sincroniza e desmonta volumes. No modo **imediato**, usa `--check-inhibitors=no`, ignorando pedidos de adiamento mas ainda mantendo a sequência de encerramento, sincronização e desmontagem do systemd. Nenhuma rota usa `poweroff --force`.

`ScheduleManager` escreve timers de usuário. `apply()` agenda rotina e avisos diários. `applySleepPlan()` gera `nightguard-sleep.timer` com data/hora absoluta e também inicia o watchdog. `cancelSleepPlan()` remove somente esse timer. `writeTimer()` faz horários diários; `writeAbsoluteTimer()` faz horário único.

`SleepPlan` representa o modo **Dormir por**: `shutdownAt` é quando será solicitada a parada; `releaseAt` é quando o descanso temporário acaba. `isBlocking()` informa se o computador deveria estar indisponível e `isExpired()` diz quando limpar o plano. `SleepPlanManager` persiste esse objeto em `sleep-plan.properties`, sem alterar a rotina diária.

`GuardService` é a ponte entre timer, estado e desligamento. `tick()` trata primeiro um plano temporário ativo e depois chama `GuardEngine` para a rotina diária. `sleepTick()` é chamado pelo timer único. `handleSleepPlan()` limpa plano expirado, agenda desligamento dentro do período e deixa o plano futuro aguardando. `warn()` produz os quatro avisos. `notice()` grava o aviso para a GUI, tenta acordar o receptor gráfico e tenta enviar notificação do KDE.

`ConfigurationService.save()` é uma transação de configuração: adquire lock, grava primeiro como desativado, atualiza os timers, limpa o estado anterior e só então marca como ativado. Se qualquer etapa falhar, tenta desligar os timers e deixa `enabled=false`.

## Pacote `ui` e `notification`

`MainWindow` constrói a tela principal. `draft()` lê os campos e cria uma cópia validada de `Settings`; `toggleProtection()` confirma autorização antes de ativar; `persist()` move a atualização para uma thread de fundo; `refresh()` atualiza relógio, status e avisos; `scheduleSleep()` abre o diálogo temporário e `persistSleepPlan()` salva/agende o plano. `cancelSleepPlan()` remove o arquivo do plano e para apenas `nightguard-sleep.timer`, sem mexer na rotina diária. `simulate()` e `stopSimulation()` exercitam avisos sem chamar `ShutdownManager`.

`SettingsWindow` é o menu de configurações padrão: espera pós-boot, avisos e modo normal/imediato. `SleepWindow` coleta os dois minutos do modo temporário e impede duração menor ou igual ao atraso. `CountdownWindow` mostra a contagem final. `NotificationManager` mostra avisos grandes e guarda as janelas de simulação para fechá-las juntas. O botão **Cancelar descanso temporário** chama `cancelSleepPlan()`; cancelar antes do horário remove o plano persistido e desativa seu timer, mas nunca desativa o agendamento diário.

## Scripts e unidades

`scripts/nightguard` é o lançador instalado. `run.sh` é o lançador de desenvolvimento. `build.sh` compila Maven. `install.sh` copia o runtime, cria atalho KDE e unidades de usuário; não ativa desligamento. `generate-units.py` materializa as unidades, incluindo `nightguard-sleep.service/timer`. `emergency-disable.sh` desativa a rotina. Os scripts de `system-guard` são opcionais e administrativos.

## Manutenção segura

1. Altere uma responsabilidade por vez e acrescente um teste no `CoreTest` para a regra nova.
2. Execute `mvn verify` antes de instalar.
3. Rode a simulação antes de ativar qualquer desligamento real.
4. Ao atualizar uma instalação existente, execute `scripts/install.sh --prebuilt`; isso mantém desligamentos desativados até a pessoa ativar novamente.
5. Nunca troque `systemctl poweroff` por `poweroff --force`: isso pode ignorar a desmontagem segura.
