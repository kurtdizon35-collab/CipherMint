import java.lang.reflect.*;
import java.nio.file.*;
import javax.swing.*;

/** Disposable desktop fixture, never included in the production launch command. */
public final class ExamBankDesktopCheck {
    public static void main(String[] args) throws Exception {
        Path folder=Files.createTempDirectory(Path.of("out"),"desktop-check-");
        Bank bank=ExamBankTests.sample(); BankStore store=BankStore.create(folder.resolve("Demo.exambank"),"Disposable-test-passphrase-2026".toCharArray(),bank);
        SwingUtilities.invokeLater(()->{
            try {
                ExamBankApp.style(); ExamBankApp app=new ExamBankApp();
                Method start=ExamBankApp.class.getDeclaredMethod("start"); start.setAccessible(true); start.invoke(app);
                Field b=ExamBankApp.class.getDeclaredField("bank"); b.setAccessible(true); b.set(app,bank);
                Field s=ExamBankApp.class.getDeclaredField("store"); s.setAccessible(true); s.set(app,store);
                Method show=ExamBankApp.class.getDeclaredMethod("showWorkspace"); show.setAccessible(true); show.invoke(app);
            } catch(Exception e) { throw new RuntimeException(e); }
        });
    }
}
