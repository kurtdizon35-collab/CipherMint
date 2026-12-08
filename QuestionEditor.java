import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

/** Type-aware question authoring, retaining the existing encrypted question format. */
final class QuestionEditor extends JPanel {
    static final String ALTERNATIVES="\n\nAccepted alternatives:\n", CRITERIA="\n\nScoring criteria:\n";
    final JComboBox<Bank.Subject> subject;
    final JTextField topic=new JTextField();
    final JComboBox<String> type=new JComboBox<>(new String[]{"Multiple choice","True / false","Short answer","Essay"});
    final JComboBox<String> difficulty=new JComboBox<>(new String[]{"Easy","Medium","Hard"});
    final JSpinner points=new JSpinner(new SpinnerNumberModel(1,1,100,1));
    final JTextArea prompt=textArea(4), shortAnswer=textArea(2), alternatives=textArea(2), essay=textArea(3), criteria=textArea(3), explanation=textArea(2);
    final JComboBox<String> truth=new JComboBox<>(new String[]{"Select an answer","True","False"});
    final List<JTextField> options=new ArrayList<>();
    final List<JRadioButton> correct=new ArrayList<>();
    final ButtonGroup correctGroup=new ButtonGroup();
    private final JPanel optionRows=column(), choicePanel=column(), answerCards=new JPanel(new CardLayout());
    private final JLabel topicError=errorLabel(), promptError=errorLabel(), optionError=errorLabel(), answerError=errorLabel(), pointsError=errorLabel(), notesError=errorLabel();
    private final JTextArea preview=textArea(9);
    private final JButton save=BankTheme.button("Save Question",true,()->{}), another=BankTheme.button("Save & Add Another",false,()->{});
    private final JButton addOption=BankTheme.button("+ Add Option",false,()->addOption(""));
    private boolean ready;
    private final String id;
    private JDialog dialog;
    private Result result;
    record Result(Bank.Question question,boolean addAnother) {}

