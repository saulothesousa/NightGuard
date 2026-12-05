# NightGuard

Aplicativo desktop JavaFX para Fedora/KDE que programa um intervalo diário ou temporário de descanso. O systemd executa os desligamentos mesmo com a janela fechada. A entrega começa com desligamento automático desativado e no modo **Desligar normalmente**.

## Abrir agora

Requer Java 21 ou superior, Linux x86_64 e bibliotecas gráficas GTK. Testado neste computador com OpenJDK 27-ea. O ZIP inclui o JAR compilado e JavaFX em `target/lib`.

```bash
cd ~/Documents/NightGuard
./scripts/run.sh
```

Na interface, escolha horários `HH:mm`, salve e use **Testar avisos · 2 minutos**. O teste mostra os quatro avisos em uma sequência acelerada, termina sem desligamento e pode ser interrompido. Não altera a configuração nem os timers da proteção real. Se já houver proteção real ativa, ela continuará funcionando durante a simulação.

## Instalar

A instalação muda arquivos fora do projeto e pede a confirmação `INSTALAR`. Não use sudo para a instalação normal. Ela preserva horários e preferências em atualizações, mas desativa a proteção durante a instalação para evitar desligamentos inesperados.

```bash
./scripts/install.sh
```

O instalador compila e testa com Maven. Se Maven não existir, `build.sh` baixa uma cópia local do Maven Central e verifica SHA-512; não instala pacotes de sistema. Para usar os binários já compilados sem baixar dependências:

```bash
./scripts/install.sh --prebuilt
```

Dependências do Fedora, se faltarem: Java 21+, Python 3, GTK3, systemd, curl e tar para a compilação; `notify-send` (libnotify) é recomendado. O script informa dependências ausentes. Para instalar pacotes administrativos, autorize e execute `sudo dnf install java-25-openjdk-devel python3 gtk3 libnotify curl tar`. Este comando não é executado automaticamente.

A instalação cria:

- `~/.local/share/nightguard/`: executável, JAR e JavaFX.
- `~/.local/share/applications/nightguard.desktop`: atalho no menu KDE.
- `~/.config/autostart/nightguard.desktop`: integração com a sessão gráfica.
- `~/.config/systemd/user/nightguard-*.service` e `*.timer`: agendamento e recuperação.
- `~/.config/nightguard/settings.properties`: configuração persistente.

Abra **NightGuard** no menu. Escolha horários, salve e clique **Ativar desligamento automático**. A primeira ativação pede autorização explícita para desligamentos reais. Ao ativar dentro do intervalo bloqueado, o tempo de espera configurado será aplicado. Fechar a janela encerra a interface e não desativa os timers. Na próxima notificação, o serviço pode abrir o receptor gráfico em segundo plano para apresentar o aviso. **Desativar desligamento automático** salva o estado desativado e interrompe/desabilita os timers. Uma solicitação de desligamento já entregue ao logind pode não ser cancelável; desative antes do fim da contagem.

## Antes do login e após reinicialização

A instalação normal é por usuário: os serviços iniciam com a sessão. Ela não consegue impor restrições antes do primeiro login, nem garantir permissão de desligamento quando a política do sistema a recusar. Para cumprir a proteção também antes do login, há um instalador administrativo separado:

```bash
./scripts/install-system-guard.sh
```

Ele exige a confirmação `SISTEMA` e sudo, cria um timer de sistema e uma regra Polkit limitada às três operações de desligamento do logind para seu usuário. Essa permissão vale inclusive sem sessão ativa; não concede permissão para administrar serviços nem executar comandos como root. O processo Java continua rodando com seu UID. A proteção é desativada durante essa instalação e precisa ser reativada pela interface.

O timer de sistema verifica a configuração a cada cinco segundos. Ao ligar durante o descanso, aguarda o tempo configurado e solicita o desligamento. Se uma sessão gráfica estiver disponível, o aviso e a contagem aparecem nela. **Não existe janela gráfica antes de haver sessão gráfica**; o mecanismo de desligamento funciona independentemente dela. Em horários normais, o timer diário da sessão dispara no horário, com precisão declarada de um segundo; a recuperação do serviço de sistema tem tolerância de alguns segundos.

Se a pasta pessoal for criptografada e ainda não estiver montada, o serviço pré-login não terá acesso ao programa/configuração. Essa combinação precisa de validação e adaptação à instalação do Fedora. Não se trata de bloqueio de firmware, de senha ou de administração: o dono da conta pode desativar e remover a proteção.

## Rotina e avisos

- Início incluído, fim excluído. `22:00 → 06:00` funciona através da meia-noite. Horários iguais são rejeitados.
- Avisos de 20, 10 e 5 minutos: janela grande, centralizada e notificação crítica via `notify-send` quando disponível.
- Últimos 30 segundos: janela de contagem regressiva atualizada.
- Inicialização no descanso: espera de 0 a 3600 segundos; padrão 30. `0` é imediato; `60` é um minuto; `120` são dois minutos.
- Fechar um aviso real apenas o oculta; não cancela o agendamento.
- A tela principal sempre mostra a próxima ocorrência diária de desligamento. Durante o descanso também informa o horário de liberação.
- Mudanças de horário, retomadas e falhas são verificadas novamente pelo watchdog. Mudanças de fuso horário podem exigir salvar a rotina para atualizar os timers, porque o processo curto usa o fuso corrente do sistema.

