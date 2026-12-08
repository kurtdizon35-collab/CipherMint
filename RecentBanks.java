import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local navigation history only. Never contains passwords or decoded bank contents. */
public final class RecentBanks {
    private final Path history;
    public RecentBanks(Path history) { this.history=history; }
    public List<Path> read() {
        List<Path> paths=new ArrayList<>();
        try { Properties p=new Properties(); try(InputStream in=Files.newInputStream(history)) { p.load(in); } for(int i=0;i<8;i++) { String value=p.getProperty("bank."+i); if(value!=null) try { Path path=Path.of(value).toAbsolutePath().normalize(); if(!paths.contains(path)) paths.add(path); } catch(InvalidPathException ignored) {} } } catch(IOException ignored) {}
        return paths;
    }
    public void remember(Path path) throws IOException {
        List<Path> paths=read(); Path normalized=path.toAbsolutePath().normalize(); paths.remove(normalized); paths.add(0,normalized); Properties p=new Properties(); for(int i=0;i<Math.min(8,paths.size());i++) p.setProperty("bank."+i,paths.get(i).toString());
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); p.store(bytes,"Exam Bank recent locations - no passwords"); Files.createDirectories(history.toAbsolutePath().getParent()); BankStore.atomicWrite(history,bytes.toByteArray(),Files.exists(history));
    }
    public static List<Path> discover(List<Path> folders) {
        Set<Path> result=new LinkedHashSet<>();
        for(Path folder:folders) {
            try(var entries=Files.newDirectoryStream(folder,"*.exambank")) { for(Path p:entries) if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)) { result.add(p.toAbsolutePath().normalize()); if(result.size()>=100) return new ArrayList<>(result); } } catch(IOException | SecurityException ignored) {}
        }
        return new ArrayList<>(result);
    }
    public static Path target(Path folder,String name) {
        String n=name.strip(); if(n.toLowerCase(Locale.ROOT).endsWith(".exambank")) n=n.substring(0,n.length()-9);
        if(n.isBlank() || n.length()>100 || n.matches(".*[<>:\"/\\\\|?*\\p{Cntrl}].*") || n.endsWith(".") || n.endsWith(" ") || n.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?")) throw new IllegalArgumentException("Use a valid bank name without / \\ : * ? or other filename symbols.");
        return folder.toAbsolutePath().normalize().resolve(n+".exambank");
    }
}
