import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public final class SecureFileShareTests {
 static int checks;
 static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);checks++;System.out.println("PASS "+text);}
 interface Work{void run()throws Exception;}
 static void rejects(Work work,String text)throws Exception{try{work.run();}catch(Exception expected){check(true,text);return;}throw new AssertionError(text);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory(Path.of("out"),"share-test-");Path db=dir.resolve("accounts.db"),share=dir.resolve("transfer.cmshare");
  char[] pass="Separate-sharing-password-2026".toCharArray();
  byte[] contents="PRIVATE CONTENT FROM ACCOUNT A".getBytes(StandardCharsets.UTF_8);
  var a=CipherMintStore.register(db,"sender","Teacher A","Account-A-password-2026".toCharArray());
  try(var store=a.store()){
   a.bank().subjects.add(new Bank.Subject("a","Subject A","",""));a.bank().files.add(new Bank.Attachment("file-a","a","private-name.txt",contents));store.save(a.bank());
   SecureFileShare.exportFile(share,pass,a.bank().files.get(0));
  }
  String raw=new String(Files.readAllBytes(share),StandardCharsets.ISO_8859_1);
  check(!raw.contains("PRIVATE CONTENT")&&!raw.contains("private-name.txt"),"Share conceals filename and contents");
  rejects(()->SecureFileShare.exportFile(share,pass,new Bank.Attachment("x","a","x.txt",contents)),"Sharing does not overwrite files");
  rejects(()->SecureFileShare.read(share,"Wrong-password-2026".toCharArray(),"b"),"Wrong sharing password rejected");
  rejects(()->SecureFileShare.read(share,"Account-A-password-2026".toCharArray(),"b"),"Sender account password does not unlock the share");
  var b=CipherMintStore.register(db,"recipient","Teacher B","Account-B-password-2026".toCharArray());
  try(var store=b.store()){
   b.bank().subjects.add(new Bank.Subject("b","Subject B","",""));b.bank().files.add(new Bank.Attachment("existing","b","keep.txt",new byte[]{1,2}));store.save(b.bank());
   var imported=SecureFileShare.read(share,pass,"b");b.bank().files.add(imported);store.save(b.bank());
   check(imported.subject().equals("b")&&Arrays.equals(imported.bytes(),contents),"Imported attachment maps to recipient subject with exact bytes");
   check(!imported.id().equals("file-a")&&b.bank().files.size()==2,"Import adds a new file and keeps existing content");
  }
  var reopened=CipherMintStore.login(db,"recipient","Account-B-password-2026".toCharArray());
  try(var store=reopened.store()){check(reopened.bank().files.size()==2&&Arrays.equals(reopened.bank().files.get(1).bytes(),contents),"Recipient can reopen imported file using their own account password");}
  var sender=CipherMintStore.login(db,"sender","Account-A-password-2026".toCharArray());
  try(var store=sender.store()){check(sender.bank().files.size()==1,"Sender retains original attachment");Path backup=dir.resolve("backup.exambank");store.backup(backup);rejects(()->SecureFileShare.read(backup,"Account-A-password-2026".toCharArray(),"b"),"Full workspace backup rejected as a single-file share");}
  byte[] damaged=Files.readAllBytes(share);damaged[damaged.length-1]^=1;Path tamper=dir.resolve("tampered.cmshare");Files.write(tamper,damaged);rejects(()->SecureFileShare.read(tamper,pass,"b"),"Modified share rejected");
  Arrays.fill(pass,'\0');System.out.println(checks+" encrypted-sharing checks passed.");
 }
}