O JavaFX 21 utiliza GTK/XWayland no Plasma Wayland. A posição, o foco e o pedido de ficar acima das demais janelas são controlados pelo compositor. Não há garantia de sobreposição a jogos em tela cheia; por isso há também notificação nativa crítica e desligamento independente da interface.

## Encerramento de aplicativos e armazenamento

Em **Configurações padrão**, o modo recomendado é **Desligar normalmente**: usa `systemctl --check-inhibitors=yes poweroff`, permite que KDE e aplicativos fechem suas janelas e pede que o systemd sincronize e desmonte os volumes antes de desligar. **Desligar imediatamente** usa `--check-inhibitors=no`: ignora pedidos de adiamento dos aplicativos, mas ainda usa o fluxo completo do systemd para encerrar serviços e desmontar o armazenamento. Nenhum modo usa `poweroff --force`, SIGKILL em massa ou corte direto de energia. Se houver um dispositivo ocupado, o modo normal pode adiar ou impedir o desligamento; isso protege os dados.

## Dormir por

O botão **Dormir por...** cria um plano único sem substituir sua rotina diária. Informe em quantos minutos o computador deve desligar e por quantos minutos o descanso deve ficar ativo, contando de agora. Exemplo: `20` e `120` solicita o desligamento em 20 minutos e mantém o período temporário ativo até completar 2 horas. O plano exige a mesma autorização explícita do desligamento automático e pode ser criado mesmo que a rotina diária esteja desligada.

Nenhuma solução de usuário garante que todos os impedimentos de firmware, hardware, kernel, múltiplas sessões ou política administrativa sejam superados. A autorização real do logind deve ser validada na sua sessão antes de depender do desligamento automático.

## Diagnóstico e emergência

```bash
~/.local/share/nightguard/bin/nightguard --status
systemctl --user list-timers 'nightguard-*'
journalctl --user -u 'nightguard-*' --since today
./scripts/emergency-disable.sh
```

A desativação de emergência grava `enabled=false` antes de interromper os timers. O guardião de sistema, se instalado, também respeita esse estado. Não remova nem edite os arquivos enquanto uma contagem de desligamento estiver terminando.

Se precisar recuperar o sistema por um TTY (`Ctrl+Alt+F3`) ou modo de recuperação, edite `~/.config/nightguard/settings.properties` e defina `enabled=false`. Alternativamente, desative o timer de sistema com `sudo systemctl disable --now nightguard-system.timer`, e depois os timers do usuário com `systemctl --user disable --now nightguard-{watch,shutdown,warning-1200,warning-600,warning-300,warning-30}.timer`. A configuração não é protegida contra edição pelo dono da conta, por design.

## Desinstalar

Se instalou o guardião de sistema, remova-o primeiro:

```bash
./scripts/uninstall-system-guard.sh
```

Depois:

```bash
./scripts/uninstall.sh
```

Os scripts removem somente componentes conhecidos do NightGuard. Configurações e logs pessoais não são apagados. Nenhuma remoção oculta de arquivos é feita.

## Compilar e testar

```bash
./scripts/build.sh
# Ou, com Maven instalado:
mvn verify
```

A compilação usa bytecode Java 21 e JavaFX 21.0.8. Testes JUnit não executam desligamentos: comandos são substituídos por um executor em memória. `target/surefire-reports` contém os resultados. Veja `VALIDACAO.md` para os testes realmente executados e os limites desta entrega.

## Arquitetura e POO

- **Settings** é um `record`: agrupa dados imutáveis e valida as invariantes de configuração.
- **SettingsManager** encapsula leitura/gravação atômica e locks de arquivos. Isso evita configurações parciais e instâncias concorrentes conflitantes.
- **TimeMonitor** representa o intervalo e calcula a próxima ocorrência. Mantém a ideia útil do código original, corrigindo o caso que cruza meia-noite.
- **GuardEngine** é lógica pura: recebe horário, configuração e estado, e devolve uma decisão. Não toca no sistema operacional; por isso pode ser testado com horários simulados.
- **GuardService** persiste o estado de inicialização, produz avisos e chama o mecanismo de desligamento quando a decisão permite.
- **ShutdownManager** conhece o comando permitido. A interface **CommandRunner** permite trocar o executor real por um falso nos testes (injeção de dependência).
- **ScheduleManager** gera e controla timers. O agendamento real pertence ao systemd; não depende de um loop Java permanente.
- **ConfigurationService** coordena a gravação e o recarregamento com falha segura: se houver erro, a proteção fica desativada.
- **MainWindow**, **SettingsWindow**, **CountdownWindow** e **NotificationManager** apresentam as telas. Operações de agendamento rodam fora da thread gráfica.
- **Main** seleciona entre interface e comandos headless. Assim, o processo do timer não carrega JavaFX.

Os originais inspecionados estão em `legacy/Main.java` e `legacy/TimeMonitor.java`. O erro original era a ausência de `;` em `package nightguard`. A primeira tentativa de interface Swing também está preservada em `legacy/initial-*`, apenas para histórico; a aplicação entregue usa JavaFX.

## Referências técnicas

[JavaFX/OpenJFX](https://openjfx.io/openjfx-docs/), [systemctl](https://www.freedesktop.org/software/systemd/man/latest/systemctl.html), [systemd.timer](https://www.freedesktop.org/software/systemd/man/latest/systemd.timer.html) e [Polkit](https://polkit.pages.freedesktop.org/polkit/polkit.8.html).
