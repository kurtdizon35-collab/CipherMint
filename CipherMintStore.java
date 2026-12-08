import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** SQLite account records and authenticated, encrypted workspace snapshots. */
public final class CipherMintStore implements WorkspaceStore {
    private static final int ROUNDS=600000, MAX=64*1024*1024+100;
    private static final byte[] MAGIC={'E','X','A','M','B','K','0','1'};
    private final Path database;
    private final long accountId;
    private final String username;
    private byte[] key,salt;
    private long revision;
    private CipherMintStore(Path database,long id,String username,byte[] key,byte[] salt,long revision) {
        this.database=database.toAbsolutePath().normalize(); this.accountId=id; this.username=username; this.key=key; this.salt=salt; this.revision=revision;
    }
    public record Opened(CipherMintStore store,Bank bank) {}
    public String username() { return username; }
    public long revision() { return revision; }
    public static String normalizeUsername(String name) {
        String result=name.strip().toLowerCase(Locale.ROOT);
        if(!result.matches("[a-z0-9][a-z0-9._-]{2,39}")) throw new IllegalArgumentException("Username: 3–40 letters, numbers, dots, underscores, or hyphens.");
        return result;
    }
    private static Connection connect(Path database) throws Exception {
        Class.forName("org.sqlite.JDBC");
        Path full=database.toAbsolutePath().normalize(); Files.createDirectories(full.getParent());
        Connection c=DriverManager.getConnection("jdbc:sqlite:"+full);
        try(Statement s=c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON"); s.execute("PRAGMA busy_timeout=5000"); s.execute("PRAGMA synchronous=FULL");
            try(ResultSet r=s.executeQuery("PRAGMA user_version")) { r.next(); int version=r.getInt(1); if(version>1) throw new IOException("This database needs a newer version of CipherMint."); }
            c.setAutoCommit(false);
            s.executeUpdate("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY, username TEXT NOT NULL UNIQUE, auth_salt BLOB NOT NULL CHECK(length(auth_salt)=16), password_hash BLOB NOT NULL CHECK(length(password_hash)=32), encryption_salt BLOB NOT NULL CHECK(length(encryption_salt)=16), created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS workspaces (account_id INTEGER PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE, encrypted_payload BLOB NOT NULL, revision INTEGER NOT NULL CHECK(revision>=1), updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.execute("PRAGMA user_version=1"); c.commit(); c.setAutoCommit(true); return c;
        } catch(Exception e) { try { c.rollback(); } catch(Exception ignored) {} c.close(); throw e; }
    }
    public static Opened register(Path database,String username,String teacher,char[] password) throws Exception {
        String normalized=normalizeUsername(username);
        if(teacher.isBlank() || teacher.strip().length()>100) throw new IllegalArgumentException("Enter a display name of 1–100 characters.");
        if(password.length<12 || password.length>256) throw new IllegalArgumentException("Use a password of 12–256 characters.");
        byte[] authSalt=random(16),encSalt=random(16),hash=derive(password,authSalt),key=derive(password,encSalt);
        boolean retained=false;
        try(Connection c=connect(database)) {
            c.setAutoCommit(false);
            try {
                long id;
                try(PreparedStatement p=c.prepareStatement("INSERT INTO accounts(username,auth_salt,password_hash,encryption_salt) VALUES(?,?,?,?)")) {
                    p.setString(1,normalized); p.setBytes(2,authSalt); p.setBytes(3,hash); p.setBytes(4,encSalt); p.executeUpdate();
                }
                try(Statement p=c.createStatement(); ResultSet r=p.executeQuery("SELECT last_insert_rowid()")) { r.next(); id=r.getLong(1); }
                Bank b=new Bank(); b.teacher=teacher.strip(); b.log("CipherMint account created");
                byte[] encrypted=seal(b,key,encSalt);
                try(PreparedStatement p=c.prepareStatement("INSERT INTO workspaces(account_id,encrypted_payload,revision) VALUES(?,?,1)")) { p.setLong(1,id); p.setBytes(2,encrypted); p.executeUpdate(); }
                c.commit(); retained=true; return new Opened(new CipherMintStore(database,id,normalized,key,encSalt,1),b);
            } catch(Exception e) {
                c.rollback();
                if(e instanceof SQLException sql && sql.getErrorCode()==19) throw new IOException("That username is already registered. Sign in or choose another username.");
                throw e;
            }
        } finally { Arrays.fill(hash,(byte)0); if(!retained) Arrays.fill(key,(byte)0); }
    }
    public static Opened login(Path database,String username,char[] password) throws Exception {
        String normalized;
        try { normalized=normalizeUsername(username); } catch(IllegalArgumentException e) { throw new IOException("Incorrect username or password."); }
        if(password.length>256) throw new IOException("Incorrect username or password.");
        try(Connection c=connect(database); PreparedStatement p=c.prepareStatement("SELECT a.id,a.auth_salt,a.password_hash,a.encryption_salt,w.encrypted_payload,w.revision,length(w.encrypted_payload) AS size FROM accounts a JOIN workspaces w ON w.account_id=a.id WHERE a.username=?")) {
            p.setString(1,normalized);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next()) { byte[] dummy=derive(password,new byte[16]); Arrays.fill(dummy,(byte)0); throw new IOException("Incorrect username or password."); }
                byte[] computed=derive(password,r.getBytes("auth_salt")); boolean matches;
                try { matches=MessageDigest.isEqual(computed,r.getBytes("password_hash")); } finally { Arrays.fill(computed,(byte)0); }
                if(!matches) throw new IOException("Incorrect username or password.");
                if(r.getLong("size")>MAX) throw new IOException("The saved workspace exceeds the supported size.");
                byte[] salt=r.getBytes("encryption_salt"),key=derive(password,salt); boolean retained=false;
                try {
                    Bank bank=unseal(r.getBytes("encrypted_payload"),key,salt);
                    Opened result=new Opened(new CipherMintStore(database,r.getLong("id"),normalized,key,salt,r.getLong("revision")),bank); retained=true; return result;
                } finally { if(!retained) Arrays.fill(key,(byte)0); }
            }
        }
    }
    @Override public synchronized void save(Bank bank) throws Exception {
        ensureOpen(); byte[] encrypted=seal(bank,key,salt);
        try(Connection c=connect(database)) {
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE workspaces SET encrypted_payload=?,revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE account_id=? AND revision=?")) {
                p.setBytes(1,encrypted); p.setLong(2,accountId); p.setLong(3,revision);
                if(p.executeUpdate()!=1) throw new IOException("This workspace changed in another session. Sign out and sign in again before editing.");
                c.commit(); revision++;
            } catch(Exception e) { c.rollback(); throw e; }
        }
    }
    @Override public synchronized void backup(Path target) throws IOException {
        ensureOpen();
        try(Connection c=connect(database); PreparedStatement p=c.prepareStatement("SELECT encrypted_payload,revision,length(encrypted_payload) FROM workspaces WHERE account_id=?")) {
            p.setLong(1,accountId); try(ResultSet r=p.executeQuery()) {
                if(!r.next() || r.getLong(2)!=revision) throw new IOException("The workspace changed in another session. Sign in again before backing up.");
                if(r.getLong(3)>MAX) throw new IOException("Workspace exceeds the supported size.");
                byte[] bytes=r.getBytes(1); unseal(bytes,key,salt); BankStore.atomicWrite(target,bytes,false);
            }
        } catch(IOException e) { throw e; } catch(Exception e) { throw new IOException("Could not save encrypted backup: "+e.getMessage(),e); }
    }
    /** Import returns a decoded copy; the source file is never modified. */
    public static Bank readLegacy(Path path,char[] password) throws Exception {
        BankStore.Opened old=BankStore.open(path,password);
        try(BankStore ignored=old.store()) { return old.bank(); }
    }
    private static byte[] seal(Bank bank,byte[] key,byte[] salt) throws Exception {
        byte[] plain=bank.encode(),iv=random(12),header=ByteBuffer.allocate(36).put(MAGIC).put(salt).put(iv).array();
        try {
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv)); c.updateAAD(header); byte[] ciphertext=c.doFinal(plain);
            return ByteBuffer.allocate(header.length+ciphertext.length).put(header).put(ciphertext).array();
        } finally { Arrays.fill(plain,(byte)0); }
    }
    private static Bank unseal(byte[] bytes,byte[] key,byte[] salt) throws Exception {
        if(bytes.length<52 || bytes.length>MAX || !Arrays.equals(Arrays.copyOf(bytes,8),MAGIC) || !Arrays.equals(Arrays.copyOfRange(bytes,8,24),salt)) throw new IOException("The encrypted workspace is damaged or unsupported.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Arrays.copyOfRange(bytes,24,36))); c.updateAAD(Arrays.copyOf(bytes,36));
        byte[] plain;
        try { plain=c.doFinal(bytes,36,bytes.length-36); } catch(AEADBadTagException e) { throw new IOException("The encrypted workspace is damaged or has been modified."); }
        try { return Bank.decode(plain); } finally { Arrays.fill(plain,(byte)0); }
    }
    private static byte[] derive(char[] password,byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(password,salt,ROUNDS,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); } finally { spec.clearPassword(); }
    }
    private static byte[] random(int count) { byte[] b=new byte[count]; new SecureRandom().nextBytes(b); return b; }
    private void ensureOpen() throws IOException { if(key==null) throw new IOException("Your session is closed. Sign in again."); }
    @Override public Path path() { return database; }
    @Override public synchronized void close() { if(key!=null) { Arrays.fill(key,(byte)0); key=null; } }
}
