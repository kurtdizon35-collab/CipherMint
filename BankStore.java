import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Password-derived key remains in memory only for the unlocked session. */
public final class BankStore implements WorkspaceStore {
    private static final byte[] MAGIC={'E','X','A','M','B','K','0','1'};
    private static final int ROUNDS=600000, MAX=64*1024*1024+100;
    private final Path path;
    private final FileChannel channel;
    private final FileLock lock;
    private byte[] key, salt;
    private byte[] lastDigest;
    private BankStore(Path target) throws IOException {
        path=target.toAbsolutePath().normalize();
        channel=FileChannel.open(path.resolveSibling(path.getFileName()+".lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        FileLock acquired=null;
        try { acquired=channel.tryLock(); if(acquired==null) throw new IOException("This bank is open in another application window."); }
        catch(IOException | OverlappingFileLockException e) { channel.close(); throw new IOException("This bank is already open or cannot be locked.",e); }
        lock=acquired;
    }
    public static BankStore create(Path path,char[] password,Bank bank) throws Exception {
        if(password.length<12) throw new IllegalArgumentException("Use a password of at least 12 characters.");
        if(Files.exists(path)) throw new IOException("Choose a new filename. An existing bank will not be overwritten.");
        BankStore s=new BankStore(path);
        try { s.salt=random(16); s.key=derive(password,s.salt); s.save(bank); return s; }
        catch(Exception e) { s.close(); throw e; }
    }
    public static record Opened(BankStore store,Bank bank) {}
    public static Opened open(Path path,char[] password) throws Exception {
        BankStore s=new BankStore(path);
        try {
            if(Files.size(path)>MAX) throw new IOException("Bank exceeds the supported size.");
            byte[] data=Files.readAllBytes(path);
            if(data.length<56 || !Arrays.equals(Arrays.copyOf(data,8),MAGIC)) throw new IOException("Not an Exam Bank file.");
            ByteBuffer b=ByteBuffer.wrap(data); b.position(8); s.salt=new byte[16]; b.get(s.salt);
            byte[] iv=new byte[12]; b.get(iv); s.key=derive(password,s.salt);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(s.key,"AES"),new GCMParameterSpec(128,iv));
            cipher.updateAAD(Arrays.copyOf(data,36));
            byte[] plain=cipher.doFinal(data,36,data.length-36);
            try { Bank bank=Bank.decode(plain); s.lastDigest=digest(data); return new Opened(s,bank); }
            finally { Arrays.fill(plain,(byte)0); }
        } catch(AEADBadTagException e) { s.close(); throw new IOException("Incorrect password, or the bank has been damaged or modified."); }
        catch(Exception e) { s.close(); throw e; }
    }
    public void save(Bank bank) throws Exception {
        if(key==null) throw new IOException("Bank is locked.");
        if(lastDigest==null && Files.exists(path)) throw new IOException("A file already exists at this location.");
        if(lastDigest!=null && (!Files.exists(path) || Files.size(path)>MAX || !MessageDigest.isEqual(lastDigest,digest(Files.readAllBytes(path))))) throw new IOException("Bank changed outside this app. Lock and reopen it before saving.");
        byte[] plain=bank.encode(), iv=random(12), result;
        try {
            byte[] header=ByteBuffer.allocate(36).put(MAGIC).put(salt).put(iv).array();
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv)); c.updateAAD(header);
            byte[] encrypted=c.doFinal(plain); result=ByteBuffer.allocate(header.length+encrypted.length).put(header).put(encrypted).array();
        } finally { Arrays.fill(plain,(byte)0); }
        atomicWrite(path,result,lastDigest!=null); lastDigest=digest(result);
    }
    public void backup(Path target) throws IOException {
        if(key==null) throw new IOException("Bank is locked.");
        if(target.toAbsolutePath().normalize().equals(path)) throw new IOException("Choose a different backup location.");
        byte[] bytes=Files.readAllBytes(path);
        if(!MessageDigest.isEqual(lastDigest,digest(bytes))) throw new IOException("Bank changed outside this app. Reopen it before backing up.");
        atomicWrite(target,bytes,false);
    }
    public static void atomicWrite(Path target,byte[] bytes,boolean replace) throws IOException {
        Path full=target.toAbsolutePath().normalize();
        if(!replace && Files.exists(full)) throw new IOException("A file already exists there. Choose a new filename.");
        Path temp=Files.createTempFile(full.getParent(),".exam-write-",".tmp");
        try {
            try(FileChannel f=FileChannel.open(temp,StandardOpenOption.WRITE)) { ByteBuffer buf=ByteBuffer.wrap(bytes); while(buf.hasRemaining()) f.write(buf); f.force(true); }
            if(replace) Files.move(temp,full,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temp,full);
        } finally { Files.deleteIfExists(temp); }
    }
    private static byte[] random(int n) { byte[] bytes=new byte[n]; new SecureRandom().nextBytes(bytes); return bytes; }
    private static byte[] derive(char[] p,byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(p,salt,ROUNDS,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); } finally { spec.clearPassword(); }
    }
    private static byte[] digest(byte[] data) { try { return MessageDigest.getInstance("SHA-256").digest(data); } catch(Exception e) { throw new IllegalStateException(e); } }
    public Path path() { return path; }
    @Override public void close() throws IOException {
        if(key!=null) { Arrays.fill(key,(byte)0); key=null; }
        try { if(lock.isValid()) lock.release(); } finally { channel.close(); }
    }
}
