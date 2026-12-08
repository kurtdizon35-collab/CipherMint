import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public final class CipherMintStoreTests {
    private static int checks;
    private static final char[] PASSWORD="Disposable-test-password-2026!".toCharArray();
    private interface Work { void run() throws Exception; }
    private static void check(boolean result,String label) { if(!result) throw new AssertionError(label); checks++; System.out.println("PASS "+label); }
    private static void rejects(Work work,String label) throws Exception { try { work.run(); } catch(Exception e) { check(true,label); return; } throw new AssertionError("Expected failure: "+label); }
    public static void main(String[] args) throws Exception {
        if(args.length==2 && args[0].equals("--reopen")) {
            var opened=CipherMintStore.login(Path.of(args[1]),"teacher.one",PASSWORD);
            try(var s=opened.store()) {
                if(opened.bank().questions.size()!=4 || opened.bank().files.size()!=1 || opened.bank().exams.size()!=1) throw new AssertionError("Saved content was not restored in another JVM");
                opened.bank().subjects.add(new Bank.Subject("restart","Restart verification","Grade 11","2026")); s.save(opened.bank());
            }
            System.out.println("Fresh JVM read and committed saved workspace"); return;
        }
        Path temp=Files.createTempDirectory(Path.of("out"),"sqlite-test-"); Path db=temp.resolve("ciphermint.db");
        try {
            var created=CipherMintStore.register(db,"Teacher.One","Teacher One",PASSWORD);
            byte[] saved;
            try(var session=created.store()) {
                check(created.bank().teacher.equals("Teacher One") && created.bank().questions.isEmpty(),"Registration creates an empty private workspace");
                check(session.username().equals("teacher.one"),"Usernames are normalized consistently");
                Bank sample=ExamBankTests.sample(); sample.teacher="Teacher One"; session.save(sample); saved=sample.encode();
                check(session.revision()==2,"Successful SQLite commit increments saved revision");
                Path backup=temp.resolve("account-backup.exambank"); session.backup(backup);
                var legacy=BankStore.open(backup,PASSWORD); try(var ignored=legacy.store()) { check(Arrays.equals(saved,legacy.bank().encode()),"SQLite workspace backup restores all content with the account password"); }
                rejects(()->session.backup(backup),"Backup refuses to overwrite an existing file");
            }
            rejects(()->created.store().save(created.bank()),"Signed-out session cannot save");
            check(new String(Files.readAllBytes(db),0,16,StandardCharsets.US_ASCII).equals("SQLite format 3\0"),"Data file is a genuine SQLite database");
            String raw=new String(Files.readAllBytes(db),StandardCharsets.ISO_8859_1);
            check(!raw.contains("SECRET-MARKING-GUIDE") && !raw.contains("CONFIDENTIAL-ATTACHMENT") && !raw.contains("reference.txt") && !raw.contains(new String(PASSWORD)),"Database does not expose exam contents, attachment names, or plaintext passwords");
            try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+db.toAbsolutePath()); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT password_hash,auth_salt,encryption_salt FROM accounts")) {
                r.next(); check(r.getBytes(1).length==32 && r.getBytes(2).length==16 && !Arrays.equals(r.getBytes(2),r.getBytes(3)),"Passwords use salted hashes and a separate encryption salt");
            }
            rejects(()->CipherMintStore.register(db,"TEACHER.ONE","Duplicate",PASSWORD),"Duplicate username rejected without replacing saved data");
            rejects(()->CipherMintStore.register(db,"shortpass","Test","short".toCharArray()),"Weak registration password rejected");
            rejects(()->CipherMintStore.login(db,"teacher.one","Wrong-password".toCharArray()),"Wrong password cannot open the dashboard data");
            rejects(()->CipherMintStore.login(db,"missing.account",PASSWORD),"Unknown username rejected");
            rejects(()->CipherMintStore.login(db,"' OR 1=1 --",PASSWORD),"SQL injection text cannot authenticate");
            var reopened=CipherMintStore.login(db," TEACHER.ONE ",PASSWORD);
            try(var s=reopened.store()) { check(Arrays.equals(saved,reopened.bank().encode()),"Sign-in restores subjects, questions, exams, attachments, and history exactly"); }
            var other=CipherMintStore.register(db,"teacher.two","Teacher Two",PASSWORD);
            try(var s=other.store()) { check(other.bank().subjects.isEmpty() && other.bank().questions.isEmpty(),"A different account has an isolated workspace"); }
            var first=CipherMintStore.login(db,"teacher.one",PASSWORD); var second=CipherMintStore.login(db,"teacher.one",PASSWORD);
            try(var a=first.store(); var b=second.store()) {
                first.bank().log("First session commit"); a.save(first.bank());
                rejects(()->b.save(second.bank()),"Concurrent stale session cannot overwrite newer changes");
                rejects(()->b.backup(temp.resolve("stale.exambank")),"Stale session cannot export an outdated backup");
                long revision=a.revision(); first.bank().teacher="";
                rejects(()->a.save(first.bank()),"Invalid workspace fails before database mutation"); check(a.revision()==revision,"Failed save leaves revision unchanged");
            }
            Process child=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"--enable-native-access=ALL-UNNAMED","-cp",System.getProperty("java.class.path"),"CipherMintStoreTests","--reopen",db.toAbsolutePath().toString()).redirectErrorStream(true).start();
            String output=new String(child.getInputStream().readAllBytes(),StandardCharsets.UTF_8); check(child.waitFor()==0,"A fresh JVM opens saved data and commits a change: "+output.strip());
            var afterRestart=CipherMintStore.login(db,"teacher.one",PASSWORD);
            try(var s=afterRestart.store()) { check(afterRestart.bank().subjects.stream().anyMatch(x->x.id().equals("restart")),"Changes from the restarted process persist"); }
            try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+db.toAbsolutePath()); Statement s=c.createStatement(); ResultSet r=s.executeQuery("PRAGMA integrity_check")) { r.next(); check(r.getString(1).equals("ok"),"SQLite integrity check passes"); }
            Path corrupt=temp.resolve("tampered.db"); Files.copy(db,corrupt);
            try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+corrupt.toAbsolutePath()); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT encrypted_payload FROM workspaces WHERE account_id=1")) {
                r.next(); byte[] payload=r.getBytes(1); payload[payload.length-1]^=1;
                try(PreparedStatement p=c.prepareStatement("UPDATE workspaces SET encrypted_payload=? WHERE account_id=1")) { p.setBytes(1,payload); p.executeUpdate(); }
            }
            rejects(()->CipherMintStore.login(corrupt,"teacher.one",PASSWORD),"Tampered SQLite ciphertext is rejected after authentication");
            Path future=temp.resolve("future.db"); Files.copy(db,future);
            try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+future.toAbsolutePath()); Statement s=c.createStatement()) { s.execute("PRAGMA user_version=2"); }
            rejects(()->CipherMintStore.login(future,"teacher.one",PASSWORD),"Unsupported database schema version is not overwritten");
            Bank imported=CipherMintStore.readLegacy(temp.resolve("account-backup.exambank"),PASSWORD); check(imported.questions.size()==4,"Existing encrypted bank files can be read for import");
            System.out.println("\n"+checks+" SQLite and account checks passed.");
        } finally {
            try(var paths=Files.walk(temp)) { for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); }
        }
    }
}
