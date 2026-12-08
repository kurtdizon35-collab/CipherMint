import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.io.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public final class ExamBankTests {
    private static int checks;
    private static void check(boolean result,String label) { if(!result) throw new AssertionError(label); checks++; System.out.println("PASS " + label); }
    private interface Throwing { void run() throws Exception; }
    private static void rejects(Throwing work,String label) throws Exception { try { work.run(); } catch(Exception expected) { check(true,label); return; } throw new AssertionError("Expected rejection: "+label); }
    static Bank sample() {
        Bank b=new Bank(); b.teacher="Alex Rivera";
        b.subjects.add(new Bank.Subject("math","Mathematics","Grade 10","2026–2027")); b.subjects.add(new Bank.Subject("science","Science","Grade 10","2026–2027"));
        b.questions.add(new Bank.Question("q1","math","Algebra","Multiple choice","Easy",2,"Which value of x satisfies 2x + 4 = 12?","2\n4\n6\n8","B","Subtract four, then divide by two."));
        b.questions.add(new Bank.Question("q2","math","Geometry","True / false","Medium",1,"Every square is a rectangle.","","True","A square has four right angles."));
        b.questions.add(new Bank.Question("q3","math","Algebra","Short answer","Medium",3,"Solve for y: 3y − 9 = 18.","","y = 9","Add nine and divide by three."));
        b.questions.add(new Bank.Question("q4","math","Reasoning","Essay","Hard",5,"Explain how you can verify a solution to a linear equation.","","SECRET-MARKING-GUIDE: substitute and compare both sides.","Award points for a correct method and explanation."));
        Bank.Exam e=new Bank.Exam(); e.title="Quarter 1 · Mathematics"; e.subject="math"; e.instructions="Read each question carefully. Show your work for short-answer questions."; e.questions.addAll(b.questions); b.exams.add(e);
        b.files.add(new Bank.Attachment("f1","math","reference.txt","CONFIDENTIAL-ATTACHMENT".getBytes(StandardCharsets.UTF_8)));
        b.log("Subject added"); b.log("Imported 4 questions"); b.log("Exam draft created"); return b;
    }
    public static void main(String[] args) throws Exception {
        Path temp=Files.createTempDirectory(Path.of("out"),"test-bank-"); char[] password="Testing-only-passphrase-293!".toCharArray();
        try {
            Bank original=sample(); byte[] encoded=original.encode(); Bank restored=Bank.decode(encoded);
            check(restored.questions.equals(original.questions) && restored.exams.get(0).questions.equals(original.exams.get(0).questions),"Binary round trip preserves questions and exam snapshots");
            check(Arrays.equals(restored.files.get(0).bytes(),original.files.get(0).bytes()),"Attachment byte-for-byte round trip");
            rejects(()->Bank.decode(Arrays.copyOf(encoded,encoded.length-3)),"Truncated model rejected");
            byte[] extra=Arrays.copyOf(encoded,encoded.length+1); rejects(()->Bank.decode(extra),"Trailing model data rejected");
            Path bankPath=temp.resolve("private.exambank"),backup=temp.resolve("backup.exambank");
            byte[] first;
            try(BankStore store=BankStore.create(bankPath,password,original)) {
                first=Files.readAllBytes(bankPath);
                String raw=new String(first,StandardCharsets.ISO_8859_1);
                check(!raw.contains("SECRET-MARKING-GUIDE") && !raw.contains("Mathematics") && !raw.contains("CONFIDENTIAL-ATTACHMENT") && !raw.contains(original.teacher),"Stored file conceals metadata, answers, and attachment contents");
                rejects(()->BankStore.open(bankPath,password),"Concurrent open rejected");
                rejects(()->BankStore.create(bankPath,password,original),"Create does not overwrite existing bank");
                store.save(original); check(!Arrays.equals(first,Files.readAllBytes(bankPath)),"Each save uses a fresh encryption nonce");
                store.backup(backup); rejects(()->store.backup(backup),"Backup does not overwrite existing file");
                rejects(()->store.backup(bankPath),"Backup cannot replace active bank");
            }
            rejects(()->BankStore.open(bankPath,"incorrect password".toCharArray()),"Wrong password rejected");
            try(BankStore reopened=BankStore.open(bankPath,password).store()) { check(true,"File lock released after wrong password and close"); }
            BankStore.Opened backupOpen=BankStore.open(backup,password);
            try(BankStore ignored=backupOpen.store()) { check(backupOpen.bank().exams.get(0).questions.size()==4,"Encrypted backup restores exams"); }
            byte[] damaged=Files.readAllBytes(bankPath); damaged[damaged.length-1]^=1; Path bad=temp.resolve("damaged.exambank"); Files.write(bad,damaged);
            rejects(()->BankStore.open(bad,password),"Tampered ciphertext rejected");
            damaged=Files.readAllBytes(bankPath); damaged[25]^=1; Files.write(bad,damaged); rejects(()->BankStore.open(bad,password),"Tampered nonce rejected");
            Files.write(bad,new byte[20]); rejects(()->BankStore.open(bad,password),"Truncated encrypted file rejected");
            BankStore.Opened external=BankStore.open(bankPath,password);
            try(BankStore s=external.store()) { byte[] bytes=Files.readAllBytes(bankPath); bytes[40]^=1; Files.write(bankPath,bytes); rejects(()->s.save(external.bank()),"External modifications are not overwritten"); rejects(()->s.backup(temp.resolve("bad-backup.exambank")),"Externally changed bank is not backed up"); }
            rejects(()->BankStore.create(temp.resolve("short.exambank"),"short".toCharArray(),original),"Short master password rejected");
            check(QuestionCsv.parse(QuestionCsv.template(),"math").size()==2,"CSV template imports");
            String csv=QuestionCsv.HEADER+"\nAlgebra,Short answer,Easy,2,\"Line one, with comma\nLine two\",,\"A \"\"quoted\"\" answer\",Explanation\n";
            check(QuestionCsv.parse(csv,"math").get(0).answer().equals("A \"quoted\" answer"),"CSV handles quoted commas, newlines, and escaped quotes");
            rejects(()->QuestionCsv.parse(QuestionCsv.template()+"Algebra,Multiple choice,Easy,1,Invalid?,A|B,Z,\n","math"),"CSV rejects invalid answer atomically");
            rejects(()->QuestionCsv.parse(QuestionCsv.HEADER+"\n\"unterminated","math"),"CSV rejects malformed quotes");
            rejects(()->QuestionCsv.parse("wrong,header","math"),"CSV rejects unsupported headers");
            check(new HashSet<>(Bank.selectRandom(original.questions,4,new Random(1))).size()==4,"Random exam selection has no duplicates");
            rejects(()->Bank.selectRandom(original.questions,5,new Random(1)),"Random selection reports insufficient questions");
            Bank.Exam exam=original.exams.get(0); Bank.Question saved=exam.questions.get(0);
            original.questions.set(0,new Bank.Question(saved.id(),saved.subject(),saved.topic(),saved.type(),saved.difficulty(),saved.points(),"Changed question",saved.options(),saved.answer(),saved.explanation()));
            check(exam.questions.get(0).prompt().equals(saved.prompt()),"Question edits do not alter existing exam snapshots");
            exam.status="Finalized"; Bank.Exam copy=exam.copy(); copy.questions.remove(0);
            check(copy.status.equals("Draft") && !copy.id.equals(exam.id) && exam.questions.size()==4,"Duplicate is an independent draft");
            String student=ExamPdf.preview(original,exam,false),teacher=ExamPdf.preview(original,exam,true);
            check(!student.contains("SECRET-MARKING-GUIDE") && !student.contains(saved.explanation()) && teacher.contains("SECRET-MARKING-GUIDE"),"Student export excludes answers and explanations");
            Path studentPdf=temp.resolve("student.pdf"),keyPdf=temp.resolve("teacher.pdf"); ExamPdf.export(studentPdf,original,exam,false); ExamPdf.export(keyPdf,original,exam,true);
            check(Files.readString(studentPdf,StandardCharsets.ISO_8859_1).startsWith("%PDF-1.4"),"Student PDF generated");
            rejects(()->ExamPdf.export(studentPdf,original,exam,false),"PDF export does not overwrite existing files");
            rejects(()->ExamPdf.export(temp.resolve("draft.pdf"),original,copy,false),"Draft exam export blocked");
            Files.createDirectories(Path.of("out","previews"));
            Files.copy(studentPdf,Path.of("out","previews","student.pdf"),StandardCopyOption.REPLACE_EXISTING); Files.copy(keyPdf,Path.of("out","previews","answer-key.pdf"),StandardCopyOption.REPLACE_EXISTING);
            RecentBanks history=new RecentBanks(temp.resolve("navigation/history.properties")); history.remember(backup); history.remember(bankPath); history.remember(backup);
            check(history.read().equals(List.of(backup.toAbsolutePath(),bankPath.toAbsolutePath())),"Recent banks persist newest first and remove duplicates");
            check(!Files.readString(temp.resolve("navigation/history.properties")).contains("Testing-only"),"Navigation history contains locations, not passwords");
            check(RecentBanks.discover(List.of(temp,temp)).stream().filter(p->p.equals(backup.toAbsolutePath())).count()==1,"Bank discovery finds files without duplicate results");
            rejects(()->RecentBanks.target(temp,"../escape"),"Bank name cannot traverse folders");
            rejects(()->RecentBanks.target(temp,"CON"),"Reserved Windows bank name rejected");
            check(RecentBanks.target(temp,"Lesson.exambank").getFileName().toString().equals("Lesson.exambank"),"Bank naming does not duplicate extension");
            renderUi(temp,password);
            System.out.println("\n"+checks+" checks passed. Preview PDFs and screen renders: out/previews");
        } finally {
            Arrays.fill(password,'\0');
            try(var paths=Files.walk(temp)) { for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); }
        }
    }
    private static void renderUi(Path temp,char[] password) throws Exception {
        Bank b=sample(); try(BankStore store=BankStore.create(temp.resolve("ui.exambank"),password,b)) {
            SwingUtilities.invokeAndWait(()->{
                try {
                    ExamBankApp.style(); ExamBankApp app=new ExamBankApp(); call(app,"showWelcome"); render((JPanel)get(app,"root"),"welcome",1300,810);
                    call(app,"showWorkspace"); check(get(app,"root") instanceof CipherMintLogin,"Unauthenticated app cannot show the workspace");
                    java.util.List<String> authCalls=new ArrayList<>();
                    CipherMintLogin login=new CipherMintLogin(new CipherMintLogin.Actions(){ public void login(String u,char[] p){authCalls.add("login:"+u); Arrays.fill(p,'\0');} public void register(String u,String n,char[] p){authCalls.add("register:"+u); Arrays.fill(p,'\0');} });
                    render(login,"ciphermint-login",1300,810); render(login,"ciphermint-login-small",1060,690);
                    JButton signIn=components(login,JButton.class).stream().filter(x->x.getText().equals("Sign In")).findFirst().orElseThrow();
                    check(!signIn.isEnabled(),"Empty credentials cannot submit login");
                    components(login,JTextField.class).get(0).setText("teacher.demo"); components(login,JPasswordField.class).get(0).setText("Example-password-2026"); signIn.doClick();
                    check(authCalls.equals(List.of("login:teacher.demo")),"Login submits credentials through the authentication action");
                    check(components(login,JPasswordField.class).get(0).getPassword().length==0,"Login clears password field after submission");
                    login.showRegister(); render(login,"ciphermint-register",1300,810); render(login,"ciphermint-register-small",1060,690);
                    JCheckBox reveal=components(login,JCheckBox.class).get(0); check(reveal.getY()+reveal.getHeight()<=reveal.getParent().getHeight(),"Registration password toggle fits at the minimum window size");
                    reveal.doClick(); login.showLogin(); JCheckBox revealAgain=components(login,JCheckBox.class).get(0); revealAgain.doClick(); revealAgain.doClick(); check(components(login,JPasswordField.class).get(0).getEchoChar()!=0,"Password visibility resets safely when changing authentication screens"); login.showRegister();
                    List<JTextField> registration=components(login,JTextField.class); List<JPasswordField> regPasswords=components(login,JPasswordField.class);
                    registration.get(0).setText("Demo Teacher"); registration.get(1).setText("teacher.demo"); regPasswords.get(0).setText("Example-password-2026"); regPasswords.get(1).setText("Does-not-match");
                    JButton signUp=components(login,JButton.class).stream().filter(x->x.getText().equals("Create Account")).findFirst().orElseThrow(); check(!signUp.isEnabled(),"Registration blocks mismatched passwords");
                    regPasswords.get(1).setText("Example-password-2026"); check(signUp.isEnabled(),"Valid registration can continue"); signUp.doClick();
                    check(authCalls.contains("register:teacher.demo"),"Registration submits through the account creation action");
                    login.showLogin(); login.showError("Incorrect username or password."); check(components(login,JLabel.class).stream().anyMatch(x->"Incorrect username or password.".equals(x.getText())),"Authentication error stays visible on the login screen");

                    RecentBanks navigation=new RecentBanks(temp.resolve("preview-history.properties")); navigation.remember(store.path()); navigation.remember(temp.resolve("Moved bank.exambank"));
                    List<Path> created=new ArrayList<>();
                    BankHome home=new BankHome(navigation,temp,new BankHome.Actions(){ public void browse(){} public void create(String t,Path p,char[] secret){created.add(p); Arrays.fill(secret,'\0');} public void unlock(Path p,char[] secret){Arrays.fill(secret,'\0');} public void discover(java.util.function.Consumer<List<Path>> result){result.accept(List.of());} });
                    render(home,"library",1300,810); render(home,"library-small",1060,690);
                    home.showCreate(); render(home,"create-bank",1300,810); render(home,"create-bank-small",1060,690);
                    List<JTextField> inputs=components(home,JTextField.class); List<JPasswordField> passwords=components(home,JPasswordField.class);
                    JButton create=components(home,JButton.class).stream().filter(x->x.getText().startsWith("Create & Open")).findFirst().orElseThrow();
                    check(!create.isEnabled(),"Creation stays disabled until required fields are valid");
                    inputs.get(0).setText("Sample Teacher"); passwords.get(0).setText("Sample-password-2026"); passwords.get(1).setText("Does-not-match");
                    check(!create.isEnabled(),"Password mismatch blocks creation inline");
                    passwords.get(1).setText("Sample-password-2026"); check(create.isEnabled(),"Matching valid credentials enable creation");
                    inputs.get(1).setText("ui"); check(!create.isEnabled(),"Existing bank filename blocks creation without overwriting");
                    inputs.get(1).setText("New sample bank"); render(home,"create-bank-ready",1300,810); create.doClick();
                    check(created.equals(List.of(temp.resolve("New sample bank.exambank").toAbsolutePath())),"Create submits the displayed destination");
                    check(passwords.stream().allMatch(x->x.getPassword().length==0),"Password inputs cleared after submit");

                    home.showUnlock(store.path()); render(home,"unlock-bank",1300,810); render(home,"unlock-bank-small",1060,690); home.clearSecrets();
                    set(app,"bank",b); set(app,"store",store);
                    for(String page:List.of("Dashboard","Subjects","Question Bank","Exams","Secure Files","Backup & Settings")) {
                        set(app,"page",page); call(app,"showWorkspace"); JPanel panel=(JPanel)get(app,"root"); String file=page.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+","-"); render(panel,file,1300,810); render(panel,file+"-small",1060,690);
                        check(panel.getComponentCount()==2,"Rendered "+page+" at normal and minimum sizes");
                    }
                } catch(Exception e) { throw new RuntimeException(e); }
            });
        }
    }
    private static <T> List<T> components(Container root,Class<T> type) {
        List<T> result=new ArrayList<>(); for(Component c:root.getComponents()) { if(type.isInstance(c)) result.add(type.cast(c)); if(c instanceof Container nested) result.addAll(components(nested,type)); } return result;
    }
    private static void render(JPanel panel,String filename,int width,int height) throws IOException {
        panel.setSize(width,height); layout(panel); BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB); Graphics2D g=image.createGraphics(); panel.printAll(g); g.dispose(); ImageIO.write(image,"png",Path.of("out","previews",filename+".png").toFile());
    }
    private static void layout(Container c) { c.doLayout(); for(Component child:c.getComponents()) if(child instanceof Container container) layout(container); }
    private static void set(Object o,String name,Object value) throws Exception { Field f=o.getClass().getDeclaredField(name); f.setAccessible(true); f.set(o,value); }
    private static Object get(Object o,String name) throws Exception { Field f=o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }
    private static void call(Object o,String name) throws Exception { Method m=o.getClass().getDeclaredMethod(name); m.setAccessible(true); m.invoke(o); }
}
