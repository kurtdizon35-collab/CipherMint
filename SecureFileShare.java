import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;

/** A single-attachment envelope using the existing authenticated BankStore format. */
final class SecureFileShare {
    private static final String MARKER="CipherMint single file share v1";
    static void exportFile(Path path,char[] password,Bank.Attachment file) throws Exception {
        if(password.length<12 || password.length>256) throw new IllegalArgumentException("Use a sharing password of 12–256 characters.");
        Bank envelope=new Bank();envelope.teacher=MARKER;
        envelope.subjects.add(new Bank.Subject("shared","Shared attachment","",""));
        envelope.files.add(new Bank.Attachment(Bank.id(),"shared",file.name(),file.bytes()));
        try(BankStore ignored=BankStore.create(path,password,envelope)) {}
    }
    static Bank.Attachment read(Path path,char[] password,String subject) throws Exception {
        if(password.length<12 || password.length>256) throw new IllegalArgumentException("Enter the sharing password (12–256 characters).");
        if(!Files.isRegularFile(path) || Files.size(path)>11*1024*1024) throw new IOException("Choose an encrypted shared file up to 11 MiB.");
        Bank envelope=CipherMintStore.readLegacy(path,password);
        if(!MARKER.equals(envelope.teacher) || envelope.files.size()!=1 || envelope.subjects.size()!=1 || !envelope.questions.isEmpty() || !envelope.exams.isEmpty() || !envelope.activity.isEmpty()) {
            for(Bank.Attachment f:envelope.files)Arrays.fill(f.bytes(),(byte)0);
            throw new IOException("This is not a single-file share. Use Import / restore bank for full backups.");
        }
        Bank.Attachment file=envelope.files.get(0);
        return new Bank.Attachment(Bank.id(),subject,file.name(),file.bytes());
    }
}
