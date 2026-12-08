import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class ExamBankApp {
    static final Color NAV=BankTheme.FOREST, BG=BankTheme.BACKGROUND, INK=BankTheme.TEXT, MUTED=BankTheme.MUTED, TEAL=BankTheme.EMERALD, LINE=BankTheme.LINE;
    private final RecentBanks recentBanks=new RecentBanks(Path.of(".exam-bank","recent.properties"));
    private final Path bankFolder=Path.of("banks").toAbsolutePath().normalize();
    private CipherMintLogin loginScreen;
    private final Path database=Path.of("data","ciphermint.db").toAbsolutePath().normalize();
    private JFrame frame;
    private JPanel root, content;
    private Bank bank;
    private WorkspaceStore store;
    private String page="Dashboard";
    private boolean busy;
    private long lastAction=System.currentTimeMillis();
    private final javax.swing.Timer idle;
    private static final String[] TYPES={"Multiple choice","True / false","Short answer","Essay"}, LEVELS={"Easy","Medium","Hard"};
    public ExamBankApp() {
        idle=new javax.swing.Timer(1000,e->{
            if(bank!=null && !busy && System.currentTimeMillis()-lastAction>5*60*1000) {
                for(Window w:frame.getOwnedWindows()) if(w.isVisible()) w.dispose();
                lock();
            }
        });
    }
    public static void main(String[] args) { SwingUtilities.invokeLater(()->{ style(); new ExamBankApp().start(); }); }
    static void style() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch(Exception ignored) {}
        Font f=new Font("Segoe UI",Font.PLAIN,14);
        for(Object key:Collections.list(UIManager.getDefaults().keys()))if(UIManager.get(key) instanceof Font)UIManager.put(key,f);
        UIManager.put("Panel.background",BG);UIManager.put("OptionPane.background",BG);UIManager.put("Table.selectionBackground",new Color(222,241,238));UIManager.put("Table.selectionForeground",INK);
        UIManager.put("TextField.background",Color.WHITE);UIManager.put("PasswordField.background",Color.WHITE);
        UIManager.put("TextField.border",new CompoundBorder(new LineBorder(LINE),new EmptyBorder(7,9,7,9)));UIManager.put("PasswordField.border",new CompoundBorder(new LineBorder(LINE),new EmptyBorder(7,9,7,9)));
    }
    private void start() {
        frame=new JFrame("CipherMint · Confidential teaching workspace"); frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1060,730)); frame.setSize(1300,850); frame.setLocationRelativeTo(null);
        frame.addWindowListener(new WindowAdapter(){ @Override public void windowClosing(WindowEvent e) { if(!busy) { lock(); frame.dispose(); idle.stop(); } } });
        Toolkit.getDefaultToolkit().addAWTEventListener(e->{ if(e instanceof InputEvent && e.getSource() instanceof Component c && (SwingUtilities.getWindowAncestor(c)==frame || SwingUtilities.getWindowAncestor(c) instanceof Dialog)) lastAction=System.currentTimeMillis(); },AWTEvent.KEY_EVENT_MASK|AWTEvent.MOUSE_EVENT_MASK|AWTEvent.MOUSE_MOTION_EVENT_MASK);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e->busy && frame.isActive());
        showWelcome(); idle.start(); frame.setVisible(true);
    }
    private static JLabel label(String text,int size,Color color) { JLabel l=new JLabel(text); l.setFont(BankTheme.font(size,false)); l.setForeground(color); return l; }
    private static JLabel heading(String text,int size,Color color) { JLabel l=label(text,size,color); l.setFont(l.getFont().deriveFont(Font.BOLD)); return l; }
    private static final class StackPanel extends JPanel implements Scrollable {
        StackPanel() { setOpaque(false); setLayout(new BoxLayout(this,BoxLayout.Y_AXIS)); }
        @Override protected void addImpl(Component c,Object constraints,int index) { if(c instanceof JComponent j) j.setAlignmentX(0); super.addImpl(c,constraints,index); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction) { return 20; }
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction) { return Math.max(20,r.height-30); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return getParent()!=null && getPreferredSize().height<getParent().getHeight(); }
    }
    private static JPanel vertical() { return new StackPanel(); }
    private static JPanel row(Component... cs) { JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,10,6)); p.setOpaque(false); for(Component c:cs) p.add(c); return p; }
    private static JButton button(String text,Runnable action) { return BankTheme.button(text,false,action); }
    private static JButton primary(String text,Runnable action) { return BankTheme.button(text,true,action); }
    private static JPanel card() { return BankTheme.card(); }
    private static JTextArea area(String text,int rows) { JTextArea a=new JTextArea(text,rows,42); a.setLineWrap(true); a.setWrapStyleWord(true); a.setForeground(INK); a.setBorder(new EmptyBorder(8,8,8,8)); return a; }
    private static JScrollPane scroll(Component c) { JScrollPane s=new JScrollPane(c); if(c instanceof JTable t) s.setColumnHeaderView(t.getTableHeader()); s.setBorder(new LineBorder(LINE)); s.getVerticalScrollBar().setUnitIncrement(18); s.getViewport().setBackground(BG); return s; }
    private static void field(JPanel p,String name,Component c) { JLabel l=heading(name,13,INK); l.setAlignmentX(0); p.add(l); p.add(Box.createVerticalStrut(6)); c.setMaximumSize(new Dimension(1800,c instanceof JScrollPane?135:38)); if(c instanceof JComponent j) j.setAlignmentX(0); p.add(c); p.add(Box.createVerticalStrut(14)); }
    private void showWelcome() {
        if(loginScreen!=null) loginScreen.clearSecrets();
        loginScreen=new CipherMintLogin(new CipherMintLogin.Actions() {
            public void login(String username,char[] password) {
                authenticate("Signing in…",()->{ try { return CipherMintStore.login(database,username,password); } finally { Arrays.fill(password,'\0'); } });
            }
            public void register(String username,String name,char[] password) {
                authenticate("Creating your CipherMint account…",()->{ try { return CipherMintStore.register(database,username,name,password); } finally { Arrays.fill(password,'\0'); } });
            }
        });
        root=loginScreen; setRoot();
    }
    private void authenticate(String message,Callable<CipherMintStore.Opened> operation) {
        job(message,operation,opened->{
            store=opened.store(); bank=opened.bank(); loginScreen.clearSecrets(); page="Dashboard"; showWorkspace();
        },failure->loginScreen.showError(failure.getMessage()));
    }
    private void setRoot() {  if(frame!=null) { frame.setContentPane(root); frame.revalidate(); frame.repaint(); } }
    private void showWorkspace() {
        if(bank==null || store==null) { showWelcome(); return; }
        root=new JPanel(new BorderLayout()); root.setBackground(BG); JPanel nav=new WorkspaceDesign.GradientPanel(); nav.setBackground(NAV); nav.setPreferredSize(new Dimension(228,0)); nav.setBorder(new EmptyBorder(30,18,22,18));
        JPanel top=vertical(); top.add(heading("CipherMint",31,Color.WHITE)); top.add(Box.createVerticalStrut(8)); top.add(label("YOUR TEACHING STUDIO",10,new Color(167,225,198))); top.add(Box.createVerticalStrut(34));
        for(String name:List.of("Dashboard","Subjects","Question Bank","Exams","Secure Files","Backup & Settings")) {
            JButton b=button(name,()->{ page=name; showWorkspace(); }); b.putClientProperty("navigation",true); b.setHorizontalAlignment(SwingConstants.LEFT); b.setMaximumSize(new Dimension(210,44)); b.setAlignmentX(0);
            b.setBackground(name.equals(page)?BankTheme.EMERALD:NAV); b.setForeground(name.equals(page)?Color.WHITE:new Color(204,235,220)); b.setBorder(new EmptyBorder(12,14,12,14)); top.add(b); top.add(Box.createVerticalStrut(7));
        }
        nav.add(top,BorderLayout.NORTH); JPanel bottom=vertical(); bottom.add(label("PRIVATE WORKSPACE",11,new Color(167,225,198))); bottom.add(Box.createVerticalStrut(8)); bottom.add(label(shorten(bank.teacher,23),15,Color.WHITE)); bottom.add(Box.createVerticalStrut(17)); bottom.add(button("Sign Out / Lock",this::lock)); nav.add(bottom,BorderLayout.SOUTH); root.add(nav,BorderLayout.WEST);
        JPanel main=new JPanel(new BorderLayout(0,24)); main.setBackground(BG); main.setBorder(new EmptyBorder(30,32,20,32));
        JPanel header=new JPanel(new BorderLayout()); header.setOpaque(false); JPanel titles=vertical(); titles.add(label("WORKSPACE  /  "+page.toUpperCase(Locale.ROOT),11,MUTED)); titles.add(Box.createVerticalStrut(6)); titles.add(heading(page,30,INK)); header.add(titles); header.add(label("●  Encrypted storage",12,TEAL),BorderLayout.EAST); main.add(header,BorderLayout.NORTH);
        content=new WorkspaceDesign.RevealPanel(); content.setOpaque(false); main.add(content);
        main.add(label(store instanceof CipherMintStore sql?"Saved to SQLite  ·  @"+sql.username()+"  ·  Revision "+sql.revision()+"  ·  Auto-lock after 5 minutes":"Saved locally  ·  "+store.path().getFileName(),11,MUTED),BorderLayout.SOUTH); root.add(main);
        switch(page) { case "Subjects" -> subjects(); case "Question Bank" -> questions(); case "Exams" -> exams(); case "Secure Files" -> files(); case "Backup & Settings" -> settings(); default -> overview(); }
        setRoot();
    }
    private void overview() {
        JPanel stack=vertical(); JPanel hero=new WorkspaceDesign.GradientPanel(); hero.setBorder(new EmptyBorder(24,26,24,26)); JPanel text=vertical(); text.add(heading("Great Questions. Brilliant Exams.",27,Color.WHITE)); text.add(Box.createVerticalStrut(9)); text.add(label("Turn your ideas into exam-ready questions. Keep every answer secure.",13,new Color(193,233,215))); hero.add(text); JPanel heroActions=row(primary("+ Create Exam",()->editExam(null))); heroActions.setBorder(new EmptyBorder(12,0,0,0)); hero.add(heroActions,BorderLayout.SOUTH); hero.setMaximumSize(new Dimension(2000,165)); stack.add(hero); stack.add(Box.createVerticalStrut(20));
        JPanel stats=new JPanel(new GridLayout(1,4,14,0)); stats.setOpaque(false); stats.add(stat("SUBJECTS",bank.subjects.size())); stats.add(stat("QUESTIONS",bank.questions.size())); stats.add(stat("DRAFT EXAMS",bank.exams.stream().filter(e->e.status.equals("Draft")).count())); stats.add(stat("FINALIZED",bank.exams.stream().filter(e->e.status.equals("Finalized")).count())); stats.setMaximumSize(new Dimension(2000,110)); stack.add(stats); stack.add(Box.createVerticalStrut(24));
        JPanel lower=new JPanel(new GridLayout(1,2,18,0)); lower.setOpaque(false); JPanel flow=card(); JPanel steps=vertical(); steps.add(heading("From Question to Finished Exam",17,INK)); steps.add(Box.createVerticalStrut(22));
        for(String item:List.of("01   Create a subject","02   Add or import questions","03   Build and preview your exam","04   Finalize, then export both copies")) { steps.add(label(item,14,INK)); steps.add(Box.createVerticalStrut(20)); }
        flow.add(steps); flow.add(button(bank.subjects.isEmpty()?"+ Add first subject":"Go to question bank",()->{ if(bank.subjects.isEmpty()) editSubject(null); else { page="Question Bank"; showWorkspace(); } }),BorderLayout.SOUTH);
        JPanel recent=card(); recent.add(heading("Recent Activity",17,INK),BorderLayout.NORTH); JTextArea log=area(String.join("\n\n",bank.activity.stream().limit(7).toList()),10); log.setEditable(false); log.setFont(BankTheme.font(13,false)); recent.add(scroll(log)); lower.add(flow); lower.add(recent); stack.add(lower); JScrollPane overviewScroll=scroll(stack); overviewScroll.setBorder(null); content.add(overviewScroll);
    }
    private static JPanel stat(String title,long value) { JPanel p=card(); p.add(label(title,11,MUTED),BorderLayout.NORTH); p.add(heading(Long.toString(value),34,TEAL)); return p; }
    private void subjects() {
        List<Bank.Subject> list=new ArrayList<>(bank.subjects); JTable table=table(new String[]{"Subject","Grade / level","School year","Questions"},list.stream().map(s->new Object[]{s.name(),s.grade(),s.year(),bank.questions.stream().filter(q->q.subject().equals(s.id())).count()}).toList());
        content.add(toolbar("Organize questions and papers by teaching subject.",primary("+ Add Subject",()->editSubject(null))),BorderLayout.NORTH); content.add(listPanel(table,"No subjects yet. Add your first subject to get started.",list.isEmpty()));
        content.add(row(button("Edit Selected",()->{ int i=selected(table); if(i>=0) editSubject(list.get(i)); }),button("Delete Selected",()->{ int i=selected(table); if(i<0) return; Bank.Subject s=list.get(i); if(bank.questions.stream().anyMatch(q->q.subject().equals(s.id())) || bank.exams.stream().anyMatch(e->e.subject.equals(s.id())) || bank.files.stream().anyMatch(f->f.subject().equals(s.id()))) { error("Remove this subject's questions, exams, and files first."); return; } if(confirm("Delete this empty subject?")) change("Subject deleted",()->bank.subjects.remove(s)); })),BorderLayout.SOUTH);
    }
    private void editSubject(Bank.Subject old) {
        JTextField name=new JTextField(old==null?"":old.name(),30),grade=new JTextField(old==null?"":old.grade()),year=new JTextField(old==null?"":old.year()); JPanel f=vertical(); field(f,"Subject name",name); field(f,"Grade / level",grade); field(f,"School year",year);
        while(dialog(old==null?"Add Subject":"Edit Subject",f)) {
            if(bank==null) return; String n=name.getText().strip();
            if(n.isEmpty() || n.length()>100 || grade.getText().length()>80 || year.getText().length()>40) { error("Enter a subject name up to 100 characters, a grade up to 80, and a year up to 40."); continue; }
            if(bank.subjects.stream().anyMatch(s->s!=old && s.name().equalsIgnoreCase(n) && s.grade().equalsIgnoreCase(grade.getText().strip()))) { error("That subject and grade already exist."); continue; }
            if(old==null && bank.subjects.size()>=1000) { error("Subject limit reached (1,000)."); return; }
            Bank.Subject next=new Bank.Subject(old==null?Bank.id():old.id(),n,grade.getText().strip(),year.getText().strip());
            change(old==null?"Subject added":"Subject updated",()->{ if(old!=null) bank.subjects.set(bank.subjects.indexOf(old),next); else bank.subjects.add(next); }); return;
        }
    }
    private void questions() {
        JTextField search=new JTextField(20); search.setToolTipText("Search prompt, topic, or subject"); JComboBox<String> type=new JComboBox<>(withAll(TYPES)),level=new JComboBox<>(withAll(LEVELS));
        JPanel top=vertical(); top.add(row(primary("+ Add Question",()->editQuestion(null)),button("Import CSV",this::importCsv),button("CSV Template",this::csvTemplate))); top.add(row(label("Search",12,MUTED),search,label("Type",12,MUTED),type,label("Difficulty",12,MUTED),level)); content.add(top,BorderLayout.NORTH);
        List<Bank.Question> shown=new ArrayList<>(); JTable table=table(new String[]{"Question","Subject","Topic","Type","Difficulty","Pts"},List.of()); table.getColumnModel().getColumn(0).setPreferredWidth(330);
        Runnable update=()->{ shown.clear(); DefaultTableModel m=(DefaultTableModel)table.getModel(); m.setRowCount(0); String term=search.getText().strip().toLowerCase(Locale.ROOT);
            for(Bank.Question q:bank.questions) if((q.prompt()+" "+q.topic()+" "+bank.subjectName(q.subject())).toLowerCase(Locale.ROOT).contains(term) && (type.getSelectedIndex()==0 || q.type().equals(type.getSelectedItem())) && (level.getSelectedIndex()==0 || q.difficulty().equals(level.getSelectedItem()))) { shown.add(q); m.addRow(new Object[]{shorten(q.prompt(),90),bank.subjectName(q.subject()),q.topic(),q.type(),q.difficulty(),q.points()}); }
        }; watch(search,update); type.addActionListener(e->update.run()); level.addActionListener(e->update.run()); update.run();
        content.add(listPanel(table,"No questions yet. Add one or import the CSV template.",bank.questions.isEmpty()));
        content.add(row(button("Edit Selected",()->{ int i=selected(table); if(i>=0) editQuestion(shown.get(i)); }),button("Delete Selected",()->{ int i=selected(table); if(i>=0 && confirm("Delete this question from the bank? Existing exams keep their saved copies.")) change("Question deleted",()->bank.questions.remove(shown.get(i))); }),label("Exam copies stay unchanged when you edit a question.",12,MUTED)),BorderLayout.SOUTH);
    }
    private void editQuestion(Bank.Question old) {
        if(!requireSubject()) return;
        openQuestionEditor(old,new QuestionEditor(bank.subjects,old));
    }
    private void openQuestionEditor(Bank.Question old,QuestionEditor editor) {
        QuestionEditor.Result result=editor.showDialog(frame,old!=null);
        if(result==null || bank==null || busy) return;
        if(old==null && bank.questions.size()>=10000) {error("Question limit reached (10,000).");return;}
        Bank.Question question=result.question();
        job("Saving question…",()->{
            byte[] before=bank.encode();
            try {
                if(old==null) bank.questions.add(question);
                else {
                    int index=-1;for(int i=0;i<bank.questions.size();i++)if(bank.questions.get(i).id().equals(old.id())){index=i;break;}
                    if(index<0)throw new IllegalStateException("This question is no longer available.");
                    bank.questions.set(index,question);
                }
                bank.log(old==null?"Question added":"Question updated");store.save(bank);return true;
            } catch(Exception e) {bank=Bank.decode(before);throw e;}
            finally {Arrays.fill(before,(byte)0);}
        },ok->{
            showWorkspace();
            if(result.addAnother()) {
                QuestionEditor next=new QuestionEditor(bank.subjects,null);
                for(Bank.Subject subject:bank.subjects)if(subject.id().equals(question.subject()))next.subject.setSelectedItem(subject);
                next.topic.setText(question.topic());next.type.setSelectedItem(question.type());next.difficulty.setSelectedItem(question.difficulty());next.points.setValue(question.points());
                openQuestionEditor(null,next);
            }
        },failure->{showWorkspace();error(failure.getMessage());if(bank!=null)openQuestionEditor(old,editor);});
    }
    private void csvTemplate() {
        Path p=choose(true,"Save question import template","question-template.csv","csv"); if(p==null) return;
        job("Saving template…",()->{ BankStore.atomicWrite(p,QuestionCsv.template().getBytes(java.nio.charset.StandardCharsets.UTF_8),false); return p; },x->info("Template saved. Use | between multiple-choice options and A–F for the correct answer."));
    }
    private void importCsv() {
        if(!requireSubject()) return; JComboBox<Bank.Subject> sub=subjectBox(null); if(!dialog("Import Into Subject",sub) || bank==null) return;
        Path p=choose(false,"Import question CSV",null,"csv"); if(p==null || bank==null) return; String id=((Bank.Subject)sub.getSelectedItem()).id();
        job("Validating CSV…",()->{ if(Files.size(p)>2*1024*1024) throw new IOException("CSV limit is 2 MiB."); return QuestionCsv.parse(Files.readString(p),id); },list->{
            if(bank.questions.size()+list.size()>10000) { error("Import would exceed the 10,000-question bank limit."); return; }
            if(confirm("Import "+list.size()+" validated questions into "+bank.subjectName(id)+"?")) change("Imported "+list.size()+" questions",()->bank.questions.addAll(list));
        });
    }
    private void exams() {
        List<Bank.Exam> list=new ArrayList<>(bank.exams); JTable table=table(new String[]{"Exam title","Subject","Status","Questions","Points"},list.stream().map(e->new Object[]{e.title,bank.subjectName(e.subject),e.status,e.questions.size(),e.points()}).toList());
        JPanel examTop=vertical(); examTop.add(toolbar("Draft → Finalized → Archived",primary("+ Create Exam",()->editExam(null)))); JTextField search=new JTextField(24); JComboBox<String> status=new JComboBox<>(new String[]{"All statuses","Draft","Finalized","Archived"}); examTop.add(row(label("Search exams",12,MUTED),search,status)); Runnable filter=()->{ @SuppressWarnings("unchecked") TableRowSorter<DefaultTableModel> sorter=(TableRowSorter<DefaultTableModel>)table.getRowSorter(); sorter.setRowFilter(new RowFilter<DefaultTableModel,Integer>() { public boolean include(Entry<? extends DefaultTableModel,? extends Integer> entry) { return (entry.getStringValue(0)+" "+entry.getStringValue(1)).toLowerCase(Locale.ROOT).contains(search.getText().strip().toLowerCase(Locale.ROOT)) && (status.getSelectedIndex()==0 || entry.getStringValue(2).equals(status.getSelectedItem())); } }); }; watch(search,filter); status.addActionListener(e->filter.run()); content.add(examTop,BorderLayout.NORTH); content.add(listPanel(table,"No exams yet. Create an exam after adding questions.",list.isEmpty()));
        JPanel actions=vertical(); actions.add(row(button("Preview / Export",()->{ int i=selected(table); if(i>=0) preview(list.get(i)); }),button("Edit Draft",()->{ int i=selected(table); if(i>=0) { if(!list.get(i).status.equals("Draft")) error("Finalized and archived exams are read-only. Duplicate one to revise it."); else editExam(list.get(i)); } }),button("Finalize",()->{ int i=selected(table); if(i>=0) { Bank.Exam e=list.get(i); if(!e.status.equals("Draft")) { error("Only drafts can be finalized."); return; } if(e.questions.isEmpty()) { error("Add at least one question."); return; } if(confirm("Finalize this exam? Review it with Preview first. Further changes require a duplicate draft.")) change("Exam finalized",()->e.status="Finalized"); } })));
        actions.add(row(button("Duplicate as Draft",()->{ int i=selected(table); if(i>=0) { if(bank.exams.size()>=1000) { error("Exam limit reached (1,000)."); return; } change("Exam duplicated",()->bank.exams.add(list.get(i).copy())); } }),button("Archive",()->{ int i=selected(table); if(i>=0) { Bank.Exam e=list.get(i); if(!e.status.equals("Finalized")) { error("Only finalized exams can be archived."); return; } change("Exam archived",()->e.status="Archived"); } }),button("Delete",()->{ int i=selected(table); if(i>=0 && confirm("Permanently delete this exam? Exported copies are not affected.")) change("Exam deleted",()->bank.exams.remove(list.get(i))); }))); content.add(actions,BorderLayout.SOUTH);
    }
    private void editExam(Bank.Exam old) {
        if(!requireSubject()) return; if(bank.questions.isEmpty() && old==null) { error("Add questions to the question bank first."); return; }
        if(old==null && bank.exams.size()>=1000) { error("Exam limit reached (1,000)."); return; }
        JComboBox<Bank.Subject> sub=subjectBox(old==null?null:old.subject); sub.setEnabled(old==null); JTextField title=new JTextField(old==null?"":old.title,28); JTextArea instructions=area(old==null?"Read each question carefully. Show your work where required.":old.instructions,3);
        JTextField topic=new JTextField(12); JComboBox<String> level=new JComboBox<>(withAll(LEVELS)); JSpinner count=new JSpinner(new SpinnerNumberModel(10,1,500,1));
        DefaultListModel<Bank.Question> pool=new DefaultListModel<>(),chosen=new DefaultListModel<>(); if(old!=null) old.questions.forEach(chosen::addElement);
        JList<Bank.Question> available=new JList<>(pool),selected=new JList<>(chosen); available.setCellRenderer(new QuestionRenderer()); selected.setCellRenderer(new QuestionRenderer());
        JLabel totals=label("",13,TEAL); Runnable total=()->totals.setText(chosen.size()+" questions  ·  "+Collections.list(chosen.elements()).stream().mapToInt(Bank.Question::points).sum()+" points"); total.run();
        Runnable filter=()->{ pool.clear(); String id=((Bank.Subject)sub.getSelectedItem()).id(),term=topic.getText().strip().toLowerCase(Locale.ROOT); for(Bank.Question q:bank.questions) if(q.subject().equals(id) && q.topic().toLowerCase(Locale.ROOT).contains(term) && (level.getSelectedIndex()==0 || q.difficulty().equals(level.getSelectedItem()))) pool.addElement(q); };
        sub.addActionListener(e->{ chosen.clear(); filter.run(); total.run(); }); level.addActionListener(e->filter.run()); watch(topic,filter); filter.run();
        JPanel form=vertical(); field(form,"Exam title",title); field(form,"Subject",sub); field(form,"Instructions",scroll(instructions));
        JPanel lists=new JPanel(new GridLayout(1,2,14,0)); lists.setOpaque(false); JPanel left=new JPanel(new BorderLayout(5,5)),right=new JPanel(new BorderLayout(5,5)); left.setOpaque(false); right.setOpaque(false);
        left.add(label("AVAILABLE QUESTIONS",12,MUTED),BorderLayout.NORTH); left.add(scroll(available)); right.add(label("EXAM ORDER · SAVED COPIES",12,MUTED),BorderLayout.NORTH); right.add(scroll(selected)); lists.add(left); lists.add(right); lists.setPreferredSize(new Dimension(850,250));
        JPanel editor=new JPanel(new BorderLayout(8,8)); editor.setOpaque(false); editor.add(form,BorderLayout.NORTH); JPanel mid=new JPanel(new BorderLayout()); mid.setOpaque(false); mid.add(row(label("Topic filter",12,MUTED),topic,level),BorderLayout.NORTH); mid.add(lists); editor.add(mid);
        JPanel actions=vertical(); actions.add(row(button("Add Selected →",()->{ for(Bank.Question q:available.getSelectedValuesList()) if(Collections.list(chosen.elements()).stream().noneMatch(x->x.id().equals(q.id()))) chosen.addElement(q); total.run(); }),button("Remove",()->{ for(Bank.Question q:selected.getSelectedValuesList()) chosen.removeElement(q); total.run(); }),button("Move Up",()->move(selected,chosen,-1)),button("Move Down",()->move(selected,chosen,1))));
        actions.add(row(label("Random selection",12,MUTED),count,button("Replace Selection",()->{ try { count.commitEdit(); List<Bank.Question> picked=Bank.selectRandom(Collections.list(pool.elements()),(int)count.getValue(),new java.security.SecureRandom()); if(!chosen.isEmpty() && !confirm("Replace the current selection with random questions matching the filters?")) return; chosen.clear(); picked.forEach(chosen::addElement); total.run(); } catch(Exception e) { error(e.getMessage()); } }),totals)); editor.add(actions,BorderLayout.SOUTH);
        while(dialog(old==null?"Build a New Exam":"Edit Exam Draft",editor)) {
            if(bank==null) return;
            if(title.getText().isBlank() || title.getText().length()>180 || instructions.getText().length()>10000 || chosen.isEmpty() || chosen.size()>500) { error("Enter a title (up to 180 characters), instructions up to 10,000 characters, and select 1–500 questions."); continue; }
            Bank.Exam e=new Bank.Exam(); if(old!=null) e.id=old.id; e.title=title.getText().strip(); e.subject=((Bank.Subject)sub.getSelectedItem()).id(); e.instructions=instructions.getText().strip(); e.questions.addAll(Collections.list(chosen.elements()));
            change(old==null?"Exam draft created":"Exam draft updated",()->{ if(old==null) bank.exams.add(e); else bank.exams.set(bank.exams.indexOf(old),e); }); return;
        }
    }
    private static void move(JList<Bank.Question> list,DefaultListModel<Bank.Question> model,int delta) { int i=list.getSelectedIndex(),next=i+delta; if(i>=0 && next>=0 && next<model.size()) { Bank.Question q=model.remove(i); model.add(next,q); list.setSelectedIndex(next); } }
    private static final class QuestionRenderer extends DefaultListCellRenderer {
        @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus) {
            JLabel c=(JLabel)super.getListCellRendererComponent(list,value,index,selected,focus); Bank.Question q=(Bank.Question)value; c.setText((index+1)+". "+shorten(q.prompt(),45)+"  ["+q.points()+" pt]"); c.setBorder(new EmptyBorder(10,8,10,8)); c.setToolTipText(q.topic()+" · "+q.difficulty()); return c;
        }
    }
    private void preview(Bank.Exam exam) {
        JDialog d=new JDialog(frame,"Exam preview · "+exam.status,true); JPanel p=new JPanel(new BorderLayout(12,12)); p.setBorder(new EmptyBorder(20,20,20,20));
        JCheckBox answers=new JCheckBox("Show teacher answer key"); JTextArea preview=area(ExamPdf.preview(bank,exam,false),25); preview.setEditable(false); preview.setFont(BankTheme.font(14,false)); answers.addActionListener(e->preview.setText(ExamPdf.preview(bank,exam,answers.isSelected())));
        p.add(row(heading(exam.title,19,INK),answers),BorderLayout.NORTH); p.add(scroll(preview));
        JButton student=primary("Export Student PDF",()->{ d.dispose(); exportExam(exam,false); }),key=button("Export Answer Key PDF",()->{ d.dispose(); exportExam(exam,true); }); student.setEnabled(!exam.status.equals("Draft")); key.setEnabled(!exam.status.equals("Draft"));
        JPanel actions=vertical(); actions.add(label(exam.status.equals("Draft")?"Review this draft, then finalize it from the Exams page to export.":"Exported PDFs are unencrypted. Keep the teacher answer key private.",12,MUTED)); actions.add(row(student,key,button("Close",d::dispose))); p.add(actions,BorderLayout.SOUTH); d.setContentPane(p); d.setSize(850,740); d.setLocationRelativeTo(frame); d.setVisible(true); preview.setText("");
    }
    private void exportExam(Bank.Exam exam,boolean answers) {
        if(bank==null) return;
        if(!confirm(answers?"Export the confidential answer key as an UNENCRYPTED PDF? Anyone with the file can read the answers.":"Export a printable, UNENCRYPTED student PDF? It will not include the stored answers or explanations.")) return;
        Path path=choose(true,answers?"Export teacher answer key":"Export student exam",safeName(exam.title)+(answers?" - ANSWER KEY.pdf":" - Student.pdf"),"pdf"); if(path==null || bank==null) return;
        job("Creating PDF…",()->{ ExamPdf.export(path,bank,exam,answers); return path; },p->info("PDF saved to:\n"+p));
    }
    private void files() {
        List<Bank.Attachment> list=new ArrayList<>(bank.files); JTable table=table(new String[]{"Filename","Subject","Size"},list.stream().map(f->new Object[]{f.name(),bank.subjectName(f.subject()),String.format(Locale.ROOT,"%.1f KB",f.bytes().length/1024.0)}).toList());
        JPanel fileTop=vertical(); fileTop.add(toolbar("Encrypted attachments · up to 10 MiB each",primary("+ Attach File",this::attach))); fileTop.add(row(button("Import Encrypted Share",this::importSharedFile),button("Share Selected File",()->{int i=selected(table);if(i>=0)shareFile(list.get(i));}))); content.add(fileTop,BorderLayout.NORTH); content.add(listPanel(table,"No files yet. Attach an existing exam or reference document.",list.isEmpty()));
        content.add(row(button("Save Decrypted Copy",()->{ int i=selected(table); if(i<0) return; Bank.Attachment f=list.get(i); if(!confirm("Save an UNENCRYPTED copy? The exported file will be readable outside CipherMint.")) return; Path p=choose(true,"Save decrypted attachment",f.name(),null); if(p!=null && bank!=null) job("Exporting attachment…",()->{ BankStore.atomicWrite(p,f.bytes(),false); return p; },x->info("Decrypted copy saved.")); }),button("Remove Attachment",()->{ int i=selected(table); if(i>=0 && confirm("Remove this encrypted attachment? Your original file will remain unchanged.")) change("Attachment removed",()->bank.files.remove(list.get(i))); })),BorderLayout.SOUTH);
    }
    private void shareFile(Bank.Attachment attachment) {
        JPasswordField password=new JPasswordField(26),confirmPassword=new JPasswordField(26);
        JPanel form=vertical(); form.add(label("Create a separate sharing password; do not share your account password.",12,MUTED));
        field(form,"Sharing password (12–256 characters)",password);field(form,"Confirm sharing password",confirmPassword);
        char[] secret;
        while(true) {
            if(!dialog("Share One Encrypted File",form) || bank==null) {password.setText("");confirmPassword.setText("");return;}
            secret=password.getPassword();char[] confirmation=confirmPassword.getPassword();
            boolean valid=secret.length>=12 && secret.length<=256 && Arrays.equals(secret,confirmation);Arrays.fill(confirmation,'\0');
            if(valid)break;Arrays.fill(secret,'\0');error("Enter matching sharing passwords of 12–256 characters.");
        }
        password.setText("");confirmPassword.setText("");
        Path path=choose(true,"Save encrypted file to share","Shared file.cmshare","cmshare");
        if(path==null || bank==null) {Arrays.fill(secret,'\0');return;}
        final char[] sharePassword=secret;
        job("Encrypting shared file…",()->{try {SecureFileShare.exportFile(path,sharePassword,attachment);return path;}finally {Arrays.fill(sharePassword,'\0');}},saved->info("Encrypted share saved to:\n"+saved+"\n\nSend the .cmshare file to the recipient and provide the sharing password separately.\nIn Account B, open Secure Files → Import Encrypted Share.\nAnyone with this file and its sharing password can import it."));
    }
    private void importSharedFile() {
        if(!requireSubject())return;
        if(bank.files.size()>=1000){error("Attachment limit reached (1,000).");return;}
        Path path=choose(false,"Import encrypted shared file",null,"cmshare");if(path==null || bank==null)return;
        JComboBox<Bank.Subject> subject=subjectBox(null);JPasswordField password=new JPasswordField(26);
        JPanel form=vertical();field(form,"Save into subject",subject);field(form,"Sharing password from the sender",password);
        form.add(label("Adds one file. Your existing files and workspace remain unchanged.",12,MUTED));
        if(!dialog("Import Encrypted Share",form) || bank==null){password.setText("");return;}
        char[] secret=password.getPassword();password.setText("");String subjectId=((Bank.Subject)subject.getSelectedItem()).id();
        job("Importing encrypted file…",()->{
            Bank.Attachment imported=null;byte[] before=null;
            try {
                imported=SecureFileShare.read(path,secret,subjectId);before=bank.encode();
                bank.files.add(imported);bank.log("Encrypted shared file imported");store.save(bank);return true;
            }catch(Exception e){if(before!=null)bank=Bank.decode(before);if(imported!=null)Arrays.fill(imported.bytes(),(byte)0);throw e;}
            finally {Arrays.fill(secret,'\0');if(before!=null)Arrays.fill(before,(byte)0);}
        },ok->{showWorkspace();info("Shared file imported and encrypted in your account. Existing files were kept.");});
    }
    private void attach() {
        if(!requireSubject()) return; if(bank.files.size()>=1000) { error("Attachment limit reached (1,000)."); return; }
        JComboBox<Bank.Subject> sub=subjectBox(null); if(!dialog("Attach File to Subject",sub) || bank==null) return;
        Path path=choose(false,"Choose PDF, DOCX, TXT, PNG, or JPG",null,null); if(path==null || bank==null) return; String name=path.getFileName().toString(),extension=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        if(!List.of("pdf","docx","txt","png","jpg","jpeg").contains(extension)) { error("Supported attachments: PDF, DOCX, TXT, PNG, JPG, JPEG."); return; }
        String subject=((Bank.Subject)sub.getSelectedItem()).id();
        job("Reading attachment…",()->{ if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>10*1024*1024) throw new IOException("Choose a regular file up to 10 MiB."); return Files.readAllBytes(path); },bytes->{ if(bytes.length>10*1024*1024) { error("File exceeds 10 MiB."); return; } change("File attached",()->bank.files.add(new Bank.Attachment(Bank.id(),subject,name,bytes))); });
    }
    private void settings() {
        JPanel stack=vertical(),profile=card(); JPanel details=vertical(); details.add(heading("Your CipherMint Account",21,INK)); details.add(Box.createVerticalStrut(14)); details.add(label("Teacher: "+bank.teacher,15,INK));
        if(store instanceof CipherMintStore sql) { details.add(Box.createVerticalStrut(8)); details.add(label("Username: "+sql.username()+"   ·   Saved revision: "+sql.revision(),14,TEAL)); }
        details.add(Box.createVerticalStrut(10)); JTextArea path=area("SQLite database: "+store.path(),2); path.setEditable(false); details.add(path); profile.add(details); profile.setMaximumSize(new Dimension(2000,200)); stack.add(profile); stack.add(Box.createVerticalStrut(18));
        JPanel backup=card(); JPanel text=vertical(); text.add(heading("Backup, Restore & Import",20,INK)); text.add(Box.createVerticalStrut(12));
        text.add(label("Export an encrypted copy of this account's workspace.",14,MUTED)); text.add(Box.createVerticalStrut(8)); text.add(label("Import an older .exambank file or restore a CipherMint backup.",14,MUTED));
        backup.add(text); backup.add(row(primary("Save Encrypted Backup",this::backup),button("Import / Restore Bank…",this::importBank)),BorderLayout.SOUTH); backup.setMaximumSize(new Dimension(2000,200)); stack.add(backup); stack.add(Box.createVerticalStrut(18));
        JPanel security=card(); JTextArea note=area("SAVING & PRIVACY\n\nAccepted changes save automatically to SQLite. A transaction commits the complete encrypted workspace before the app reports success. Account usernames and password hashes are stored separately; questions, answers, exams, filenames, and attachments are encrypted.\n\nSign out to close your session. The app also signs out after five minutes without activity. Exported PDFs and attachment copies are unencrypted.\n\nAccounts are local to this database, with separate private workspaces. There is no cloud sync or password recovery. New account registration does not unlock another account's data. Keep your password and an encrypted backup safe.",10); note.setEditable(false); note.setFont(BankTheme.font(14,false)); security.add(note); stack.add(security); content.add(scroll(stack));
    }
    private void backup() {
        Path p=choose(true,"Save CipherMint encrypted backup","CipherMint backup.exambank","exambank");
        if(p!=null && bank!=null) job("Saving encrypted backup…",()->{ store.backup(p); return p; },x->info("Backup saved. Restore it from Backup & Settings after signing in. It uses the password of the account that exported it."));
    }
    private void importBank() {
        Path path=choose(false,"Import an encrypted .exambank file",null,"exambank"); if(path==null || bank==null) return;
        JPasswordField input=new JPasswordField(30); JPanel form=vertical(); field(form,"Password used to encrypt this file",input);
        if(!dialog("Unlock Backup for Import",form) || bank==null) { input.setText(""); return; }
        char[] password=input.getPassword(); input.setText("");
        job("Checking encrypted bank…",()->{ try { return CipherMintStore.readLegacy(path,password); } finally { Arrays.fill(password,'\0'); } },imported->{
            if(bank==null) return;
            String summary="Import "+imported.subjects.size()+" subjects, "+imported.questions.size()+" questions, "+imported.exams.size()+" exams and "+imported.files.size()+" attachments?\n\nThis REPLACES the current account's workspace. Export a backup first if you want to keep it.\nThe source file and your account credentials will remain unchanged.";
            if(confirm(summary) && bank!=null) { String teacher=bank.teacher; change("Encrypted bank imported",()->{ bank=imported; bank.teacher=teacher; }); }
        });
    }
    private boolean requireSubject() { if(bank.subjects.isEmpty()) { error("Create a subject first so your content has a home."); page="Subjects"; showWorkspace(); return false; } return true; }
    private JComboBox<Bank.Subject> subjectBox(String id) { JComboBox<Bank.Subject> box=new JComboBox<>(bank.subjects.toArray(Bank.Subject[]::new)); if(id!=null) for(int i=0;i<box.getItemCount();i++) if(box.getItemAt(i).id().equals(id)) box.setSelectedIndex(i); return box; }
    private static String[] withAll(String[] entries) { String[] all=new String[entries.length+1]; all[0]="All"; System.arraycopy(entries,0,all,1,entries.length); return all; }
    private static void watch(JTextField field,Runnable r) { field.getDocument().addDocumentListener(new DocumentListener(){ public void insertUpdate(DocumentEvent e){r.run();} public void removeUpdate(DocumentEvent e){r.run();} public void changedUpdate(DocumentEvent e){r.run();} }); }
    private static JPanel toolbar(String help,JButton action) { JPanel p=new JPanel(new BorderLayout(12,8)); p.setOpaque(false); p.add(label(help,13,MUTED)); p.add(action,BorderLayout.EAST); return p; }
    private static JTable table(String[] columns,List<Object[]> rows) {
        DefaultTableModel model=new DefaultTableModel(columns,0){
            @Override public boolean isCellEditable(int row,int col) { return false; }
            @Override public Class<?> getColumnClass(int col) { return getRowCount()>0 && getValueAt(0,col)!=null?getValueAt(0,col).getClass():Object.class; }
        };
        rows.forEach(model::addRow); JTable t=new JTable(model); t.setRowHeight(48); t.setShowVerticalLines(false); t.setGridColor(LINE); t.setBackground(BankTheme.SURFACE); t.setForeground(INK); t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); t.setAutoCreateRowSorter(true);
        DefaultTableCellRenderer cell=new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col) {
                JLabel l=(JLabel)super.getTableCellRendererComponent(table,value,selected,focus,row,col); l.setBorder(new EmptyBorder(0,12,0,12)); l.setHorizontalAlignment(value instanceof Number?SwingConstants.RIGHT:SwingConstants.LEFT); l.setToolTipText(String.valueOf(value)); if(!selected) l.setBackground(row%2==0?BankTheme.SURFACE:Color.decode("#F5F9F7")); return l;
            }
        };
        t.setDefaultRenderer(Object.class,cell); t.setDefaultRenderer(Number.class,cell);
        t.setFont(BankTheme.font(13,false)); t.setIntercellSpacing(new Dimension(0,1)); t.getTableHeader().setDefaultRenderer(WorkspaceDesign.headerRenderer()); t.getTableHeader().setFont(BankTheme.font(12,true)); t.getTableHeader().setBackground(new Color(220,245,232)); t.getTableHeader().setPreferredSize(new Dimension(100,40)); t.setFillsViewportHeight(true); return t;
    }
    private static Component listPanel(JTable table,String empty,boolean isEmpty) {
        return WorkspaceDesign.listPanel(table,empty);
    }
    private int selected(JTable t) { if(t.getSelectedRow()<0) { error("Select a row first."); return -1; } return t.convertRowIndexToModel(t.getSelectedRow()); }
    private boolean dialog(String title,Component content) {
        JDialog editor=new JDialog(frame,title,true);
        JPanel panel=card(); panel.setLayout(new BorderLayout(18,20));
        JPanel titlePanel=vertical(); titlePanel.add(label("CIPHERMINT / EDITOR",10,TEAL));
        titlePanel.add(Box.createVerticalStrut(6)); titlePanel.add(heading(title,23,INK));
        panel.add(titlePanel,BorderLayout.NORTH); panel.add(content);
        boolean[] accepted={false};
        JButton save=primary("Save & Continue",()->{accepted[0]=true; editor.dispose();});
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); actions.setOpaque(false);
        actions.add(button("Cancel",editor::dispose)); actions.add(save); panel.add(actions,BorderLayout.SOUTH);
        editor.setContentPane(panel); editor.getRootPane().setDefaultButton(save);
        editor.getRootPane().registerKeyboardAction(e->editor.dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        editor.pack(); editor.setMinimumSize(new Dimension(Math.max(440,editor.getWidth()),editor.getHeight()));
        editor.setLocationRelativeTo(frame); editor.setVisible(true); return accepted[0];
    }
    private boolean confirm(String message) { return JOptionPane.showConfirmDialog(frame,message,"Please confirm",JOptionPane.OK_CANCEL_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.OK_OPTION; }
    private void error(String message) { JOptionPane.showMessageDialog(frame,message==null?"The operation could not be completed.":message,"Unable to complete",JOptionPane.ERROR_MESSAGE); }
    private void info(String message) { JOptionPane.showMessageDialog(frame,message,"CipherMint",JOptionPane.INFORMATION_MESSAGE); }
    private Path choose(boolean save,String title,String filename,String extension) {
        Path directory=store!=null?store.path().getParent():recentBanks.read().stream().filter(Files::isRegularFile).map(Path::getParent).findFirst().orElse(Files.isDirectory(bankFolder)?bankFolder:bankFolder.getParent());
        Path p;
        if(!GraphicsEnvironment.isHeadless() && System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows")) {
            FileDialog chooser=new FileDialog(frame,title,save?FileDialog.SAVE:FileDialog.LOAD);
            chooser.setDirectory(directory.toString());
            if(filename!=null) chooser.setFile(filename); else if(extension!=null) chooser.setFile("*."+extension);
            chooser.setVisible(true); String selected=chooser.getFile(),folder=chooser.getDirectory(); chooser.dispose();
            if(selected==null || folder==null) return null; p=Path.of(folder,selected);
        } else {
            JFileChooser chooser=new JFileChooser(directory.toFile()); chooser.setDialogTitle(title);
            if(extension!=null) chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(extension.toUpperCase(Locale.ROOT)+" files",extension));
            if(filename!=null) chooser.setSelectedFile(new File(filename)); int result=save?chooser.showSaveDialog(frame):chooser.showOpenDialog(frame); if(result!=JFileChooser.APPROVE_OPTION) return null; p=chooser.getSelectedFile().toPath();
        }
        if(save && extension!=null && !p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("."+extension)) p=p.resolveSibling(p.getFileName()+"."+extension);
        if(save && Files.exists(p)) { error("Choose a new filename. Existing files will not be overwritten."); return null; } return p;
    }
    private void change(String event,Runnable mutation) {
        if(bank==null || busy) return;
        job("Saving encrypted changes…",()->{
            byte[] before=bank.encode();
            try { mutation.run(); bank.log(event); store.save(bank); return true; }
            catch(Exception e) { bank=Bank.decode(before); throw e; }
            finally { Arrays.fill(before,(byte)0); }
        },ok->showWorkspace());
    }
    private <T> void job(String message,Callable<T> work,Consumer<T> success) {
        job(message,work,success,failure->{ if(bank!=null) showWorkspace(); error(failure.getMessage()); });
    }
    private <T> void job(String message,Callable<T> work,Consumer<T> success,Consumer<Throwable> failure) {
        if(busy) return; busy=true;
        JPanel glass=new JPanel(new GridBagLayout()); glass.setBackground(BankTheme.OVERLAY); glass.add(heading(message,20,TEAL)); glass.addMouseListener(new MouseAdapter(){}); glass.addMouseMotionListener(new MouseMotionAdapter(){}); frame.setGlassPane(glass); glass.setVisible(true); glass.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }
            @Override protected void done() {
                busy=false; glass.setVisible(false); lastAction=System.currentTimeMillis();
                try { success.accept(get()); }
                catch(Exception e) { Throwable cause=e.getCause()==null?e:e.getCause(); failure.accept(cause); }
            }
        }.execute();
    }
    private void lock() {
        if(busy) return;
        if(store!=null) { try { store.close(); } catch(IOException e) { error("Bank locked, but its file lock could not be closed: "+e.getMessage()); } }
        if(bank!=null) for(Bank.Attachment f:bank.files) Arrays.fill(f.bytes(),(byte)0);
        bank=null; store=null; if(frame!=null) showWelcome();
    }
    private static String shorten(String s,int length) { String one=s.replace('\n',' '); return one.length()>length?one.substring(0,length-1)+"…":one; }
    private static String safeName(String s) { String result=s.replaceAll("[<>:\"/\\\\|?*\\p{Cntrl}]","_").strip(); return result.substring(0,Math.min(result.length(),80)); }
}
