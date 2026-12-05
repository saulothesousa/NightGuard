package nightguard;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.prefs.Preferences;

/** Implementa uma interface Swing inicial para configurar e executar a proteção local. */
public final class Main {
    static final Color BG=new Color(13,18,30), CARD=new Color(23,31,47), TEXT=new Color(232,238,250), MUTED=new Color(155,169,193), GREEN=new Color(104,226,181);
    final Preferences prefs=Preferences.userNodeForPackage(Main.class);
    final JFrame frame=new JFrame("NightGuard · Seu descanso, protegido");
    final JLabel status=new JLabel(), countdown=new JLabel(), clock=new JLabel(), detail=new JLabel(), note=new JLabel();
    final JTextArea history=new JTextArea();
    final JSpinner start=spinner("23:00"), end=spinner("07:00");
    final JComboBox<String> action=new JComboBox<>(new String[]{"Somente aviso", "Bloquear sessão", "Desligar computador"});
    final JButton toggle=new JButton("Ativar proteção");
    TimeMonitor monitor; boolean armed=false, fired=false, previous=false; LocalDateTime lastTick;
    /** Monta a janela, carrega preferências e inicia o monitoramento periódico. */
    Main() {
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){/** Confirma o encerramento quando a proteção está ativa. */
            public void windowClosing(WindowEvent e){
            if(!armed || JOptionPane.showConfirmDialog(frame,"Fechar o NightGuard desativa o monitoramento. Continuar?","Proteção ativa",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION) {frame.dispose();System.exit(0);}
        }});
        JPanel root=new JPanel(new BorderLayout(24,24)); root.setBackground(BG);root.setBorder(new EmptyBorder(30,34,30,34));frame.setContentPane(root);
        JPanel heading=panel(new BorderLayout()); JPanel brand=panel(new GridLayout(2,1,0,7));brand.add(label("◐  NIGHTGUARD",28,TEXT));brand.add(label("Crie espaço para uma boa noite.",14,MUTED));heading.add(brand,BorderLayout.WEST);heading.add(clock,BorderLayout.EAST);root.add(heading,BorderLayout.NORTH);
        JPanel body=panel(new GridLayout(1,2,22,0));root.add(body);
        JPanel left=card();left.setLayout(new BoxLayout(left,BoxLayout.Y_AXIS));
        left.add(label("SUA PROTEÇÃO",12,MUTED));left.add(Box.createVerticalStrut(24));status.setFont(new Font("SansSerif",Font.BOLD,27));left.add(status);left.add(Box.createVerticalStrut(10));left.add(detail);left.add(Box.createVerticalStrut(30));countdown.setFont(new Font("Monospaced",Font.BOLD,40));countdown.setForeground(GREEN);left.add(countdown);left.add(label("até a próxima mudança de período",12,MUTED));left.add(Box.createVerticalStrut(28));
        note.setFont(new Font("SansSerif",Font.PLAIN,13));note.setForeground(MUTED);left.add(note);left.add(Box.createVerticalGlue());left.add(Box.createVerticalStrut(24));styleButton(toggle);toggle.setAlignmentX(0);left.add(toggle);body.add(left);
        JPanel right=card();right.setLayout(new BoxLayout(right,BoxLayout.Y_AXIS));right.add(label("Sua rotina de descanso",21,TEXT));right.add(Box.createVerticalStrut(8));right.add(label("Escolha quando desconectar e voltar.",13,MUTED));right.add(Box.createVerticalStrut(26));
        right.add(field("Início do descanso",start));right.add(Box.createVerticalStrut(18));right.add(field("Fim do descanso",end));right.add(Box.createVerticalStrut(18));right.add(field("Ao iniciar o descanso",action));right.add(Box.createVerticalStrut(24));JButton save=new JButton("Salvar rotina");styleButton(save);right.add(save);right.add(Box.createVerticalStrut(18));right.add(label("Horário local • todos os dias",12,MUTED));body.add(right);
        JPanel bottom=card();bottom.setLayout(new BorderLayout(0,12));bottom.add(label("Atividade recente",14,TEXT),BorderLayout.NORTH);history.setEditable(false);history.setFont(new Font("Monospaced",Font.PLAIN,12));history.setBackground(CARD);history.setForeground(MUTED);history.setRows(4);JScrollPane scroll=new JScrollPane(history);scroll.setBorder(null);bottom.add(scroll);root.add(bottom,BorderLayout.SOUTH);
        start.setValue(prefs.get("start","23:00"));end.setValue(prefs.get("end","07:00"));action.setSelectedIndex(Math.max(0,Math.min(2,prefs.getInt("action",0))));save.addActionListener(e->save());toggle.addActionListener(e->toggle());save();log("NightGuard iniciado. A proteção começa desativada.");new Timer(1000,e->tick()).start();tick();frame.setMinimumSize(new Dimension(780,660));frame.setSize(920,720);frame.setLocationRelativeTo(null);frame.setVisible(true);
    }
    /** Cria uma lista suspensa de horários para preencher um seletor Swing. */
    static JSpinner spinner(String value) {return new JSpinner(new SpinnerListModel(times(value)));}
    /** Gera todos os horários possíveis do dia no formato HH:mm. */
    static String[] times(String unused){String[] t=new String[1440];for(int i=0;i<t.length;i++)t[i]=String.format("%02d:%02d",i/60,i%60);return t;}
    /** Cria um painel transparente com o layout informado. */
    static JPanel panel(LayoutManager l){JPanel p=new JPanel(l);p.setOpaque(false);return p;}
    /** Cria um painel de conteúdo com cor e margens padronizadas. */
    static JPanel card(){JPanel p=new JPanel();p.setBackground(CARD);p.setBorder(new EmptyBorder(24,24,24,24));return p;}
    /** Cria um rótulo com texto, tamanho e cor definidos. */
    static JLabel label(String s,int size,Color c){JLabel l=new JLabel(s);l.setFont(new Font("SansSerif",Font.PLAIN,size));l.setForeground(c);return l;}
    /** Agrupa um título e um controle de formulário com estilo e dimensões comuns. */
    static JPanel field(String title,JComponent control){JPanel p=panel(new BorderLayout(0,8));p.add(label(title,13,MUTED),BorderLayout.NORTH);control.setFont(new Font("SansSerif",Font.PLAIN,17));control.setPreferredSize(new Dimension(220,37));p.add(control);p.setMaximumSize(new Dimension(800,65));p.setAlignmentX(0);return p;}
    /** Aplica o estilo visual padrão aos botões de ação. */
    static void styleButton(JButton b){b.setBackground(GREEN);b.setForeground(BG);b.setFont(new Font("SansSerif",Font.BOLD,14));b.setFocusPainted(false);b.setBorder(new EmptyBorder(13,24,13,24));}
    /** Valida e persiste a rotina e a ação escolhida pelo usuário. */
    void save(){try {start.commitEdit();end.commitEdit();TimeMonitor next=new TimeMonitor(LocalTime.parse(start.getValue().toString()),LocalTime.parse(end.getValue().toString()));if(armed){JOptionPane.showMessageDialog(frame,"Desative a proteção antes de alterar a rotina.");return;}monitor=next;prefs.put("start",start.getValue().toString());prefs.put("end",end.getValue().toString());prefs.putInt("action",action.getSelectedIndex());fired=false;log("Rotina salva: "+start.getValue()+" → "+end.getValue()+".");tick();}catch(Exception ex){JOptionPane.showMessageDialog(frame,"Use horários diferentes no formato HH:mm.");}}
    /** Alterna a proteção e habilita ou bloqueia a edição da rotina. */
    void toggle(){if(armed){armed=false;log("Proteção desativada.");}else{if(action.getSelectedIndex()>0 && JOptionPane.showConfirmDialog(frame,"Ação selecionada: "+action.getSelectedItem()+".\nSalve seu trabalho. A ação ocorrerá no início do próximo período.\nO monitoramento exige que este app permaneça aberto.\nAtivar?","Ativar NightGuard",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;armed=true;fired=monitor.estaBloqueado();log("Proteção ativada: "+action.getSelectedItem()+".");}start.setEnabled(!armed);end.setEnabled(!armed);action.setEnabled(!armed);toggle.setText(armed?"Desativar proteção":"Ativar proteção");tick();}
    /** Atualiza o relógio, o estado do intervalo e dispara a ação uma única vez por período. */
    void tick(){if(monitor==null)return;LocalDateTime now=LocalDateTime.now();boolean rest=monitor.contains(now.toLocalTime());clock.setText(now.format(DateTimeFormatter.ofPattern("HH:mm:ss")));clock.setForeground(MUTED);status.setText(armed?"Proteção ativa":"Proteção pausada");status.setForeground(armed?GREEN:TEXT);detail.setText(rest?"Agora é seu período de descanso":"Agora é seu período livre");detail.setForeground(MUTED);Duration d=Duration.between(now,monitor.nextChange(now));long secs=d.getSeconds();countdown.setText(String.format("%02d:%02d:%02d",secs/3600,secs/60%60,secs%60));note.setText(armed?"Monitoramento ativo enquanto o app estiver aberto.":"Ative a proteção para executar a rotina.");if(!rest)fired=false;if(armed&&rest&&!fired){fired=true;execute();}previous=rest;lastTick=now;}
    /** Exibe aviso e contagem regressiva antes de iniciar a ação de sistema escolhida. */
    void execute(){int selected=action.getSelectedIndex();log("Período de descanso iniciado.");if(selected==0){JOptionPane.showMessageDialog(frame,"Hora de descansar. Seu período de descanso começou.","NightGuard",JOptionPane.INFORMATION_MESSAGE);return;}final int[] remaining={60};JOptionPane pane=new JOptionPane("",JOptionPane.WARNING_MESSAGE,JOptionPane.DEFAULT_OPTION,null,new Object[]{"Cancelar ação"});JDialog dialog=pane.createDialog(frame,"NightGuard · ação agendada");Timer t=new Timer(1000,null);t.addActionListener(e->{pane.setMessage(action.getSelectedItem()+" em "+remaining[0]+" segundos.\nSalve seu trabalho ou cancele a ação.");if(remaining[0]--<=0){t.stop();dialog.dispose();runSystemAction(selected);}});pane.setMessage(action.getSelectedItem()+" em 60 segundos.\nSalve seu trabalho ou cancele a ação.");pane.addPropertyChangeListener(e->{if(JOptionPane.VALUE_PROPERTY.equals(e.getPropertyName())&&e.getNewValue()!=JOptionPane.UNINITIALIZED_VALUE){t.stop();dialog.dispose();log("Ação cancelada pelo usuário.");}});dialog.addWindowListener(new WindowAdapter(){/** Cancela a contagem regressiva se o diálogo for fechado pela janela. */
            public void windowClosing(WindowEvent e){t.stop();log("Ação cancelada pelo usuário.");}});t.start();dialog.setVisible(true);t.stop();}
    /** Executa o bloqueio de sessão ou desligamento em uma tarefa Swing fora da interface. */
    void runSystemAction(int selected){new SwingWorker<Integer,Void>(){String error="";/** Executa o comando de sistema em segundo plano e captura sua saída de erro. */
        protected Integer doInBackground() throws Exception {Process p=new ProcessBuilder(selected==1?new String[]{"loginctl","lock-session"}:new String[]{"systemctl","poweroff"}).redirectErrorStream(true).start();error=new String(p.getInputStream().readAllBytes());return p.waitFor();}/** Exibe o resultado do comando após o retorno à thread da interface. */
        protected void done(){try{if(get()!=0)throw new Exception(error);log("Ação enviada ao sistema.");}catch(Exception ex){log("O sistema não executou a ação.");JOptionPane.showMessageDialog(frame,"Não foi possível executar a ação.\n"+ex.getMessage(),"NightGuard",JOptionPane.ERROR_MESSAGE);}}}.execute();}
    /** Registra uma mensagem de atividade com horário na janela. */
    void log(String msg){history.append(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))+"  "+msg+"\n");history.setCaretPosition(history.getDocument().getLength());}
    /** Inicia a interface Swing na thread de eventos da biblioteca. */
    public static void main(String[] args){SwingUtilities.invokeLater(Main::new);}
}
