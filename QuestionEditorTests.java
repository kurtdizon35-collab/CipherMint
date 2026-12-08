import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
public final class QuestionEditorTests {
 static int checks;
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;System.out.println("PASS "+message);}
 static void layout(Container p){p.doLayout();for(Component c:p.getComponents())if(c instanceof Container k)layout(k);}
 static void render(QuestionEditor p,String name)throws Exception{p.setSize(750,620);layout(p);BufferedImage image=new BufferedImage(750,620,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,750,620);p.printAll(g);g.dispose();ImageIO.write(image,"png",Path.of("out/previews",name+".png").toFile());}
 public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{
  ExamBankApp.style();List<Bank.Subject> subjects=List.of(new Bank.Subject("s","Programming","Year 3","2026"));
  QuestionEditor e=new QuestionEditor(subjects,null);check(!e.isValidQuestion(),"Empty question cannot save");
  e.topic.setText("Loops");e.prompt.setText("Which loop runs at least once?");
  for(int i=0;i<4;i++)e.options.get(i).setText("Option "+i);
  check(!e.isValidQuestion(),"Multiple choice requires a correct option");e.correct.get(3).doClick();check(e.isValidQuestion(),"Complete multiple choice can save");
  check(e.question().answer().equals("D"),"Correct option becomes stored answer letter");
  e.removeOption(0);check(e.question().answer().equals("C"),"Removing an earlier option preserves the correct answer");
  e.removeOption(2);check(!e.isValidQuestion(),"Removing correct option requires a new selection");
  e.correct.get(0).doClick();render(e,"question-editor-choice");
  e.type.setSelectedItem("True / false");check(!e.isValidQuestion(),"True false requires explicit answer");e.truth.setSelectedItem("False");check(e.question().answer().equals("False")&&e.question().options().isEmpty(),"True false stores no multiple-choice options");
  e.type.setSelectedItem("Short answer");e.alternatives.setText("PRIVATE alternative");check(!e.isValidQuestion(),"Alternatives alone cannot replace expected answer");e.shortAnswer.setText("PRIVATE expected");e.explanation.setText("PRIVATE note");
  check(e.isValidQuestion()&&!e.studentPreview().contains("PRIVATE"),"Student preview excludes teacher-only fields");
  Bank.Question shortQ=e.question();QuestionEditor reopened=new QuestionEditor(subjects,shortQ);check(reopened.question().equals(shortQ),"Short-answer alternatives survive reopening");
  e.type.setSelectedItem("Essay");e.essay.setText("PRIVATE model answer");e.criteria.setText("PRIVATE reasoning: 3 points");e.points.setValue(3);
  Bank.Question essay=e.question();check(new QuestionEditor(subjects,essay).question().equals(essay),"Essay marking criteria survive reopening");
  check(!e.studentPreview().contains("PRIVATE"),"Essay student preview excludes rubric and model answer");render(e,"question-editor-essay");
  ((JSpinner.DefaultEditor)e.points.getEditor()).getTextField().setText("0");check(!e.isValidQuestion(),"Invalid typed points block saving");
  for(Bank.Question q:ExamBankTests.sample().questions){QuestionEditor existing=new QuestionEditor(ExamBankTests.sample().subjects,q);check(existing.question().equals(q),"Existing "+q.type()+" reopens without changes");}
  System.out.println(checks+" question editor checks passed.");
 }catch(Exception ex){throw new RuntimeException(ex);}});}
}
