package server;

import common.FileInfo;
import common.Protocol;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Kho thử để client phát triển độc lập. Lâm sẽ thay bằng StorageManager. */
final class DemoStorage implements Storage {
    private final Path root;
    private final Path work;

    DemoStorage(Path directory) throws IOException {
        root = Files.createDirectories(directory).toRealPath();
        work = root.resolve(".work");
        Files.createDirectories(work);
        if (Files.isSymbolicLink(work)) {
            throw new IOException("Thư mục tạm không được là liên kết");
        }
    }

    @Override public Path workspace() {
        return work;
    }

    @Override public List<FileInfo> list() throws IOException {
        var entries = new ArrayList<FileInfo>();
        try (var paths = Files.newDirectoryStream(root)) {
            for (Path path : paths) {
                String name = path.getFileName().toString();
                if (Protocol.validName(name) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                        && Files.size(path) <= Protocol.MAX_FILE_SIZE) {
                    entries.add(new FileInfo(name, Files.size(path)));
                    if (entries.size() > Protocol.MAX_FILES) {
                        break; // Protocol.writeList sẽ trả ERR TOO_MANY_FILES.
                    }
                }
            }
        }
        return entries;
    }

    @Override public Path lookup(String name) throws IOException {
        if (!Protocol.validName(name)
                || !Files.isRegularFile(root.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
            throw new NoSuchFileException(name);
        }
        return root.resolve(name);
    }

    @Override public synchronized String publish(Path verified, String name) throws IOException {
        if (!Protocol.validName(name)) {
            throw new IOException("Tên không hợp lệ");
        }
        // Kho thử từ chối trùng tên. StorageManager có thể cấp tên mới.
        Files.move(verified, root.resolve(name));
        return name;
    }
}
