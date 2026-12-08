import java.io.IOException;
import java.nio.file.Path;

public interface WorkspaceStore extends AutoCloseable {
    void save(Bank bank) throws Exception;
    void backup(Path target) throws IOException;
    Path path();
    @Override void close() throws IOException;
}