    QuestionEditor(List<Bank.Subject> subjects,Bank.Question old) {
        super(new BorderLayout(16,16)); setOpaque(false); id=old==null?Bank.id():old.id();
        subject=new JComboBox<>(subjects.toArray(Bank.Subject[]::new));
        JPanel form=column(); form.setBorder(new EmptyBorder(4,4,12,12));
        section(form,"QUESTION DETAILS", "* Required. Topic groups related questions, e.g. Loops and conditional statements.");
        field(form,"Subject *",subject,null);field(form,"Topic *",topic,topicError);
        JPanel settings=new JPanel(new GridLayout(1,3,12,0)); settings.setOpaque(false);
        JPanel t=column(),d=column(),p=column(); field(t,"Question type *",type,null);field(d,"Difficulty *",difficulty,null);field(p,"Points (1–100) *",points,pointsError);settings.add(t);settings.add(d);settings.add(p);form.add(settings);
        section(form,"STUDENT-VISIBLE CONTENT", "Only the question and choices appear in the student preview.");
        field(form,"Question / statement *",new JScrollPane(prompt),promptError);
        field(choicePanel,"Answer options * · select the correct answer",optionRows,null);
        choicePanel.add(addOption); choicePanel.add(optionError); form.add(choicePanel);
        section(form,"TEACHER-ONLY ANSWERS", "Answers, marking criteria, and explanations are excluded from student exports.");
        JPanel mc=column(); mc.add(BankTheme.text("Choose the correct option using its circle above.",12,false,BankTheme.MUTED));
        JPanel tf=column();field(tf,"Correct answer *",truth,null);
        JPanel shortPanel=column();field(shortPanel,"Expected answer *",new JScrollPane(shortAnswer),null);field(shortPanel,"Accepted alternatives (optional) · one per line",new JScrollPane(alternatives),null);
        JPanel essayPanel=column();field(essayPanel,"Model answer / marking guide *",new JScrollPane(essay),null);field(essayPanel,"Scoring criteria (optional) · include points per criterion",new JScrollPane(criteria),null);
        answerCards.setOpaque(false);answerCards.add(mc,"Multiple choice");answerCards.add(tf,"True / false");answerCards.add(shortPanel,"Short answer");answerCards.add(essayPanel,"Essay");
        form.add(answerCards);form.add(answerError);field(form,"Explanation / teaching notes (optional)",new JScrollPane(explanation),notesError);
        JScrollPane scrolling=new JScrollPane(form);scrolling.setBorder(null);scrolling.getViewport().setBackground(BankTheme.SURFACE);scrolling.getVerticalScrollBar().setUnitIncrement(20);scrolling.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        JTabbedPane tabs=new JTabbedPane();tabs.addTab("Write Question",scrolling);
        JPanel previewPanel=new JPanel(new BorderLayout(12,12));previewPanel.setBackground(BankTheme.SURFACE);previewPanel.setBorder(new EmptyBorder(18,18,18,18));
        previewPanel.add(BankTheme.text("STUDENT PREVIEW · answers hidden",12,true,BankTheme.EMERALD),BorderLayout.NORTH);
        preview.setEditable(false);preview.setFocusable(false);previewPanel.add(new JScrollPane(preview));tabs.addTab("Student Preview",previewPanel);add(tabs);
        JPanel footer=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));footer.setOpaque(false);
        footer.add(BankTheme.button("Cancel",false,()->dialog.dispose()));footer.add(another);footer.add(save);add(footer,BorderLayout.SOUTH);
        save.addActionListener(e->submit(false));another.addActionListener(e->submit(true));
        for(javax.swing.text.JTextComponent input:List.of(topic,prompt,shortAnswer,alternatives,essay,criteria,explanation)) watch(input);
        watch(((JSpinner.DefaultEditor)points.getEditor()).getTextField());
        points.addChangeListener(e->refresh());truth.addActionListener(e->refresh());type.addActionListener(e->refresh());
        if(old!=null) {
            for(Bank.Subject s:subjects) if(s.id().equals(old.subject())) subject.setSelectedItem(s);
            topic.setText(old.topic());type.setSelectedItem(old.type());difficulty.setSelectedItem(old.difficulty());points.setValue(old.points());prompt.setText(old.prompt());explanation.setText(old.explanation());
            switch(old.type()) {
                case "Multiple choice" -> {for(String option:old.options().split("\\R")) addOption(option);int selected=old.answer().strip().toUpperCase(java.util.Locale.ROOT).charAt(0)-'A';if(selected>=0 && selected<correct.size()) correct.get(selected).setSelected(true);}
                case "True / false" -> truth.setSelectedIndex(old.answer().strip().equalsIgnoreCase("true")?1:2);
                case "Short answer" -> unpack(old.answer(),ALTERNATIVES,shortAnswer,alternatives);
                case "Essay" -> unpack(old.answer(),CRITERIA,essay,criteria);
            }
        }
        if(options.isEmpty()) {addOption("");addOption("");addOption("");addOption("");}
        ready=true;refresh();
    }
    private static void unpack(String value,String marker,JTextArea main,JTextArea extra) {int i=value.lastIndexOf(marker);main.setText(i<0?value:value.substring(0,i));if(i>=0)extra.setText(value.substring(i+marker.length()));}
    private static JTextArea textArea(int rows) {JTextArea a=new JTextArea(rows,35);a.setLineWrap(true);a.setWrapStyleWord(true);a.setFont(BankTheme.font(14,false));a.setBorder(new EmptyBorder(8,10,8,10));return a;}
    private static JPanel column(){JPanel p=new FormColumn();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
    private static final class FormColumn extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 20;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(20,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
        @Override protected void addImpl(Component c,Object constraints,int index){if(c instanceof JComponent j)j.setAlignmentX(0);super.addImpl(c,constraints,index);}
    }
    private static JLabel errorLabel(){JLabel l=BankTheme.text(" ",11,false,BankTheme.ERROR);return l;}
    private static void section(JPanel panel,String title,String hint){panel.add(Box.createVerticalStrut(14));panel.add(BankTheme.text(title,12,true,BankTheme.EMERALD));JTextArea h=textArea(2);h.setText(hint);h.setFont(BankTheme.font(12,false));h.setForeground(BankTheme.MUTED);h.setOpaque(false);h.setEditable(false);panel.add(h);}
    private static void field(JPanel panel,String title,JComponent input,JLabel error){panel.add(BankTheme.text(title,12,true,BankTheme.TEXT));panel.add(Box.createVerticalStrut(5));if(input instanceof JTextField f)BankTheme.input(f);panel.add(input);if(error!=null)panel.add(error);panel.add(Box.createVerticalStrut(12));}
    private void watch(javax.swing.text.JTextComponent c){c.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){refresh();}public void removeUpdate(DocumentEvent e){refresh();}public void changedUpdate(DocumentEvent e){refresh();}});}
    void addOption(String text){if(options.size()>=6)return;JTextField f=new JTextField(text);BankTheme.input(f);JRadioButton r=new JRadioButton();r.setOpaque(false);r.addActionListener(e->refresh());correctGroup.add(r);options.add(f);correct.add(r);watch(f);rebuildOptions();refresh();}
    void removeOption(int index){if(options.size()<=2)return;correctGroup.remove(correct.remove(index));options.remove(index);rebuildOptions();refresh();}
    private void rebuildOptions(){optionRows.removeAll();for(int i=0;i<options.size();i++){final int index=i;JPanel row=new JPanel(new BorderLayout(8,0));row.setOpaque(false);JRadioButton r=correct.get(i);r.setText(String.valueOf((char)('A'+i)));r.getAccessibleContext().setAccessibleName("Correct option "+r.getText());row.add(r,BorderLayout.WEST);row.add(options.get(i));JButton remove=BankTheme.button("Remove",false,()->removeOption(index));remove.setEnabled(options.size()>2);row.add(remove,BorderLayout.EAST);optionRows.add(row);optionRows.add(Box.createVerticalStrut(6));}addOption.setEnabled(options.size()<6);optionRows.revalidate();optionRows.repaint();}
    private int pointValue(){try {String value=((JSpinner.DefaultEditor)points.getEditor()).getTextField().getText().strip();if(!value.matches("[0-9]{1,3}"))return -1;int n=Integer.parseInt(value);return n>=1&&n<=100?n:-1;}catch(Exception e){return -1;}}
    private String answer(){return switch(type.getSelectedIndex()) {case 0 -> {String a="";for(int i=0;i<correct.size();i++)if(correct.get(i).isSelected())a=String.valueOf((char)('A'+i));yield a;}case 1 -> truth.getSelectedIndex()==0?"":truth.getSelectedItem().toString();case 2 -> shortAnswer.getText().strip()+(alternatives.getText().isBlank()?"":ALTERNATIVES+alternatives.getText().strip());default -> essay.getText().strip()+(criteria.getText().isBlank()?"":CRITERIA+criteria.getText().strip());};}
    Bank.Question question(){Bank.Question q=new Bank.Question(id,((Bank.Subject)subject.getSelectedItem()).id(),topic.getText().strip(),type.getSelectedItem().toString(),difficulty.getSelectedItem().toString(),pointValue(),prompt.getText().strip(),type.getSelectedIndex()==0?String.join("\n",options.stream().map(f->f.getText().strip()).toList()):"",answer(),explanation.getText().strip());Bank.validate(q);return q;}
    boolean isValidQuestion(){return save.isEnabled();}
    String studentPreview(){return preview.getText();}
    private void refresh(){if(!ready)return;
        int kind=type.getSelectedIndex();choicePanel.setVisible(kind==0);((CardLayout)answerCards.getLayout()).show(answerCards,type.getSelectedItem().toString());
        for(Component c:answerCards.getComponents())if(c.isVisible())answerCards.setPreferredSize(c.getPreferredSize());
        String topicIssue=topic.getText().isBlank()?"Enter a topic.":topic.getText().strip().length()>100?"Use at most 100 characters.":"";
        String promptIssue=prompt.getText().isBlank()?"Enter the question or statement.":prompt.getText().strip().length()>10000?"Use at most 10,000 characters.":"";
        String optionIssue="";if(kind==0){if(options.stream().anyMatch(f->f.getText().isBlank()))optionIssue="Fill every option or remove unused options.";else if(options.stream().anyMatch(f->f.getText().contains("\n")||f.getText().contains("\r")))optionIssue="Use one line per option.";else if(options.stream().mapToInt(f->f.getText().strip().length()+1).sum()>10001)optionIssue="Options must total at most 10,000 characters.";}
        boolean missing=kind==2?shortAnswer.getText().isBlank():kind==3?essay.getText().isBlank():answer().isBlank();
        String answerIssue=missing?(kind==0?"Select the correct option above.":kind==1?"Select True or False.":"Enter the expected answer or marking guide."):answer().length()>10000?"Answer and additional guidance must total at most 10,000 characters.":"";
        String pointIssue=pointValue()<1?"Enter a whole number from 1 to 100.":"";
        String noteIssue=explanation.getText().strip().length()>10000?"Use at most 10,000 characters.":"";
        topicError.setText(topicIssue);promptError.setText(promptIssue);optionError.setText(optionIssue);answerError.setText(answerIssue);pointsError.setText(pointIssue);notesError.setText(noteIssue);
        boolean valid=subject.getSelectedItem()!=null && (topicIssue+promptIssue+optionIssue+answerIssue+pointIssue+noteIssue).isEmpty();save.setEnabled(valid);another.setEnabled(valid);
        StringBuilder out=new StringBuilder();out.append(pointValue()>0?pointValue()+" point(s)\n\n":"").append(prompt.getText().isBlank()?"Your question will appear here.":prompt.getText()).append("\n\n");
        if(kind==0)for(int i=0;i<options.size();i++)out.append((char)('A'+i)).append(". ").append(options.get(i).getText()).append('\n');
        else if(kind==1)out.append("[ ] True     [ ] False");else out.append("________________________________________________\n\n________________________________________________");
        preview.setText(out.toString());preview.setCaretPosition(0);revalidate();
    }
    private void submit(boolean more){refresh();if(!save.isEnabled())return;try {result=new Result(question(),more);dialog.dispose();}catch(IllegalArgumentException e){answerError.setText(e.getMessage());}}
    Result showDialog(JFrame owner,boolean editing){result=null;dialog=new JDialog(owner,editing?"Edit Question":"Add Question",true);JPanel shell=BankTheme.card();shell.add(BankTheme.text(editing?"Edit Question":"Add Question",25,true,BankTheme.FOREST),BorderLayout.NORTH);shell.add(this);dialog.setContentPane(shell);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        Rectangle screen=owner.getGraphicsConfiguration().getBounds();Insets inset=Toolkit.getDefaultToolkit().getScreenInsets(owner.getGraphicsConfiguration());dialog.setSize(Math.min(820,screen.width-inset.left-inset.right-32),Math.min(810,screen.height-inset.top-inset.bottom-48));dialog.setLocationRelativeTo(owner);
        SwingUtilities.invokeLater(()->{topic.requestFocusInWindow();});dialog.setVisible(true);return result;}
}
